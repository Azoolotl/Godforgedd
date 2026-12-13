package dev.azoolotl.godforged.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.azoolotl.godforged.GodForged;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Simple JSON config in config/godforged.json. Reloadable with /godforged reload. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static int maxPiglins = 5;
    public static boolean ascensionBreaksBlocks = true;
    public static boolean cratersBreakBlocks = true;
    public static int blockBreakCapPerAction = 1800;
    public static int blockBreakCapPerTick = 140;
    public static int orbitalBlockCap = 7000;
    public static int vfxRange = 80;
    public static boolean cameraEffects = true;
    public static double damageScale = 1.0;
    public static boolean reissueGemsOnRespawn = true;

    private static final class Raw {
        int maxPiglins = 5;
        boolean ascensionBreaksBlocks = true;
        boolean cratersBreakBlocks = true;
        int blockBreakCapPerAction = 1800;
        int blockBreakCapPerTick = 140;
        int orbitalBlockCap = 7000;
        int vfxRange = 80;
        boolean cameraEffects = true;
        double damageScale = 1.0;
        boolean reissueGemsOnRespawn = true;
    }

    private Config() {}

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("godforged.json");
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) {
                    Raw raw = GSON.fromJson(r, Raw.class);
                    if (raw != null) apply(raw);
                }
            } else {
                try (Writer w = Files.newBufferedWriter(file)) {
                    GSON.toJson(new Raw(), w);
                }
            }
        } catch (Exception e) {
            GodForged.LOG.error("Failed to load config, using defaults", e);
        }
    }

    private static void apply(Raw r) {
        maxPiglins = Math.max(1, Math.min(12, r.maxPiglins));
        ascensionBreaksBlocks = r.ascensionBreaksBlocks;
        cratersBreakBlocks = r.cratersBreakBlocks;
        blockBreakCapPerAction = Math.max(50, r.blockBreakCapPerAction);
        blockBreakCapPerTick = Math.max(20, r.blockBreakCapPerTick);
        orbitalBlockCap = Math.max(200, r.orbitalBlockCap);
        vfxRange = Math.max(16, Math.min(160, r.vfxRange));
        cameraEffects = r.cameraEffects;
        damageScale = Math.max(0.1, Math.min(5.0, r.damageScale));
        reissueGemsOnRespawn = r.reissueGemsOnRespawn;
    }
}
