package dev.azoolotl.godforged.entity.boss;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.azoolotl.godforged.GodForged;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.World;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Tiny per-world file (godforged_arena.json) that survives crashes and restarts. It remembers where an arena
 * exists (so it can always be cleaned up) and where players must be returned to (so nobody is stranded
 * 40 blocks up in the sky if they left or the server stopped mid-fight).
 */
public final class ArenaStore {
    public static final class ArenaEntry {
        public String dim;
        public int x, y, z, radius;
    }

    public static final class ReturnEntry {
        public String uuid;
        public String dim;
        public double x, y, z;
        public float yaw, pitch;
    }

    public static final class Data {
        public List<ArenaEntry> arenas = new ArrayList<>();
        public List<ReturnEntry> returns = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data = new Data();
    private static Path path;

    private ArenaStore() {}

    public static Data data() {
        return data;
    }

    public static void load(MinecraftServer server) {
        path = server.getSavePath(WorldSavePath.ROOT).resolve("godforged_arena.json");
        data = new Data();
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path)) {
                    Data d = GSON.fromJson(r, Data.class);
                    if (d != null) data = d;
                }
            }
        } catch (Exception e) {
            GodForged.LOG.error("Could not read godforged_arena.json", e);
        }
    }

    public static void save() {
        if (path == null) return;
        try (Writer w = Files.newBufferedWriter(path)) {
            GSON.toJson(data, w);
        } catch (Exception e) {
            GodForged.LOG.error("Could not write godforged_arena.json", e);
        }
    }

    public static ServerWorld world(MinecraftServer server, String dim) {
        Identifier id = Identifier.tryParse(dim);
        return id == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
    }

    public static String dimOf(ServerWorld w) {
        RegistryKey<World> k = w.getRegistryKey();
        return k.getValue().toString();
    }
}
