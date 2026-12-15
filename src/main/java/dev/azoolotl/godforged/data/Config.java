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
    // --- The First Forgemaster
    public static boolean bossEnabled = true;
    public static double bossHealth = 1200;
    public static double bossDamage = 12;
    public static double bossMoveSpeed = 0.28;
    public static double bossKnockbackResistance = 0.9;
    public static double bossPlayerScaling = 0.5;   // +50 % health and +25 % damage per extra player (max 6 counted)
    public static int bossArenaRadius = 22;
    public static int bossArenaAltitude = 40;       // arena floats this many blocks above the summon position
    public static double bossRewardMinDamageShare = 0.02; // a player must deal 2 % of the boss's health to earn a core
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
        boolean bossEnabled = true;
        double bossHealth = 1200;
        double bossDamage = 12;
        double bossMoveSpeed = 0.28;
        double bossKnockbackResistance = 0.9;
        double bossPlayerScaling = 0.5;
        int bossArenaRadius = 22;
        int bossArenaAltitude = 40;
        double bossRewardMinDamageShare = 0.02;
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
        bossEnabled = r.bossEnabled;
        bossHealth = Math.max(50, Math.min(1_000_000, r.bossHealth));
        bossDamage = Math.max(1, Math.min(500, r.bossDamage));
        bossMoveSpeed = Math.max(0.05, Math.min(1.0, r.bossMoveSpeed));
        bossKnockbackResistance = Math.max(0, Math.min(1, r.bossKnockbackResistance));
        bossPlayerScaling = Math.max(0, Math.min(2, r.bossPlayerScaling));
        bossArenaRadius = Math.max(16, Math.min(40, r.bossArenaRadius));
        bossArenaAltitude = Math.max(12, Math.min(120, r.bossArenaAltitude));
        bossRewardMinDamageShare = Math.max(0, Math.min(1, r.bossRewardMinDamageShare));
        cameraEffects = r.cameraEffects;
        damageScale = Math.max(0.1, Math.min(5.0, r.damageScale));
        reissueGemsOnRespawn = r.reissueGemsOnRespawn;
    }
}
