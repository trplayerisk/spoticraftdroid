package dev.spotifybridge.mod;

/** Hazır profiller. Kullanıcı profilleri Config.slots içinde saklanır. */
public final class Profiles {
    public static final String[] BUILTIN = {"minimal", "rgb", "cinematic", "classic"};

    private Profiles() {}

    public static boolean isBuiltin(String name) {
        if (name == null) return false;
        for (String b : BUILTIN) if (b.equalsIgnoreCase(name)) return true;
        return false;
    }

    /** Hazır profilin yeni bir kopyasını döndürür; bilinmeyen ad için null. */
    public static Visual builtin(String name) {
        if (!isBuiltin(name)) return null;
        Visual v = new Visual();
        switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "minimal" -> {
                v.hud = "pill";
                v.layout = "scatter";
                v.scale = 0.8;
                v.opacity = 85;
                v.font = "spotifybridge:poppins_bold";
                v.uppercase = false;
                v.animSpeed = 0.8;
                v.animPop = false;
                v.distance = 8.0;
                v.spread = 50;
                v.maxWords = 24;
            }
            case "rgb" -> {
                v.colorMode = "rgb";
                v.rgbSpeed = 1.5;
                v.glow = true;
                v.glowIntensity = 60;
                v.glowSize = 1.8;
                v.glowColorMode = "text";
                v.animSpeed = 1.3;
            }
            case "cinematic" -> {
                v.hud = "card";
                v.scale = 1.35;
                v.distance = 11.0;
                v.spread = 45;
                v.heightDeg = 14;
                v.spacing = 1.3;
                v.font = "spotifybridge:serif_bold_italic";
                v.uppercase = false;
                v.animSpeed = 0.6;
                v.glow = true;
                v.glowIntensity = 35;
                v.glowSize = 2.2;
                v.glowColorMode = "accent";
            }
            case "classic" -> {
                v.font = "minecraft:default|bold";
                v.layout = "scatter";
                v.colorMode = "manual";
                v.textColor = "FFFFFF";
                v.border = true;
                v.borderWidth = 1.0;
                v.borderColor = "auto";
            }
            default -> {
                // erişilemez: isBuiltin kontrol etti
            }
        }
        return v.clamp();
    }
}
