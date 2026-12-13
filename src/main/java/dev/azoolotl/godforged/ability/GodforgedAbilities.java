package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.GlideFx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import dev.azoolotl.godforged.util.Terrain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.stream.Collectors;

/** GODFORGED gem: Divine Ascension (G) and Heaven's Punishment (H). */
public final class GodforgedAbilities {
    private static final int ASCENT_TICKS = 140; // 7 seconds
    private static final double ASCENT_SPEED = 1.5; // blocks per tick (30 b/s)
    private static final int MAX_CAPTURED = 12;
    private static final float DRAG_DAMAGE_PER_SECOND = 6f;
    private static final float PUNCH_DAMAGE = 15f;
    private static final float FINAL_SLAM_DAMAGE = 20f;

    private GodforgedAbilities() {}

    // ===================================================================== DIVINE ASCENSION

    public static boolean ascension(ServerPlayerEntity p) {
        Scheduler.add(p.getUuid(), new Ascension(p.getUuid()), true);
        return true;
    }

    private static final class Ascension extends PlayerTask {
        /** captured entity -> ticks it has been dragged (drives the 6 damage/second tick). */
        private final Map<UUID, Integer> captured = new LinkedHashMap<>();
        private boolean started;
        private boolean prevAllowFlying;
        private Vec3d lastLook = Vec3d.ZERO;

        Ascension(UUID id) {
            super(id);
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (!started) {
                started = true;
                prevAllowFlying = p.getAbilities().allowFlying;
                // Server-side only (no client sync): stops vanilla's "Flying is not enabled" kick
                // during the 7 s flight without letting the client double-tap-fly.
                p.getAbilities().allowFlying = true;
                p.setNoGravity(true);
                Flags.F f = Flags.of(p);
                GlideFx.set(p, true);        // elytra flight pose, shown client-side only (never the real gliding flag)
                f.untouchableUntil = Flags.tick + ASCENT_TICKS + 10; // unhittable while flying
                f.noFallUntil = Flags.tick + ASCENT_TICKS + 100;
                Vec3d at = p.getEntityPos();
                Compat.lightning(w, at);
                Fx.burst(w, ParticleTypes.SONIC_BOOM, at.add(0, 1, 0), 1, 0, 0);
                Wave.spawn(w, at.add(0, 0.2, 0), ParticleTypes.END_ROD, 9, 8, 0);
                Wave.spawn(w, at.add(0, 0.2, 0), ParticleTypes.FLAME, 6, 6, 1);
                Compat.sound(w, at, SoundEvents.ITEM_TRIDENT_RIPTIDE_3, 1.6f, 0.7f);
                Compat.sound(w, at, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.6f);
                CameraFx.shake(w, at, 28, 0.6f, 8, 0f);
            }
            if (t >= ASCENT_TICKS) return true;

            Vec3d look = p.getRotationVector();
            lastLook = look;
            Compat.launch(p, look.multiply(ASCENT_SPEED)); // follows the camera every tick
            Vec3d body = p.getEntityPos().add(0, p.getHeight() * 0.5, 0);

            if (Config.ascensionBreaksBlocks) {
                // Break a few blocks AHEAD so the client never collides with a block it hasn't been told is gone
                Terrain.carveBox(w, body.add(look.multiply(3.4)), 2.0, Config.blockBreakCapPerTick);
            }

            // capture entities in the flight path (one-off impact damage)
            Vec3d front = body.add(look.multiply(2.0));
            if (captured.size() < MAX_CAPTURED) {
                for (LivingEntity e : Targeting.nearby(p, front, 3.5)) {
                    if (captured.size() >= MAX_CAPTURED) break;
                    if (captured.putIfAbsent(e.getUuid(), 0) == null) {
                        Combat.hit(p, e, 14f);
                        Fx.burst(w, ParticleTypes.CRIT, e.getEntityPos().add(0, e.getHeight() * 0.5, 0), 25, 0.4, 0.4);
                        Compat.sound(w, e.getEntityPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.3f, 0.7f);
                    }
                }
            }

            // drag them along; every full second of being dragged costs 6 health until the ability ends
            Vec3d anchor = body.add(look.multiply(2.6));
            for (Iterator<Map.Entry<UUID, Integer>> it = captured.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Integer> en = it.next();
                Entity e = w.getEntity(en.getKey());
                if (e instanceof LivingEntity le && le.isAlive()) {
                    int held = en.getValue() + 1;
                    en.setValue(held);
                    Compat.teleport(le, anchor.x, anchor.y - le.getHeight() * 0.5, anchor.z);
                    le.setVelocity(Vec3d.ZERO);
                    Compat.resetFall(le);
                    if (held % 20 == 0) {
                        Combat.hit(p, le, DRAG_DAMAGE_PER_SECOND);
                        Fx.burst(w, ParticleTypes.CRIT, le.getEntityPos().add(0, le.getHeight() * 0.5, 0), 12, 0.3, 0.3);
                        Fx.burst(w, ParticleTypes.END_ROD, le.getEntityPos().add(0, le.getHeight() * 0.5, 0), 8, 0.3, 0.05);
                        Compat.sound(w, le.getEntityPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.8f);
                    }
                } else {
                    it.remove();
                }
            }

            // golden feathered wings + gold-white helix trail; widened FOV sells the speed
            if (t % 2 == 0) Fx.wings(w, ParticleTypes.END_ROD, body, look, 1.0);
            if (t % 20 == 0) CameraFx.owner(p, 0.0f, 24, 0.10f);
            if (t % 20 == 10) GlideFx.set(p, true); // refresh for players who started tracking mid-flight
            Vec3d tail = body.subtract(look.multiply(1.4));
            Fx.helix(w, ParticleTypes.END_ROD, tail, look, 1.2, t, 3);
            Fx.helix(w, ParticleTypes.FLAME, tail, look, 0.7, t + 2, 2);
            Compat.particles(w, ParticleTypes.GLOW, tail, 3, 0.25, 0.25, 0.25, 0.02);
            if (t % 20 == 0) Compat.sound(w, p.getEntityPos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP, 1.2f, 1.4f);
            return false;
        }

        @Override
        protected void cleanup(ServerPlayerEntity p) {
            if (p == null || !started) return;
            ServerWorld w = Compat.world(p);
            p.setNoGravity(false);
            GlideFx.set(p, false);
            p.getAbilities().allowFlying = prevAllowFlying;
            Vec3d look = lastLook.lengthSquared() < 1e-6 ? p.getRotationVector() : lastLook;
            Vec3d flat = new Vec3d(look.x, 0, look.z);
            if (p.isAlive()) {
                // release captured entities with powerful knockback (damage only if the owner survived)
                for (UUID u : captured.keySet()) {
                    Entity e = w.getEntity(u);
                    if (e instanceof LivingEntity le && le.isAlive()) {
                        Combat.hit(p, le, 10f);
                        if (le.isAlive()) Combat.knock(le, p.getEntityPos(), 2.4, 0.9, flat);
                        Fx.burst(w, ParticleTypes.EXPLOSION, le.getEntityPos().add(0, 1, 0), 1, 0, 0);
                    }
                }
                // normal movement again: no residual flight velocity, no fall damage
                Compat.launch(p, new Vec3d(flat.x * 0.3, 0, flat.z * 0.3));
                Flags.F f = Flags.of(p);
                f.untouchableUntil = Math.min(f.untouchableUntil, Flags.tick + 10);
                Vec3d at = p.getEntityPos().add(0, 1, 0);
                Fx.burst(w, ParticleTypes.SONIC_BOOM, at, 1, 0, 0);
                Fx.burst(w, ParticleTypes.END_ROD, at, 40, 0.8, 0.2);
                Wave.spawn(w, p.getEntityPos().add(0, 0.5, 0), ParticleTypes.END_ROD, 8, 6, 0);
                Compat.sound(w, p.getEntityPos(), SoundEvents.ITEM_TRIDENT_THUNDER, 1.5f, 1.2f);
                CameraFx.shake(w, p.getEntityPos(), 28, 0.5f, 8, 0f);
            }
        }
    }

    // ===================================================================== HEAVEN'S PUNISHMENT

    public static boolean punishment(ServerPlayerEntity p) {
        List<LivingEntity> targets = Targeting.nearby(p, p.getEntityPos(), 14).stream()
                .sorted(Comparator.comparingDouble(e -> e.getEntityPos().squaredDistanceTo(p.getEntityPos())))
                .limit(5).collect(Collectors.toList());
        if (targets.isEmpty()) {
            Msg.bar(p, "No valid targets nearby.");
            return false;
        }
        Scheduler.add(p.getUuid(), new Punishment(p.getUuid(), targets), true);
        return true;
    }

    private static final class Held {
        final UUID id;
        final Vec3d origin;
        final boolean hadNoGravity;
        int freeUntil = -1; // while t < freeUntil the target flies freely after a punch

        Held(LivingEntity e) {
            id = e.getUuid();
            origin = e.getEntityPos();
            hadNoGravity = e.hasNoGravity();
        }
    }

    private static final class Punishment extends PlayerTask {
        private static final int LIFT_TICKS = 12;
        private static final int PUNCH_START = 12;
        private static final int PUNCH_INTERVAL = 14;
        private static final int PUNCHES = 6;
        private static final int RETURN_AT = PUNCH_START + PUNCH_INTERVAL * (PUNCHES - 1) + 14; // 96
        private static final int RELEASE_AT = RETURN_AT + 10; // 106

        private final List<Held> held = new ArrayList<>();
        private ServerWorld world;
        private int punches;

        Punishment(UUID id, List<LivingEntity> targets) {
            super(id);
            for (LivingEntity e : targets) held.add(new Held(e));
        }

        private double anchorY(Held h, int t) {
            if (t < LIFT_TICKS) return h.origin.y + 4.0 * (t + 1) / LIFT_TICKS;
            if (t >= RETURN_AT) return h.origin.y + 5.0; // ~5 blocks above where they stood
            return h.origin.y + 4.0;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            world = Compat.world(p);
            if (t == 0) {
                int bolts = 0;
                for (Held h : held) {
                    Entity e = world.getEntity(h.id);
                    if (e == null) continue;
                    e.setNoGravity(true);
                    if (bolts++ < 2) Compat.lightning(world, e.getEntityPos()); // judgement from above
                    Wave.spawn(world, e.getEntityPos().add(0, 0.2, 0), ParticleTypes.END_ROD, 4, 6, 0);
                }
                Compat.sound(world, p.getEntityPos(), SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 1.3f);
                Compat.sound(world, p.getEntityPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1.5f, 1.4f);
            }
            held.removeIf(h -> !(world.getEntity(h.id) instanceof LivingEntity le) || !le.isAlive());
            if (held.isEmpty()) return true;

            // hold targets at their (original XZ, lifted Y) anchor so they cannot walk away
            for (Held h : held) {
                LivingEntity e = (LivingEntity) world.getEntity(h.id);
                if (t < h.freeUntil) continue;
                Vec3d to = new Vec3d(h.origin.x, anchorY(h, t), h.origin.z);
                Vec3d cur = e.getEntityPos();
                Vec3d next = cur.squaredDistanceTo(to) < 0.06 ? to : cur.lerp(to, 0.5);
                Compat.teleport(e, next.x, next.y, next.z);
                e.setVelocity(Vec3d.ZERO);
                Compat.resetFall(e);
                if (t % 3 == 0) { // golden light shaft from the sky through each captive
                    Fx.pillar(world, ParticleTypes.END_ROD, new Vec3d(h.origin.x, h.origin.y, h.origin.z), 9, 1.2);
                }
            }

            if (t >= PUNCH_START && (t - PUNCH_START) % PUNCH_INTERVAL == 0 && punches < PUNCHES) {
                punches++;
                p.swingHand(Hand.MAIN_HAND, true);
                for (Held h : held) {
                    LivingEntity e = (LivingEntity) world.getEntity(h.id);
                    Combat.hit(p, e, PUNCH_DAMAGE); // each strike: 15 damage
                    if (!e.isAlive()) continue;
                    Combat.knock(e, p.getEntityPos(), 1.1 + 0.05 * punches, 0.25, p.getRotationVector());
                    h.freeUntil = t + 5;
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 6, false, false, false));
                    Vec3d mid = e.getEntityPos().add(0, e.getHeight() * 0.5, 0);
                    Fx.burst(world, ParticleTypes.CRIT, mid, 25, 0.5, 0.35);
                    Fx.burst(world, ParticleTypes.SWEEP_ATTACK, mid, 3, 0.3, 0);
                    Fx.burst(world, ParticleTypes.SONIC_BOOM, mid, 1, 0, 0);
                    Fx.burst(world, ParticleTypes.EXPLOSION, mid, 1, 0, 0);
                    Wave.spawn(world, mid, ParticleTypes.END_ROD, 3, 3, 0);
                    Compat.sound(world, e.getEntityPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.6f, 0.7f + 0.1f * punches);
                    Compat.sound(world, e.getEntityPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7f, 1.4f);
                }
                CameraFx.shake(world, p.getEntityPos(), 28, 0.55f, 6, 0f);
            }

            if (t >= RELEASE_AT) {
                CameraFx.shake(world, p.getEntityPos(), 36, 1.2f, 12, -0.04f);
                for (Held h : held) {
                    LivingEntity e = (LivingEntity) world.getEntity(h.id);
                    e.setNoGravity(h.hadNoGravity);
                    Combat.hit(p, e, FINAL_SLAM_DAMAGE);
                    if (e.isAlive()) {
                        Compat.launch(e, new Vec3d(0, -2.6, 0)); // final drop
                        Fx.burst(world, ParticleTypes.EXPLOSION_EMITTER, e.getEntityPos(), 1, 0, 0);
                    }
                    // landing shockwave where they originally stood
                    Wave.spawn(world, h.origin.add(0, 0.3, 0), ParticleTypes.END_ROD, 7, 6, 3);
                    Wave.spawn(world, h.origin.add(0, 0.3, 0), ParticleTypes.FLAME, 5, 5, 4);
                    Fx.debris(world, world.getBlockState(net.minecraft.util.math.BlockPos.ofFloored(h.origin.x, h.origin.y - 0.5, h.origin.z)),
                            h.origin.add(0, 0.5, 0), 30, 1.2);
                }
                Compat.sound(world, p.getEntityPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, 1.4f, 0.6f);
                Compat.sound(world, p.getEntityPos(), SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1.6f, 0.8f);
                held.clear();
                return true;
            }
            return false;
        }

        @Override
        protected void cleanup(ServerPlayerEntity p) {
            if (world == null) return;
            for (Held h : held) { // aborted early: give gravity back so nobody stays frozen
                Entity e = world.getEntity(h.id);
                if (e != null) e.setNoGravity(h.hadNoGravity);
            }
            held.clear();
        }
    }
}
