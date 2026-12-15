package dev.azoolotl.godforged.entity.boss;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.entity.ModEntities;
import dev.azoolotl.godforged.item.ModItems;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * The single, server-wide Forgemaster encounter: arena lifecycle, participants, return positions, reward
 * distribution and cleanup. Only one encounter can exist at a time, which is what prevents duplicate summons.
 */
public final class Encounter {
    public enum Stage { BUILDING, ACTIVE, DEFEATED, CLEARING }

    private static Encounter current;

    public final ServerWorld world;
    public final Arena arena;
    private Stage stage = Stage.BUILDING;
    private UUID bossId;
    private int countdown;
    private int emptyTicks;
    private final List<ServerPlayerEntity> pendingTeleport = new ArrayList<>();
    private final Map<UUID, Float> damage = new HashMap<>();
    private final Set<UUID> rewarded = new HashSet<>();
    public final Set<UUID> minions = new HashSet<>();
    private float bossMaxHealth = 1;

    private Encounter(ServerWorld world, Arena arena) {
        this.world = world;
        this.arena = arena;
    }

    public static Encounter current() {
        return current;
    }

    public Stage stage() {
        return stage;
    }

    // ------------------------------------------------------------------ lifecycle

    /** @return null on success, otherwise the reason it could not start. */
    public static String summon(ServerWorld w, Vec3d at, ServerPlayerEntity summoner) {
        if (!Config.bossEnabled) return "The Forgemaster is disabled in the config.";
        if (current != null) return "An encounter is already in progress (use /godforged boss status or reset).";
        int y = (int) Math.floor(at.y) + Config.bossArenaAltitude;
        int topLimit = w.getBottomY() + w.getHeight() - 30;
        if (y > topLimit) y = topLimit;
        if (y < at.y + 14) return "There is not enough room above this spot for the Origin Forge.";
        BlockPos center = new BlockPos((int) Math.floor(at.x), y, (int) Math.floor(at.z));
        Arena arena = new Arena(center, Config.bossArenaRadius);
        Encounter e = new Encounter(w, arena);
        e.pendingTeleport.add(summoner);
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p != summoner && p.isAlive() && !p.isSpectator() && p.squaredDistanceTo(at) <= 20 * 20) e.pendingTeleport.add(p);
        }
        arena.beginBuild(1);
        ArenaStore.ArenaEntry entry = new ArenaStore.ArenaEntry();
        entry.dim = ArenaStore.dimOf(w);
        entry.x = center.getX();
        entry.y = center.getY();
        entry.z = center.getZ();
        entry.radius = arena.radius;
        ArenaStore.data().arenas.add(entry);
        ArenaStore.save();
        current = e;
        for (ServerPlayerEntity p : e.pendingTeleport) Msg.chat(p, "The Origin Forge is taking shape above you...");
        return null;
    }

    /** Called once per server tick. */
    public static void tick(MinecraftServer server) {
        if (current != null) current.tickInstance();
    }

    private void tickInstance() {
        switch (stage) {
            case BUILDING -> {
                if (arena.tickQueue(world, 900)) start();
            }
            case ACTIVE -> {
                if (world.getTime() % 10 == 0) activeChecks();
            }
            case DEFEATED -> {
                if (--countdown <= 0) beginClearing();
            }
            case CLEARING -> {
                if (arena.tickQueue(world, 1200)) finish();
            }
        }
    }

    private void start() {
        List<ServerPlayerEntity> team = new ArrayList<>();
        for (ServerPlayerEntity p : pendingTeleport) if (p.isAlive() && !p.isRemoved() && p.getEntityWorld() == world) team.add(p);
        pendingTeleport.clear();
        if (team.isEmpty()) {
            beginClearing();
            return;
        }
        Vec3d top = arena.top();
        for (int i = 0; i < team.size(); i++) {
            ServerPlayerEntity p = team.get(i);
            saveReturn(p);
            double a = 2 * Math.PI * i / team.size() + Math.PI / 6;
            double r = arena.radius - 9;
            double x = top.x + Math.cos(a) * r, z = top.z + Math.sin(a) * r;
            float yaw = (float) Math.toDegrees(Math.atan2(top.z - z, top.x - x)) - 90f;
            Compat.teleportFacing(p, x, top.y, z, yaw, 0f);
            Compat.launch(p, Vec3d.ZERO);
            Msg.chat(p, "You stand within the Origin Forge. Something ancient wakes.");
        }
        ForgemasterEntity boss = new ForgemasterEntity(ModEntities.FORGEMASTER, world);
        boss.begin(this, team.size());
        bossMaxHealth = boss.getMaxHealth();
        boss.setPosition(top.x, top.y + 4, top.z);
        world.spawnEntity(boss);
        bossId = boss.getUuid();
        stage = Stage.ACTIVE;
    }

    private void activeChecks() {
        Entity b = bossId == null ? null : world.getEntity(bossId);
        if (!(b instanceof ForgemasterEntity boss) || !boss.isAlive()) {
            if (stage == Stage.ACTIVE) abort("The Forgemaster is gone.");
            return;
        }
        List<ServerPlayerEntity> team = participants();
        emptyTicks = team.isEmpty() ? emptyTicks + 10 : 0;
        if (emptyTicks >= 600) { // everyone left or died: reset instead of leaving a boss with no one to fight
            abort("No challengers remain.");
            return;
        }
        // boundaries: keep everyone on the platform, rescue anyone who falls
        Vec3d top = arena.top();
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!p.isAlive() || p.isSpectator() || !hasReturn(p.getUuid())) continue;
            double dx = p.getX() - top.x, dz = p.getZ() - top.z;
            double h = Math.sqrt(dx * dx + dz * dz);
            if (h > arena.radius + 2 || p.getY() < top.y - 10) {
                double k = h < 1e-3 ? 0 : (arena.radius - 4) / h;
                Compat.teleportFacing(p, top.x + dx * (h < 1e-3 ? 0 : Math.min(1.0, k)), top.y + 0.5, top.z + dz * (h < 1e-3 ? 0 : Math.min(1.0, k)), p.getYaw(), p.getPitch());
                Compat.launch(p, Vec3d.ZERO);
                Msg.bar(p, "The Origin Forge will not let you leave.");
            }
        }
    }

    /** Living, non-spectator players inside the arena volume. */
    public List<ServerPlayerEntity> participants() {
        List<ServerPlayerEntity> out = new ArrayList<>();
        Vec3d top = arena.top();
        double lim = (arena.radius + 8) * (double) (arena.radius + 8);
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            double dx = p.getX() - top.x, dz = p.getZ() - top.z;
            if (dx * dx + dz * dz <= lim && Math.abs(p.getY() - top.y) < 45) out.add(p);
        }
        return out;
    }

    public void recordDamage(UUID player, float amount) {
        damage.merge(player, amount, Float::sum);
    }

    // ------------------------------------------------------------------ end states

    /** The boss finished its death sequence: reward once per qualified player, then wind down. */
    public void onBossDefeated() {
        if (stage != Stage.ACTIVE) return;
        stage = Stage.DEFEATED;
        countdown = 300; // 15 s to loot and celebrate
        double need = bossMaxHealth * Config.bossRewardMinDamageShare;
        for (ServerPlayerEntity p : participants()) {
            float dealt = damage.getOrDefault(p.getUuid(), 0f);
            if (dealt < need || !rewarded.add(p.getUuid())) continue; // never rewarded twice
            ItemStack core = new ItemStack(ModItems.FORGEMASTERS_CORE);
            if (!p.getInventory().insertStack(core)) p.dropItem(core, false);
            Msg.chat(p, "The Forgemaster's Core is yours.");
        }
        for (ServerPlayerEntity p : participants()) Msg.chat(p, "The First Forgemaster is no more. The forge will close in 15 seconds.");
    }

    /** Forced end (command, boss lost, everyone gone). */
    public void abort(String reason) {
        if (stage == Stage.CLEARING) return;
        discardBossAndMinions();
        for (ServerPlayerEntity p : participants()) Msg.chat(p, reason);
        beginClearing();
    }

    private void discardBossAndMinions() {
        if (bossId != null) {
            Entity b = world.getEntity(bossId);
            if (b instanceof ForgemasterEntity f) f.cleanupForEnd();
            if (b != null) b.discard();
        }
        for (UUID u : minions) {
            Entity m = world.getEntity(u);
            if (m != null) m.discard();
        }
        minions.clear();
    }

    private void beginClearing() {
        discardBossAndMinions();
        arena.removeTemps(world);
        returnEveryone();
        arena.beginClear();
        stage = Stage.CLEARING;
    }

    private void finish() {
        ArenaStore.data().arenas.removeIf(a -> a.x == arena.center.getX() && a.y == arena.center.getY() && a.z == arena.center.getZ());
        ArenaStore.save();
        current = null;
    }

    /** Server shutting down: finish the cleanup synchronously so nothing is left behind. */
    public static void shutdown(MinecraftServer server) {
        Encounter e = current;
        if (e == null) return;
        e.discardBossAndMinions();
        e.arena.removeTemps(e.world);
        e.returnEveryone();
        if (e.stage != Stage.CLEARING) e.arena.beginClear();
        e.arena.tickQueue(e.world, Integer.MAX_VALUE);
        e.finish();
    }

    // ------------------------------------------------------------------ return positions

    private void saveReturn(ServerPlayerEntity p) {
        ArenaStore.data().returns.removeIf(r -> r.uuid.equals(p.getUuid().toString()));
        ArenaStore.ReturnEntry r = new ArenaStore.ReturnEntry();
        r.uuid = p.getUuid().toString();
        r.dim = ArenaStore.dimOf(world);
        r.x = p.getX();
        r.y = p.getY();
        r.z = p.getZ();
        r.yaw = p.getYaw();
        r.pitch = p.getPitch();
        ArenaStore.data().returns.add(r);
        ArenaStore.save();
    }

    private boolean hasReturn(UUID id) {
        for (ArenaStore.ReturnEntry r : ArenaStore.data().returns) if (r.uuid.equals(id.toString())) return true;
        return false;
    }

    private void returnEveryone() {
        for (ServerPlayerEntity p : world.getPlayers()) returnPlayer(p, false);
    }

    /** Teleports a player with a saved return position back to it (same dimension only) and forgets it. */
    private static boolean returnPlayer(ServerPlayerEntity p, boolean silent) {
        ArenaStore.ReturnEntry found = null;
        for (ArenaStore.ReturnEntry r : ArenaStore.data().returns) if (r.uuid.equals(p.getUuid().toString())) found = r;
        if (found == null) return false;
        String dim = ArenaStore.dimOf(Compat.world(p));
        if (!dim.equals(found.dim)) return false;
        Compat.teleportFacing(p, found.x, found.y, found.z, found.yaw, found.pitch);
        Compat.launch(p, Vec3d.ZERO);
        Flags.touch(p);
        ArenaStore.data().returns.remove(found);
        ArenaStore.save();
        if (!silent) Msg.chat(p, "You are returned to where you stood.");
        return true;
    }

    /** A player joins: if their last position was inside an arena that no longer exists, bring them home. */
    public static void onJoin(ServerPlayerEntity p) {
        Encounter e = current;
        boolean inActiveFight = e != null && e.stage != Stage.CLEARING && e.world == p.getEntityWorld() && e.hasReturn(p.getUuid());
        if (!inActiveFight) returnPlayer(p, true);
    }

    public static void onDisconnect(ServerPlayerEntity p) {
        // return entries stay on disk: they are applied the next time the player joins and no fight is running
    }

    // ------------------------------------------------------------------ crash recovery + status

    public static void recover(MinecraftServer server) {
        ArenaStore.load(server);
        List<ArenaStore.ArenaEntry> left = new ArrayList<>(ArenaStore.data().arenas);
        for (ArenaStore.ArenaEntry a : left) {
            ServerWorld w = ArenaStore.world(server, a.dim);
            if (w != null) {
                int n = Arena.clearFootprint(w, new BlockPos(a.x, a.y, a.z), a.radius);
                GodForged.LOG.info("Removed {} leftover Origin Forge blocks at {}, {}, {} ({})", n, a.x, a.y, a.z, a.dim);
            }
        }
        ArenaStore.data().arenas.clear();
        ArenaStore.save();
    }

    public String status() {
        Entity b = bossId == null ? null : world.getEntity(bossId);
        StringBuilder sb = new StringBuilder("Stage: ").append(stage);
        sb.append(", arena at ").append(arena.center.getX()).append(' ').append(arena.center.getY()).append(' ').append(arena.center.getZ());
        sb.append(", players: ").append(participants().size());
        if (b instanceof ForgemasterEntity f) {
            sb.append(", boss: ").append(Math.round(f.getHealth())).append('/').append(Math.round(f.getMaxHealth()))
                    .append(" HP, phase ").append(f.getPhase()).append(", ").append(f.stateName());
        } else sb.append(", boss: none");
        if (stage == Stage.BUILDING) sb.append(", blocks left to place: ").append(arena.pending());
        return sb.toString();
    }

    /** Tiny helper so Encounter does not depend on the ability package for a no-op. */
    private static final class Flags {
        static void touch(ServerPlayerEntity p) {
            dev.azoolotl.godforged.ability.Flags.of(p).noFallUntil = dev.azoolotl.godforged.ability.Flags.tick + 60;
        }
    }
}
