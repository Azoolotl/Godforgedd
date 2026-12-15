package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.GlideFx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** CRIMSON gem: Crimson Pursuit (G) and Crimson Cataclysm (H). */
public final class CrimsonAbilities {
    /** Damage of successful hit #1, #2, #3 and every hit after that (stays at 30 until the ability ends). */
    private static final float[] DAMAGE_RAMP = {20f, 25f, 30f};

    private CrimsonAbilities() {}

    // ===================================================================== CRIMSON PURSUIT

    public static boolean pursuit(ServerPlayerEntity p) {
        LivingEntity target = Targeting.aimed(p, 24);
        if (target == null) {
            Msg.bar(p, "No valid target in range.");
            return false;
        }
        Scheduler.add(p.getUuid(), new Pursuit(p.getUuid(), target.getUuid()), true);
        return true;
    }

    /**
     * rise -> wind-up (lock on, pull back) -> rush down with a firework whoosh -> strike + launch -> rise again,
     * until the ability's time is up. Every dive after the first has a chance to be dodged. All movement goes
     * through one smoothed velocity (ease-out on the climb, ease-in on the dive), so there are no abrupt stops.
     */
    private static final class Pursuit extends PlayerTask {
        private static final int DURATION = 140;          // 7 seconds
        private static final double RISE_HEIGHT = 8.5;
        private static final double DIVE_MAX_SPEED = 2.8;
        private static final double MISS_CHANCE = 0.30;

        private enum Phase { RISE, WINDUP, DIVE }

        private Phase phase = Phase.RISE;
        private int phaseTick;
        private int strikes;
        private int hits;
        private UUID targetId;
        private boolean started;
        private boolean missing;
        private Vec3d aimPoint = Vec3d.ZERO; // where a dodged dive lands
        private Vec3d diveStart = Vec3d.ZERO;
        private Vec3d vel = Vec3d.ZERO;      // the smoothed velocity actually sent to the client

        Pursuit(UUID id, UUID targetId) {
            super(id);
            this.targetId = targetId;
        }

        private void drive(ServerPlayerEntity p, Vec3d desired, double blend) {
            vel = vel.lerp(desired, blend);
            Compat.launch(p, vel);
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (!started) {
                started = true;
                p.setNoGravity(true);
                Flags.F f = Flags.of(p);
                GlideFx.set(p, true);        // elytra flight pose, shown client-side only (never the real gliding flag)
                f.untouchableUntil = Flags.tick + DURATION + 20;
                f.noFallUntil = Flags.tick + DURATION + 100;
                Compat.lightning(w, p.getPos());
                Wave.spawn(w, p.getPos().add(0, 0.2, 0), ParticleTypes.CRIMSON_SPORE, 6, 6, 0);
                Wave.spawn(w, p.getPos().add(0, 0.2, 0), ParticleTypes.FLAME, 4, 5, 1);
                Compat.sound(w, p.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.6f, 0.7f);
                CameraFx.owner(p, 0.2f, 8, 0.05f);
            }
            if (t >= DURATION) return true; // ability over

            LivingEntity target = resolveTarget(p, w);
            if (target == null) return true;
            phaseTick++;
            switch (phase) {
                case RISE -> rise(p, w, target);
                case WINDUP -> windup(p, w, target);
                case DIVE -> dive(p, w, target);
            }
            // demonic flame wings trailing behind the elytra-style flight
            if (t % 2 == 0) Fx.wings(w, ParticleTypes.FLAME, p.getPos().add(0, p.getHeight() * 0.5, 0), p.getRotationVector(), 1.15);
            if (t % 20 == 10) GlideFx.set(p, true); // refresh for players who started tracking mid-flight
            return false;
        }

        private LivingEntity resolveTarget(ServerPlayerEntity p, ServerWorld w) {
            if (w.getEntity(targetId) instanceof LivingEntity le && Targeting.valid(p, le)) return le;
            LivingEntity next = Targeting.nearest(p, p.getPos(), 24); // auto-track the next nearby entity
            if (next != null) {
                targetId = next.getUuid();
                phase = Phase.RISE;
                phaseTick = 0;
            }
            return next;
        }

        private void rise(ServerPlayerEntity p, ServerWorld w, LivingEntity target) {
            double remaining = target.getY() + RISE_HEIGHT - p.getY();
            double vy = remaining > 0 ? Math.min(1.3, 0.22 + remaining * 0.25) : 0.0; // ease out toward the apex
            Vec3d flat = new Vec3d(target.getX() - p.getX(), 0, target.getZ() - p.getZ());
            double fl = flat.length();
            Vec3d hv = fl > 0.6 ? flat.multiply(Math.min(0.55, fl * 0.12) / fl) : Vec3d.ZERO; // drift over the target
            drive(p, new Vec3d(hv.x, vy, hv.z), 0.55);
            Vec3d pos = p.getPos();
            Compat.particles(w, ParticleTypes.FIREWORK, pos, 6, 0.2, 0.2, 0.2, 0.05);
            Compat.particles(w, ParticleTypes.FLAME, pos, 5, 0.25, 0.1, 0.25, 0.02);
            Compat.particles(w, ParticleTypes.CRIMSON_SPORE, pos.add(0, -0.4, 0), 5, 0.3, 0.2, 0.3, 0.0);
            if (remaining <= 0.6 || phaseTick > 16) {
                phase = Phase.WINDUP;
                phaseTick = 0;
            }
        }

        /** Two or three ticks of anticipation: lock on, draw back slightly, then lunge. */
        private void windup(ServerPlayerEntity p, ServerWorld w, LivingEntity target) {
            if (phaseTick == 1) {
                ThreadLocalRandom r = ThreadLocalRandom.current();
                missing = strikes > 0 && r.nextDouble() < MISS_CHANCE; // first strike always lands
                if (missing) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double d = 3.2 + r.nextDouble() * 0.8;
                    aimPoint = target.getPos().add(Math.cos(a) * d, 0, Math.sin(a) * d);
                }
                diveStart = p.getPos();
            }
            Vec3d lock = (missing ? aimPoint : target.getPos());
            Vec3d toward = lock.add(0, 0.6, 0).subtract(p.getPos());
            Vec3d back = toward.lengthSquared() < 1e-4 ? Vec3d.ZERO : toward.normalize().multiply(-0.28);
            drive(p, back.add(0, 0.06, 0), 0.5);
            Fx.ring(w, ParticleTypes.FLAME, lock.add(0, 0.15, 0), 2.2 - 0.5 * phaseTick, 14); // shrinking lock-on ring
            Fx.implosion(w, ParticleTypes.FIREWORK, p.getPos().add(0, 1, 0), 1.8, 10, 3);
            if (phaseTick == 1) Fx.line(w, ParticleTypes.CRIMSON_SPORE, p.getPos().add(0, 1, 0), lock.add(0, 0.5, 0), 0.8); // the line of attack
            if (phaseTick >= 3) {
                phase = Phase.DIVE;
                phaseTick = 0;
                Vec3d dir = lock.add(0, 0.5, 0).subtract(p.getPos());
                if (dir.lengthSquared() > 1e-4) {
                    Fx.slash(w, ParticleTypes.FLAME, p.getPos().add(0, 1, 0).add(dir.normalize().multiply(2)), dir, 3.0, 16); // sword-draw crescent
                    Fx.slash(w, ParticleTypes.CRIMSON_SPORE, p.getPos().add(0, 1, 0).add(dir.normalize().multiply(2.2)), dir, 3.4, 12);
                }
                Compat.sound(w, p.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 2.0f, 0.8f);  // rush-down whoosh
                Compat.sound(w, p.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_SHOOT, 1.4f, 1.2f);
                CameraFx.owner(p, 0.0f, 10, 0.08f);
            }
        }

        private void dive(ServerPlayerEntity p, ServerWorld w, LivingEntity target) {
            Vec3d aim = missing ? aimPoint.add(0, 0.2, 0) : target.getPos().add(0, target.getHeight() * 0.4, 0);
            Vec3d pos = p.getPos();
            Vec3d to = aim.subtract(pos);
            double dist = to.length();
            boolean arrived = dist < 2.6 || (phaseTick > 2 && p.isOnGround()) || phaseTick > 24;
            if (arrived) {
                land(p, w, target, missing ? aim : target.getPos());
                phase = Phase.RISE;
                phaseTick = 0;
                vel = vel.multiply(0.2); // carry a little momentum into the next climb instead of stopping dead
                return;
            }
            Vec3d dir = to.multiply(1.0 / dist);
            double speed = Math.min(DIVE_MAX_SPEED, 0.9 + 0.6 * phaseTick); // ease in: accelerates through the dive
            drive(p, dir.multiply(Math.min(speed, dist)), 0.75);
            Fx.line(w, ParticleTypes.FLAME, pos, pos.subtract(dir.multiply(4.5)), 0.7);
            Fx.helix(w, ParticleTypes.FIREWORK, pos.subtract(dir.multiply(1.2)), dir, 0.6, phaseTick, 3);
            Fx.helix(w, ParticleTypes.CRIMSON_SPORE, pos.subtract(dir.multiply(2.0)), dir, 0.9, phaseTick + 2, 3);
        }

        private void land(ServerPlayerEntity p, ServerWorld w, LivingEntity target, Vec3d at) {
            strikes++;
            Vec3d flatDir = new Vec3d(at.x - diveStart.x, 0, at.z - diveStart.z);
            if (flatDir.lengthSquared() < 1e-4) flatDir = new Vec3d(p.getRotationVector().x, 0, p.getRotationVector().z);
            BlockState below = w.getBlockState(BlockPos.ofFloored(at.x, at.y - 0.5, at.z));

            if (missing) { // the target dodged: the strike craters the ground beside it
                Msg.bar(p, "Dodged!");
                Fx.debris(w, below, at.add(0, 0.3, 0), 30, 0.9);
                Fx.burst(w, ParticleTypes.LARGE_SMOKE, at, 14, 0.6, 0.05);
                Wave.spawn(w, at.add(0, 0.2, 0), ParticleTypes.SMOKE, 3.5, 4, 0);
                Compat.sound(w, at, SoundEvents.ITEM_MACE_SMASH_GROUND, 1.4f, 0.8f);
                Compat.sound(w, at, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 0.7f);
                CameraFx.shake(w, at, 18, 0.3f, 5, 0f);
                return;
            }

            float dmg = DAMAGE_RAMP[Math.min(hits, DAMAGE_RAMP.length - 1)];
            hits++;
            Combat.hit(p, target, dmg);
            Vec3d mid = target.getPos().add(0, target.getHeight() * 0.4, 0);
            if (target.isAlive()) {
                // horizontal direction comes from the dash direction, never from a 3D vector
                Combat.knock(target, new Vec3d(p.getX(), target.getY(), p.getZ()), 1.3, 1.5, flatDir);
                Compat.ignite(target, 3);
            }
            Fx.slash(w, ParticleTypes.FLAME, mid, flatDir.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : flatDir, 2.4, 18);
            Fx.slash(w, ParticleTypes.CRIT, mid.add(0, 0.2, 0), flatDir.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : flatDir.multiply(-1), 2.0, 14);
            Fx.burst(w, ParticleTypes.EXPLOSION, mid, 1, 0, 0);
            Fx.burst(w, ParticleTypes.FIREWORK, mid, 40, 0.6, 0.25);
            Fx.burst(w, ParticleTypes.CRIMSON_SPORE, mid, 30, 0.7, 0.15);
            Fx.sphere(w, ParticleTypes.FLAME, mid, 1.0, 36);
            Fx.debris(w, below, target.getPos().add(0, 0.3, 0), 25, 0.8);
            Wave.spawn(w, target.getPos().add(0, 0.2, 0), ParticleTypes.FLAME, 4.5, 5, 0);
            Wave.spawn(w, target.getPos().add(0, 0.2, 0), ParticleTypes.CRIMSON_SPORE, 3.0, 4, 1);
            Compat.sound(w, mid, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1.6f, 0.9f);
            Compat.sound(w, mid, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.6f, 0.8f);
            Compat.sound(w, mid, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7f, 1.3f);
            CameraFx.shake(w, mid, 24, 0.55f + 0.1f * Math.min(hits, 3), 6, -0.03f);
        }

        @Override
        protected void cleanup(ServerPlayerEntity p) {
            if (p == null) return;
            p.setNoGravity(false);
            GlideFx.set(p, false);
            Compat.resetFall(p);
            Flags.F f = Flags.of(p);
            f.untouchableUntil = Math.min(f.untouchableUntil, Flags.tick + 10);
        }
    }

    // ===================================================================== CRIMSON CATACLYSM

    public static boolean cataclysm(ServerPlayerEntity p) {
        LivingEntity target = Targeting.aimed(p, 30);
        Vec3d impact;
        if (target != null) {
            impact = target.getPos();
        } else {
            Vec3d look = p.getRotationVector();
            Vec3d flat = new Vec3d(look.x, 0, look.z);
            flat = flat.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 1) : flat.normalize();
            double x = p.getX() + flat.x * 14, z = p.getZ() + flat.z * 14;
            ServerWorld w = Compat.world(p);
            impact = new Vec3d(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)), z);
        }
        Scheduler.add(p.getUuid(), new Cataclysm(p.getUuid(), target == null ? null : target.getUuid(), impact), true);
        return true;
    }

    private static final class Cataclysm extends PlayerTask {
        private static final int CHARGE_TICKS = 20;
        private static final double RADIUS = 9.0;
        private final UUID targetId;
        private Vec3d impact;
        private boolean started;

        Cataclysm(UUID id, UUID targetId, Vec3d impact) {
            super(id);
            this.targetId = targetId;
            this.impact = impact;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (!started) {
                started = true;
                p.setNoGravity(true);
                Flags.F f = Flags.of(p);
                f.untouchableUntil = Flags.tick + 120;
                f.noFallUntil = Flags.tick + 200;
                Compat.sound(w, p.getPos(), SoundEvents.ENTITY_WITHER_SPAWN, 0.9f, 1.5f);
                Compat.sound(w, p.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.2f, 0.6f);
            }
            if (targetId != null && w.getEntity(targetId) instanceof LivingEntity te && te.isAlive()) {
                impact = te.getPos();
            }
            Vec3d pos = p.getPos();

            if (t < CHARGE_TICKS) { // charging: rise, hover, gather crimson energy
                Compat.launch(p, new Vec3d(0, t < 8 ? 0.75 : 0.0, 0));
                double r = 1.0 + (t / (double) CHARGE_TICKS) * 3.0;
                Fx.ring(w, ParticleTypes.CRIMSON_SPORE, pos.add(0, 0.2, 0), r, 14);
                Fx.ring(w, ParticleTypes.FLAME, pos.add(0, 1.0, 0), r * 0.7, 8);
                if (t % 4 == 0) Fx.implosion(w, ParticleTypes.FLAME, pos.add(0, 1, 0), 3.5, 16, 6);
                if (t % 5 == 0) CameraFx.owner(p, 0.12f + 0.01f * t, 6, -0.01f * t);
                Fx.line(w, ParticleTypes.LAVA, impact.add(0, 0.2, 0), impact.add(0, 12, 0), 1.2); // warning column over the impact point
                return false;
            }

            // dive toward the impact point
            Vec3d to = impact.add(0, 0.5, 0).subtract(pos);
            double dist = to.length();
            boolean landed = dist < 2.6 || (t > CHARGE_TICKS + 4 && p.isOnGround()) || t > CHARGE_TICKS + 60;
            if (landed) {
                slam(p, w, p.isOnGround() ? pos : impact);
                return true;
            }
            Vec3d dir = to.multiply(1.0 / dist);
            Compat.launch(p, dir.multiply(2.1));
            Fx.line(w, ParticleTypes.FLAME, pos.add(0, 1, 0), pos.subtract(dir.multiply(4)).add(0, 1, 0), 0.7);
            Fx.helix(w, ParticleTypes.CRIMSON_SPORE, pos.add(0, 1, 0), dir, 0.9, t, 3);
            if (t == CHARGE_TICKS) Compat.sound(w, pos, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 2.0f, 0.6f);
            return false;
        }

        private void slam(ServerPlayerEntity p, ServerWorld w, Vec3d at) {
            List<LivingEntity> hit = Targeting.nearby(p, at, RADIUS);
            for (LivingEntity e : hit) {
                double d = e.getPos().distanceTo(at);
                float dmg = (float) (20.0 + 14.0 * (1.0 - Math.min(1.0, d / RADIUS)));
                Combat.hit(p, e, dmg);
                if (e.isAlive()) {
                    // horizontal direction from the XZ offset only; the dive direction is irrelevant
                    Combat.knock(e, at, 2.0 - 0.8 * (d / RADIUS), 1.1, p.getRotationVector());
                    Compat.ignite(e, 5);
                }
            }
            Vec3d c = at.add(0, 0.3, 0);
            Compat.lightning(w, at);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
            Fx.burst(w, ParticleTypes.SONIC_BOOM, at.add(0, 1, 0), 1, 0, 0);
            Wave.spawn(w, c, ParticleTypes.CRIMSON_SPORE, RADIUS, 8, 0);
            Wave.spawn(w, c, ParticleTypes.FLAME, RADIUS * 0.8, 7, 1);
            Wave.spawn(w, c, ParticleTypes.LAVA, RADIUS * 0.5, 6, 2);
            Fx.sphere(w, ParticleTypes.FLAME, at.add(0, 1, 0), 2.5, 60);
            Fx.pillar(w, ParticleTypes.FLAME, at, 8, 0.7);
            Fx.debris(w, w.getBlockState(BlockPos.ofFloored(at.x, at.y - 0.5, at.z)), at.add(0, 0.4, 0), 60, 2.2);
            Compat.sound(w, at, SoundEvents.ENTITY_GENERIC_EXPLODE, 2.0f, 0.6f);
            Compat.sound(w, at, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 2.0f, 0.7f);
            CameraFx.shake(w, at, 48, 1.5f, 14, -0.05f);
        }

        @Override
        protected void cleanup(ServerPlayerEntity p) {
            if (p == null) return;
            p.setNoGravity(false);
            Compat.resetFall(p);
            Flags.F f = Flags.of(p);
            f.untouchableUntil = Math.min(f.untouchableUntil, Flags.tick + 10);
        }
    }
}
