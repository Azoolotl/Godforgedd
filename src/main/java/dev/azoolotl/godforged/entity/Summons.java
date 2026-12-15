package dev.azoolotl.godforged.entity;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.ability.Flags;
import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.data.GemData;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.util.Compat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinBruteEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Unit;

import java.util.*;

/**
 * Dominion summons. Ownership is stored as a persistent entity command tag
 * ("godforged_owner:<uuid>"), so it survives chunk unloads and server restarts.
 */
public final class Summons {
    private static final String PREFIX = "godforged_owner:";
    private static final Map<UUID, MobEntity> TRACKED = new HashMap<>();

    private Summons() {}

    public static UUID ownerOf(Entity e) {
        for (String t : e.getCommandTags()) {
            if (t.startsWith(PREFIX)) {
                try {
                    return UUID.fromString(t.substring(PREFIX.length()));
                } catch (IllegalArgumentException ex) {
                    return null;
                }
            }
        }
        return null;
    }

    public static void tag(Entity e, UUID owner) {
        e.addCommandTag(PREFIX + owner);
    }

    public static void track(Entity e) {
        if (e instanceof MobEntity m && ownerOf(m) != null) TRACKED.put(m.getUuid(), m);
    }

    public static void untrack(Entity e) {
        TRACKED.remove(e.getUuid());
    }

    public static int count(UUID owner, EntityType<?> type) {
        int n = 0;
        for (MobEntity m : TRACKED.values()) {
            if (!m.isRemoved() && m.isAlive() && m.getType() == type && owner.equals(ownerOf(m))) n++;
        }
        return n;
    }

    public static int total(UUID owner) {
        int n = 0;
        for (MobEntity m : TRACKED.values()) if (!m.isRemoved() && owner.equals(ownerOf(m))) n++;
        return n;
    }

    public static int removeAll(UUID owner) {
        int n = 0;
        for (MobEntity m : new ArrayList<>(TRACKED.values())) {
            if (owner.equals(ownerOf(m))) {
                // KILLED (not DISCARDED) so the anti-burrow mixin never blocks our own removal
                m.remove(Entity.RemovalReason.KILLED);
                TRACKED.remove(m.getUuid());
                n++;
            }
        }
        return n;
    }

    public static void removeOfType(UUID owner, EntityType<?> type) {
        for (MobEntity m : new ArrayList<>(TRACKED.values())) {
            if (m.getType() == type && owner.equals(ownerOf(m))) {
                m.remove(Entity.RemovalReason.KILLED);
                TRACKED.remove(m.getUuid());
            }
        }
    }

    /** True if {@code summon} must never hurt or target {@code target}. */
    public static boolean protects(Entity summon, Entity target) {
        UUID owner = ownerOf(summon);
        if (owner == null) return false;
        if (target.getUuid().equals(owner)) return true;
        UUID targetOwner = ownerOf(target);
        if (targetOwner != null && targetOwner.equals(owner)) return true;
        if (!(summon.getEntityWorld() instanceof ServerWorld sw)) return false;
        ServerPlayerEntity op = sw.getServer().getPlayerManager().getPlayer(owner);
        if (op == null) return false;
        GemData d = ModData.of(op);
        if (target instanceof PlayerEntity pe && d.trusted.contains(pe.getUuid())) return true;
        return targetOwner != null && d.trusted.contains(targetOwner);
    }

    // ------------------------------------------------------------------ spawning

    /** Nerfed Warden stats (vanilla: 500 health, 30 melee damage, 0.3 speed). */
    private static final double WARDEN_HEALTH = 300.0;
    private static final double WARDEN_DAMAGE = 18.0;
    private static final double WARDEN_SPEED = 0.26;

    /** @return how many brutes actually entered the world (0 = something prevented it; see the log). */
    public static int spawnBrutes(ServerPlayerEntity owner) {
        ServerWorld w = Compat.world(owner);
        int toSpawn = Config.maxPiglins - count(owner.getUuid(), EntityType.PIGLIN_BRUTE);
        int spawned = 0;
        for (int i = 0; i < toSpawn; i++) {
            PiglinBruteEntity b = new PiglinBruteEntity(EntityType.PIGLIN_BRUTE, w);
            place(w, b, owner, i, toSpawn);
            b.setImmuneToZombification(true);
            b.setPersistent();
            b.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
            b.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, StatusEffectInstance.INFINITE, 1, false, true));
            tag(b, owner.getUuid());
            boolean added = w.spawnEntity(b);
            if (added && !b.isRemoved()) {
                track(b);
                spawned++;
                Fx.burst(w, ParticleTypes.SOUL_FIRE_FLAME, b.getPos().add(0, 1, 0), 25, 0.5, 0.08);
                Fx.pillar(w, ParticleTypes.SOUL, b.getPos(), 3, 0.5);
            } else {
                GodForged.LOG.warn("Dominion: Piglin Brute failed to spawn at {} in {} (added={}, removed={})",
                        b.getPos(), w.getRegistryKey().getValue(), added, b.isRemoved());
            }
        }
        return spawned;
    }

    public static boolean spawnWarden(ServerPlayerEntity owner) {
        ServerWorld w = Compat.world(owner);
        removeOfType(owner.getUuid(), EntityType.WARDEN); // only one Warden per owner
        WardenEntity wd = new WardenEntity(EntityType.WARDEN, w);
        place(w, wd, owner, 0, 1);
        Compat.setBase(wd, EntityAttributes.MAX_HEALTH, WARDEN_HEALTH);
        Compat.setBase(wd, EntityAttributes.ATTACK_DAMAGE, WARDEN_DAMAGE);
        Compat.setBase(wd, EntityAttributes.MOVEMENT_SPEED, WARDEN_SPEED);
        wd.setHealth((float) WARDEN_HEALTH);
        wd.setPersistent();
        wd.getBrain().remember(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200L);
        tag(wd, owner.getUuid());
        boolean added = w.spawnEntity(wd);
        if (!added || wd.isRemoved()) {
            GodForged.LOG.warn("Dominion: Warden failed to spawn at {} (added={}, removed={})", wd.getPos(), added, wd.isRemoved());
            return false;
        }
        track(wd);
        return true;
    }

    /** Looks for free space around the owner (several radii / heights) instead of giving up. */
    private static void place(ServerWorld w, MobEntity m, ServerPlayerEntity owner, int index, int n) {
        double base = 2 * Math.PI * index / Math.max(1, n);
        double[] radii = {3.0, 2.2, 4.0, 1.5, 0.0};
        for (double r : radii) {
            for (int dy = 0; dy <= 3; dy++) {
                for (int k = 0; k < 4; k++) {
                    double a = base + k * Math.PI / 2;
                    m.setPosition(owner.getX() + Math.cos(a) * r, owner.getY() + dy, owner.getZ() + Math.sin(a) * r);
                    if (w.isSpaceEmpty(m)) {
                        m.setYaw(owner.getYaw());
                        return;
                    }
                }
            }
        }
        m.setPosition(owner.getX(), owner.getY(), owner.getZ());
        m.setYaw(owner.getYaw());
    }

    // ------------------------------------------------------------------ AI control

    /**
     * Runs every 5 ticks. Brain-driven mobs choose their own targets, so we (1) strip any protected
     * target they picked, (2) hand them a real enemy, (3) keep them near the owner and (4) stop
     * Wardens from burrowing. Mixins veto protected targets at the source; this is the safety net.
     */
    public static void tick(MinecraftServer server) {
        if (Flags.tick % 5 != 0 || TRACKED.isEmpty()) return;
        for (MobEntity m : new ArrayList<>(TRACKED.values())) {
            if (m.isRemoved() || !m.isAlive()) {
                TRACKED.remove(m.getUuid());
                continue;
            }
            StatusEffectInstance legacyGlow = m.getStatusEffect(StatusEffects.GLOWING);
            if (legacyGlow != null && legacyGlow.isInfinite()) m.removeStatusEffect(StatusEffects.GLOWING); // left over from 1.1.0
            if (m instanceof WardenEntity) {
                m.getBrain().remember(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200L);
            }
            LivingEntity cur = Compat.attackTarget(m);
            if (cur != null && (!cur.isAlive() || protects(m, cur))) {
                Compat.clearAttackTarget(m);
                cur = null;
            }
            UUID ownerId = ownerOf(m);
            ServerPlayerEntity owner = ownerId == null ? null : server.getPlayerManager().getPlayer(ownerId);
            if (owner == null || owner.getEntityWorld() != m.getEntityWorld()) continue;

            // Defend the owner first: whoever hurt them (or whom they are fighting) takes priority over anything else.
            LivingEntity defend = owner.getAttacker();
            if (defend != null && defend != cur && Targeting.valid(owner, defend) && defend.distanceTo(m) < 40) {
                assignTarget(m, defend);
                continue;
            }
            if (cur != null) {
                if (m instanceof PiglinBruteEntity) rememberAnger(m, cur); // keep the brute's own AI in agreement
                continue;
            }
            LivingEntity pick = pickTarget(owner, m);
            if (pick != null) {
                assignTarget(m, pick);
                continue;
            }
            double dist = m.distanceTo(owner);
            if (dist > 40) {
                Compat.teleport(m, owner.getX() + 1.5, owner.getY(), owner.getZ() + 1.5);
            } else if (dist > 8) {
                m.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(owner, 1.25f, 3));
            }
        }
    }

    /**
     * A Piglin Brute's fight task forgets any ATTACK_TARGET that its own target logic (PiglinBruteBrain#getTarget)
     * does not return, and that logic only knows ANGRY_AT, the nearest visible player and its nemesis. Setting
     * ATTACK_TARGET alone therefore never worked: the brain dropped it on the next tick, so the summoned brutes
     * stood around. ANGRY_AT is the memory that logic reads first, so we set that as well.
     */
    private static void assignTarget(MobEntity m, LivingEntity target) {
        Compat.setAttackTarget(m, target);
        if (m instanceof PiglinBruteEntity) rememberAnger(m, target);
    }

    private static void rememberAnger(MobEntity m, LivingEntity target) {
        m.getBrain().remember(MemoryModuleType.ANGRY_AT, target.getUuid(), 600L);
    }

    private static LivingEntity pickTarget(ServerPlayerEntity owner, MobEntity m) {
        LivingEntity a = owner.getAttacker();
        if (a != null && Targeting.valid(owner, a) && a.distanceTo(m) < 40) return a;
        LivingEntity b = owner.getAttacking();
        if (b != null && Targeting.valid(owner, b) && b.distanceTo(m) < 40) return b;
        for (LivingEntity e : Targeting.nearby(owner, m.getPos(), 20)) {
            if (e instanceof PlayerEntity || e instanceof HostileEntity || ownerOf(e) != null) return e;
        }
        return null;
    }
}
