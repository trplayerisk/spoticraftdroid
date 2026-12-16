package dev.spotifybridge.mod;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;

import java.util.Locale;

/** Üst ortada: (1) kapak + ad + sanatçı + süre/ilerleme kartı, (2) o anki söz satırı ve vurgulu kelime. */
public final class HudRenderer {
    private HudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        String mode = Config.get().v.hud;
        if (mode.equals("off")) return;
        Models.Track t = BridgeState.track();
        if (t == null || !BridgeState.live()) return;

        Font font = Minecraft.getInstance().font;
        int sw = g.guiWidth();
        int y = 4;
        if (mode.equals("card") || mode.equals("both")) y = drawCard(g, font, sw, y, t) + 4;
        if (mode.equals("pill") || mode.equals("both")) drawPill(g, font, sw, y, t);
    }

    private static int drawCard(GuiGraphics g, Font font, int sw, int y, Models.Track t) {
        int w = 200;
        int h = 36;
        int x = (sw - w) / 2;
        int accent = 0xFF000000 | BridgeState.accent();

        g.fill(x, y, x + w, y + h, 0xCC111418);
        g.renderOutline(x, y, w, h, 0x33FFFFFF);

        int art = h - 8;
        int ax = x + 4;
        int ay = y + 4;
        if (BridgeState.artReady()) {
            int tw = ArtTexture.width;
            int th = ArtTexture.height;
            g.blit(RenderPipelines.GUI_TEXTURED, ArtTexture.ID, ax, ay, 0, 0, art, art, tw, th, tw, th);
        } else {
            g.fill(ax, ay, ax + art, ay + art, 0xFF2A2F36);
        }

        int tx = ax + art + 6;
        int textW = x + w - 6 - tx;

        // söz senkron durumu: sağ üstte renkli etiket
        String syncKey = BridgeState.syncKey();
        String sync = syncKey.isEmpty() ? "" : Lang.t(syncKey);
        int syncW = font.width(sync);
        int syncColor = switch (syncKey) {
            case "sync.synced" -> 0xFF4ADE80;
            case "sync.search" -> 0xFFFACC15;
            case "sync.error" -> 0xFFF87171;
            default -> 0xFF9AA3B2;
        };

        g.drawString(font, font.plainSubstrByWidth(t.title(), textW), tx, y + 4, 0xFFFFFFFF, false);
        g.drawString(font, font.plainSubstrByWidth(t.artist(), textW - syncW - 6), tx, y + 14, 0xFFB3B8C0, false);
        if (syncW > 0) g.drawString(font, sync, x + w - 6 - syncW, y + 14, syncColor, false);

        long pos = BridgeState.positionMs();
        long dur = t.durationMs();
        boolean playing = BridgeState.playback().playing();
        String left = (playing ? "> " : "|| ") + fmt(pos);
        String right = fmt(dur);
        int lw = font.width(left);
        int rw = font.width(right);
        g.drawString(font, left, tx, y + 25, 0xFFB3B8C0, false);
        g.drawString(font, right, x + w - 6 - rw, y + 25, 0xFFB3B8C0, false);

        int barX = tx + lw + 4;
        int barW = textW - lw - rw - 8;
        int barY = y + 28;
        if (barW > 4) {
            g.fill(barX, barY, barX + barW, barY + 2, 0x44FFFFFF);
            if (dur > 0 && pos >= 0) {
                double f = Math.max(0.0, Math.min(1.0, pos / (double) dur));
                g.fill(barX, barY, barX + (int) (barW * f), barY + 2, accent);
            }
        }
        return y + h;
    }

    private static void drawPill(GuiGraphics g, Font font, int sw, int y, Models.Track t) {
        Models.Lyrics ly = BridgeState.lyrics();
        if (ly == null || !ly.trackId().equals(t.id()) || !ly.synced()) return;
        long pos = BridgeState.lyricPositionMs();
        int i = ly.indexAt(pos);
        if (i < 0) return;
        String text = ly.lines().get(i).text().trim();
        if (text.isEmpty()) return;

        String[] words = text.split("\\s+");
        int cur = LyricTiming.wordIndex(words, ly.lines().get(i).t(), ly.endOf(i, t.durationMs()), pos);

        int maxW = Math.min(sw - 40, 340);
        int space = font.width(" ");
        int[] ww = new int[words.length];
        for (int k = 0; k < words.length; k++) ww[k] = font.width(words[k]);

        // Satır sığmıyorsa o anki kelimenin çevresinden genişleyen bir pencere göster.
        int s = cur;
        int e = cur;
        int total = ww[cur];
        boolean grew = true;
        while (grew) {
            grew = false;
            if (s > 0 && total + space + ww[s - 1] <= maxW) {
                s--;
                total += space + ww[s];
                grew = true;
            }
            if (e < words.length - 1 && total + space + ww[e + 1] <= maxW) {
                e++;
                total += space + ww[e];
                grew = true;
            }
        }

        int padX = 8;
        int h = 16;
        int eqW = 14;
        int pw = total + padX * 2 + eqW;
        int px = (sw - pw) / 2;
        int accent = 0xFF000000 | BridgeState.accent();

        g.fill(px, y, px + pw, y + h, 0xCC0E1014);
        g.renderOutline(px, y, pw, h, 0x22FFFFFF);

        int x = px + padX;
        for (int k = s; k <= e; k++) {
            if (k == cur) g.fill(x - 2, y + 2, x + ww[k] + 2, y + h - 2, accent);
            g.drawString(font, words[k], x, y + 4, 0xFFFFFFFF, false);
            x += ww[k] + space;
        }

        // Küçük ekolayzer
        boolean playing = BridgeState.playback().playing();
        long now = System.currentTimeMillis();
        int ex = px + pw - padX - 8;
        for (int b = 0; b < 3; b++) {
            int bh = playing ? 3 + (int) (5 * (0.5 + 0.5 * Math.sin(now / 130.0 + b * 1.9))) : 3;
            g.fill(ex + b * 3, y + h - 4 - bh, ex + b * 3 + 2, y + h - 4, accent);
        }
    }

    private static String fmt(long ms) {
        if (ms < 0) return "?:??";
        long s = ms / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
