package dev.spotifybridge.mod;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Android uygulamasındaki 127.0.0.1 WebSocket sunucusuna bağlanır; kopunca üstel geri çekilmeyle yeniden dener. */
public final class BridgeClient {
    private static final Logger LOG = LoggerFactory.getLogger("spotifybridge");
    private static final int[] BACKOFF_S = {1, 2, 4, 8, 10};
    private static final ScheduledExecutorService EXEC = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "spotifybridge-net");
        t.setDaemon(true);
        return t;
    });

    private static Conn conn;
    private static ScheduledFuture<?> retry;
    private static boolean wanted;
    private static volatile int attempt;
    private static int seq;

    private BridgeClient() {}

    public static synchronized void start() {
        wanted = true;
        attempt = 0;
        cancelRetry();
        closeQuietly();
        open();
    }

    public static synchronized void stop() {
        wanted = false;
        cancelRetry();
        closeQuietly();
        BridgeState.connected = false;
        BridgeState.status("st.off");
    }

    /** Komutu uygulamaya yollar. Bağlı değilse false döner. */
    public static synchronized boolean sendCommand(String action, long positionMs) {
        Conn c = conn;
        if (c == null || !BridgeState.connected) return false;
        JsonObject o = base("command");
        o.addProperty("id", "c" + (++seq));
        o.addProperty("action", action);
        if (positionMs >= 0) o.addProperty("positionMs", positionMs);
        try {
            c.send(o.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---- bağlantı yönetimi ----

    private static void open() {
        Config cfg = Config.get();
        if (cfg.token.isBlank()) {
            BridgeState.status("st.notoken");
            return;
        }
        try {
            Conn c = new Conn(new URI("ws://127.0.0.1:" + cfg.port));
            c.setConnectionLostTimeout(30);
            conn = c;
            BridgeState.status("st.connecting");
            c.connect(); // asenkron
        } catch (Exception e) {
            BridgeState.status("st.error", String.valueOf(e.getMessage()));
            scheduleRetry();
        }
    }

    private static synchronized void scheduleRetry() {
        if (!wanted) return;
        int s = BACKOFF_S[Math.min(attempt, BACKOFF_S.length - 1)];
        attempt++;
        long delayMs = (long) (s * 1000 * (0.8 + Math.random() * 0.4));
        retry = EXEC.schedule(() -> {
            synchronized (BridgeClient.class) {
                if (wanted) open();
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    private static void cancelRetry() {
        if (retry != null) {
            retry.cancel(false);
            retry = null;
        }
    }

    private static void closeQuietly() {
        if (conn != null) {
            try {
                conn.close();
            } catch (Exception ignored) {
                // yoksay
            }
            conn = null;
        }
    }

    private static final class Conn extends WebSocketClient {
        boolean fatal;

        Conn(URI uri) {
            super(uri);
        }

        @Override
        public void onOpen(ServerHandshake handshake) {
            JsonObject o = base("hello");
            o.addProperty("token", Config.get().token);
            o.addProperty("client", "fabric-mod");
            o.addProperty("clientVersion", "0.1.0");
            send(o.toString());
            BridgeState.status("st.auth");
        }

        @Override
        public void onMessage(String message) {
            try {
                handle(this, message);
            } catch (Exception e) {
                LOG.warn("Mesaj işlenemedi: {}", e.toString());
            }
        }

        @Override
        public void onClose(int code, String reason, boolean remote) {
            synchronized (BridgeClient.class) {
                if (conn == this) conn = null;
            }
            BridgeState.connected = false;
            if (fatal) {
                BridgeState.status("st.rejected");
                return;
            }
            BridgeState.status("st.lost");
            scheduleRetry();
        }

        @Override
        public void onError(Exception ex) {
            LOG.debug("WebSocket hatası: {}", ex.toString());
        }
    }

    // ---- bağlantı testi: sunucuya ping, cevabın süresini ölç ----

    private static volatile long testStartNs;

    /** Uygulamaya ping yollar; sonuç BridgeState.testResult içinde görünür. */
    public static synchronized void test() {
        Conn c = conn;
        if (c == null || !BridgeState.connected) {
            BridgeState.testResult = Lang.t("test.off");
            return;
        }
        testStartNs = System.nanoTime();
        BridgeState.testResult = Lang.t("test.wait");
        JsonObject o = base("ping");
        o.addProperty("t", testStartNs);
        try {
            c.send(o.toString());
        } catch (Exception e) {
            BridgeState.testResult = Lang.t("test.off");
            return;
        }
        final long mark = testStartNs;
        EXEC.schedule(() -> {
            if (testStartNs == mark && BridgeState.testResult.equals(Lang.t("test.wait"))) {
                BridgeState.testResult = Lang.t("test.timeout");
            }
        }, 3, TimeUnit.SECONDS);
    }

    private static void onPong(long t) {
        if (t != testStartNs) return;
        long ms = (System.nanoTime() - t) / 1_000_000L;
        BridgeState.testResult = Lang.f("test.ok", ms);
    }

    // ---- mesaj işleme ----

    private static void handle(Conn c, String msg) {
        JsonObject o = JsonParser.parseString(msg).getAsJsonObject();
        switch (str(o, "type")) {
            case "hello_ok" -> {
                BridgeState.connected = true;
                BridgeState.status("st.connected");
                attempt = 0;
            }
            case "state", "track_update" -> {
                applyTrack(o.get("track"));
                applyPlayback(o.get("playback"));
            }
            case "playback_update" -> applyPlayback(o.get("playback"));
            case "ping" -> {
                JsonObject pong = base("pong");
                pong.addProperty("t", lng(o, "t"));
                c.send(pong.toString());
            }
            case "pong" -> onPong(lng(o, "t"));
            case "art" -> applyArt(o);
            case "lyrics" -> applyLyrics(o);
            case "error" -> {
                String code = str(o, "code");
                BridgeState.status("st.server", code);
                if (code.equals("bad_token") || code.equals("unsupported_version")) c.fatal = true;
            }
            default -> {
                // pong, command_ack vb.: şimdilik gerek yok
            }
        }
    }

    private static void applyTrack(JsonElement te) {
        if (te == null || !te.isJsonObject()) {
            BridgeState.realTrack = null;
            BridgeState.realLyrics = null;
            ArtTexture.clear();
            return;
        }
        JsonObject t = te.getAsJsonObject();
        Models.Track nt = new Models.Track(str(t, "id"), str(t, "title"), str(t, "artist"),
            str(t, "album"), lng(t, "durationMs"));
        Models.Track old = BridgeState.realTrack;
        if (old == null || !old.id().equals(nt.id())) {
            BridgeState.realLyrics = null;
            ArtTexture.clear();
        }
        BridgeState.realTrack = nt;
    }

    private static void applyPlayback(JsonElement pe) {
        if (pe == null || !pe.isJsonObject()) return;
        JsonObject p = pe.getAsJsonObject();
        BridgeState.realPlayback = new Models.Playback(
            str(p, "state"), lng(p, "positionMs"), lng(p, "timestampMs"), dbl(p, "speed"),
            bool(p, "canSeek"), bool(p, "canNext"), bool(p, "canPrevious"));
    }

    private static void applyArt(JsonObject o) {
        Models.Track t = BridgeState.realTrack;
        if (t == null || !t.id().equals(str(o, "trackId"))) return;
        JsonElement acc = o.get("accent");
        if (acc != null && acc.isJsonPrimitive()) BridgeState.realAccent = acc.getAsInt() & 0xFFFFFF;
        byte[] png = Base64.getDecoder().decode(str(o, "data"));
        ArtTexture.update(png);
    }

    private static void applyLyrics(JsonObject o) {
        Models.Track t = BridgeState.realTrack;
        String id = str(o, "trackId");
        if (t == null || !t.id().equals(id)) return;
        List<Models.Line> lines = new ArrayList<>();
        JsonElement le = o.get("lines");
        if (le != null && le.isJsonArray()) {
            JsonArray arr = le.getAsJsonArray();
            for (JsonElement e : arr) {
                if (!e.isJsonObject()) continue;
                JsonObject l = e.getAsJsonObject();
                lines.add(new Models.Line(lng(l, "t"), str(l, "text")));
            }
        }
        BridgeState.realLyrics = new Models.Lyrics(id, str(o, "status"), lines);
    }

    // ---- JSON yardımcıları (alan yoksa/null ise varsayılan) ----

    private static JsonObject base(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("v", 1);
        o.addProperty("type", type);
        return o;
    }

    private static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
    }

    private static long lng(JsonObject o, String k) {
        JsonElement e = o.get(k);
        try {
            return e != null && e.isJsonPrimitive() ? e.getAsLong() : 0L;
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private static double dbl(JsonObject o, String k) {
        JsonElement e = o.get(k);
        try {
            return e != null && e.isJsonPrimitive() ? e.getAsDouble() : 0.0;
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }

    private static boolean bool(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() && e.getAsBoolean();
    }
}
