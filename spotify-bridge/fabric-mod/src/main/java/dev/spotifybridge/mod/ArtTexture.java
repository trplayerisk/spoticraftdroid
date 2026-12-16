package dev.spotifybridge.mod;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;

/** Albüm kapağını (PNG) dinamik bir dokuya çevirir. GPU işi render thread'inde yapılır. */
public final class ArtTexture {
    private static final Logger LOG = LoggerFactory.getLogger("spotifybridge");

    public static final Identifier ID = Identifier.fromNamespaceAndPath("spotifybridge", "album_art");
    public static volatile boolean ready;
    public static volatile int width = 1;
    public static volatile int height = 1;

    private ArtTexture() {}

    public static void clear() {
        ready = false;
    }

    public static void update(byte[] png) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try (ByteArrayInputStream in = new ByteArrayInputStream(png)) {
                NativeImage img = NativeImage.read(in);
                DynamicTexture tex = new DynamicTexture(() -> "spotifybridge album art", img);
                mc.getTextureManager().register(ID, tex); // eski dokuyu kendisi değiştirir
                width = img.getWidth();
                height = img.getHeight();
                ready = true;
            } catch (Exception e) {
                ready = false;
                LOG.warn("Kapak okunamadı: {}", e.toString());
            }
        });
    }
}
