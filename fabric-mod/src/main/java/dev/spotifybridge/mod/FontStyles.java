package dev.spotifybridge.mod;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.Random;

/** Ayarlardaki font tanımından (örn. "spotifybridge:anton|bold") bir yazı stili üretir. */
final class FontStyles {
    private FontStyles() {}

    /** Kelime yerleşiminde: karışık modda rastgele, aksi halde seçili font. */
    static Style pick(Visual v, Random rng) {
        Config cfg = Config.get();
        String spec = v.font.equals("mixed") ? cfg.fonts.get(rng.nextInt(cfg.fonts.size())) : v.font;
        return build(v, spec);
    }

    /** Menü önizlemesi için deterministik: karışık modda i. font. */
    static Style sample(Visual v, int i) {
        Config cfg = Config.get();
        String spec = v.font.equals("mixed") ? cfg.fonts.get(i % cfg.fonts.size()) : v.font;
        return build(v, spec);
    }

    private static Style build(Visual v, String spec) {
        String[] parts = spec.split("\\|");
        String id = parts[0].trim();
        int colon = id.indexOf(':');
        String ns = colon > 0 ? id.substring(0, colon) : "minecraft";
        String path = colon > 0 ? id.substring(colon + 1) : id;
        Style st;
        try {
            st = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(ns, path)));
        } catch (RuntimeException e) {
            st = Style.EMPTY; // geçersiz font adı: varsayılan font
        }
        boolean bold = false;
        boolean italic = false;
        for (int i = 1; i < parts.length; i++) {
            String flag = parts[i].trim();
            if (flag.equalsIgnoreCase("bold")) bold = true;
            else if (flag.equalsIgnoreCase("italic")) italic = true;
        }
        if (v.weight.equals("bold")) bold = true;
        if (v.weight.equals("normal")) bold = false;
        if (bold) st = st.withBold(true);
        if (italic) st = st.withItalic(true);
        return st;
    }
}
