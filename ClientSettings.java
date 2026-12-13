package dev.azoolotl.godforged.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.azoolotl.godforged.GodForged;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Per-player visual settings (config/godforged-client.json). Change in game with /gfx. */
public final class ClientSettings {
    public enum Quality {
        LOW(0.35f, 160), MEDIUM(0.7f, 420), HIGH(1.0f, 1000);

        /** Multiplier applied to every requested particle count. */
        public final float scale;
        /** Hard cap on particles this mod may spawn per client tick. */
        public final int budget;

        Quality(float scale, int budget) {
            this.scale = scale;
            this.budget = budget;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Quality quality = Quality.MEDIUM;
    public static boolean cameraEffects = true;  // screen shake + FOV emphasis
    public static float shakeIntensity = 1.0f;   // 0 .. 2
    public static boolean auras = true;          // idle gem auras

    private static final class Raw {
        String quality = "MEDIUM";
        boolean cameraEffects = true;
        float shakeIntensity = 1.0f;
        boolean auras = true;
    }

    private ClientSettings() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("godforged-client.json");
    }

    public static void load() {
        try {
            if (!Files.exists(file())) {
                save();
                return;
            }
            try (Reader r = Files.newBufferedReader(file())) {
                Raw raw = GSON.fromJson(r, Raw.class);
                if (raw == null) return;
                try {
                    quality = Quality.valueOf(raw.quality.toUpperCase());
                } catch (Exception ignored) {
                    quality = Quality.MEDIUM;
                }
                cameraEffects = raw.cameraEffects;
                shakeIntensity = Math.max(0f, Math.min(2f, raw.shakeIntensity));
                auras = raw.auras;
            }
        } catch (Exception e) {
            GodForged.LOG.error("Failed to load client settings", e);
        }
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(file())) {
            Raw raw = new Raw();
            raw.quality = quality.name();
            raw.cameraEffects = cameraEffects;
            raw.shakeIntensity = shakeIntensity;
            raw.auras = auras;
            GSON.toJson(raw, w);
        } catch (Exception e) {
            GodForged.LOG.error("Failed to save client settings", e);
        }
    }
}
