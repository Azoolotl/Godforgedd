package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/** AZURE VOID gem: Event Horizon (G) and Celestial Annihilation (H). */
public final class AzureVoidAbilities {
    private AzureVoidAbilities() {}

    // ===================================================================== EVENT HORIZON

    public static boolean horizon(ServerPlayerEntity p) {
        Vec3d c = Targeting.focus(p, 10).add(0, 0.6, 0);
        Scheduler.add(p.getUuid(), new Horizon(p.getUuid(), c), true);
        return true;
    }

    private static final class Horizon extends PlayerTask {
        private static final int DURATION = 80;
        private static final double RADIUS = 12.0;
        private final Vec3d c;
        private final Set<UUID> caught = new HashSet<>();

        Horizon(UUID id, Vec3d c) {
            super(id);
            this.c = c;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Compat.sound(w, c, SoundEvents.BLOCK_END_PORTAL_SPAWN, 1.5f, 0.6f);
                Compat.sound(w, c, SoundEvents.ENTITY_ENDERMAN_STARE, 1.0f, 0.5f);
                Wave.spawn(w, c, ParticleTypes.REVERSE_PORTAL, RADIUS, 10, 0);
                CameraFx.shake(w, c, 30, 0.4f, 8, 0f);
            }

            for (LivingEntity e : Targeting.nearby(p, c, RADIUS)) {
                if (caught.add(e.getUuid())) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 100, 0, false, true, true));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 4, false, false, true)); // brief stun
                }
                Vec3d mid = e.getEntityPos().add(0, e.getHeight() * 0.5, 0);
                Vec3d to = c.subtract(mid);
                double d = to.length();
                // strong inward pull every tick: ordinary movement cannot beat it
                Vec3d v = d < 1.0 ? Vec3d.ZERO : to.multiply(1.0 / d).multiply(Math.min(0.9, 0.2 + d * 0.06));
                Compat.launch(e, v);
            }

            // dark core, rotating accretion disc, and matter spiralling inward (the last part is client animated)
            double frac = t / (double) DURATION;
            Fx.burst(w, ParticleTypes.PORTAL, c, 14, 0.9, 0.6);
            Fx.burst(w, ParticleTypes.SQUID_INK, c, 2, 0.35, 0.0);
            Fx.helix(w, ParticleTypes.SOUL_FIRE_FLAME, c, new Vec3d(0, 1, 0), 2.6 - 1.2 * frac, t, 6);
            Fx.helix(w, ParticleTypes.REVERSE_PORTAL, c, new Vec3d(0.4, 1, 0.2), 4.0 - 2.0 * frac, t * 2, 4);
            if (t % 4 == 0) Fx.implosion(w, ParticleTypes.PORTAL, c, RADIUS * 0.7, 28, 10);
            if (t % 8 == 0) CameraFx.shake(w, c, 28, 0.10f + 0.25f * (float) frac, 10, 0f); // rumble builds
            if (t % 20 == 0) Compat.sound(w, c, SoundEvents.BLOCK_PORTAL_AMBIENT, 1.0f, 0.5f);

            if (t >= DURATION) {
                collapse(p, w);
                return true;
            }
            return false;
        }

        private void collapse(ServerPlayerEntity p, ServerWorld w) {
            for (LivingEntity e : Targeting.nearby(p, c, RADIUS + 2)) {
                if (!caught.contains(e.getUuid())) continue;
                Combat.magic(p, e, 22f); // ~22 damage during the collapse
                if (e.isAlive()) Combat.knock(e, c, 2.2, 1.1, null); // launched outward
            }
            Compat.lightning(w, c);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, c, 1, 0, 0);
            Fx.burst(w, ParticleTypes.SONIC_BOOM, c, 1, 0, 0);
            Fx.sphere(w, ParticleTypes.REVERSE_PORTAL, c, 1.5, 80);
            Wave.spawn(w, c, ParticleTypes.SOUL_FIRE_FLAME, RADIUS, 8, 0);
            Wave.spawn(w, c, ParticleTypes.END_ROD, RADIUS * 0.7, 7, 2);
            Compat.sound(w, c, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.6f, 0.5f);
            Compat.sound(w, c, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.6f, 0.4f);
            CameraFx.shake(w, c, 40, 1.2f, 12, 0.04f);
        }
    }

    // ===================================================================== CELESTIAL ANNIHILATION

    public static boolean annihilation(ServerPlayerEntity p) {
        List<UUID> targets = Targeting.nearby(p, p.getEntityPos(), 40).stream()
                .limit(8).map(Entity::getUuid).collect(Collectors.toList());
        if (targets.isEmpty()) {
            Msg.bar(p, "No valid targets within 40 blocks.");
            return false;
        }
        Scheduler.add(p.getUuid(), new MeteorSpawner(p.getUuid(), targets), true);
        return true;
    }

    /** Spawns up to 8 meteors (max 3 per target), one every 4 ticks, each with a visible lock-on mark. */
    private static final class MeteorSpawner extends PlayerTask {
        private final List<UUID> targets;
        private final int total;

        MeteorSpawner(UUID id, List<UUID> targets) {
            super(id);
            this.targets = targets;
            this.total = Math.min(8, targets.size() * 3);
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Compat.sound(w, p.getEntityPos(), SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.5f, 0.8f);
                Fx.pillar(w, ParticleTypes.SOUL_FIRE_FLAME, p.getEntityPos(), 14, 1.0); // beacon to the sky
                Wave.spawn(w, p.getEntityPos().add(0, 0.2, 0), ParticleTypes.SOUL_FIRE_FLAME, 6, 8, 0);
            }
            if (t % 4 != 0) return false;
            int index = t / 4;
            if (index >= total) return true;
            UUID targetId = targets.get(index % targets.size());
            Entity te = w.getEntity(targetId);
            Vec3d base = te != null ? te.getEntityPos() : p.getEntityPos();
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            double top = w.getBottomY() + w.getHeight() - 3;
            double y = Math.min(Math.max(base.y, p.getY()) + 34 + rnd.nextDouble(4), top);
            Vec3d start = new Vec3d(base.x + rnd.nextDouble(-7, 7), y, base.z + rnd.nextDouble(-7, 7));
            Scheduler.add(id, new Meteor(id, targetId, start, index), false);
            Compat.sound(w, start, SoundEvents.ENTITY_BLAZE_SHOOT, 2.0f, 0.5f);
            Wave.spawn(w, base.add(0, 0.2, 0), ParticleTypes.SOUL_FIRE_FLAME, 3.5, 6, 0); // lock-on mark on the victim
            return false;
        }
    }

    private static final class Meteor extends PlayerTask {
        private final int index;
        private UUID target;
        private Vec3d pos;
        private Vec3d vel = new Vec3d(0, -0.6, 0);

        Meteor(UUID id, UUID target, Vec3d start, int index) {
            super(id);
            this.target = target;
            this.pos = start;
            this.index = index;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            LivingEntity tgt = (w.getEntity(target) instanceof LivingEntity le && Targeting.valid(p, le)) ? le : null;
            if (tgt == null) { // target died / became protected: retarget, never lock on the owner or allies
                tgt = Targeting.nearest(p, pos, 40);
                if (tgt != null) target = tgt.getUuid();
            }
            Vec3d aim = tgt != null ? tgt.getEntityPos().add(0, tgt.getHeight() * 0.5, 0) : pos.add(0, -8, 0);
            Vec3d want = aim.subtract(pos).normalize().multiply(1.15); // homing
            vel = vel.multiply(0.55).add(want.multiply(0.45));
            Vec3d next = pos.add(vel);

            HitResult hit = w.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, p));
            boolean blocked = hit.getType() != HitResult.Type.MISS;

            // glowing azure comet: bright head, streaming tail, smoke
            Fx.line(w, ParticleTypes.SOUL_FIRE_FLAME, pos, next, 0.5);
            Fx.burst(w, ParticleTypes.SOUL_FIRE_FLAME, next, 6, 0.35, 0.02);
            Fx.burst(w, ParticleTypes.END_ROD, next, 3, 0.25, 0.02);
            Fx.burst(w, ParticleTypes.GLOW, next, 2, 0.3, 0.02);
            Fx.burst(w, ParticleTypes.LARGE_SMOKE, pos.subtract(vel.multiply(1.5)), 2, 0.2, 0.0);
            if (t % 3 == 0 && tgt != null) Fx.ring(w, ParticleTypes.SOUL_FIRE_FLAME, tgt.getEntityPos().add(0, 0.1, 0), 1.6, 10);

            if (blocked || (tgt != null && next.distanceTo(aim) < 1.8) || t > 260) {
                impact(p, w, blocked ? hit.getEntityPos() : next);
                return true;
            }
            pos = next;
            return false;
        }

        private void impact(ServerPlayerEntity p, ServerWorld w, Vec3d at) {
            for (LivingEntity e : Targeting.nearby(p, at, 6.0)) { // ~6 block blast radius
                Combat.hit(p, e, 34f);
                if (e.isAlive()) Combat.knock(e, at, 1.9, 1.1, null);
            }
            if (Config.cratersBreakBlocks) Terrain.carveSphere(w, at, 4.5, Config.blockBreakCapPerTick * 3); // ~4.5 block crater
            if (index % 4 == 0) Compat.lightning(w, at);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
            Fx.sphere(w, ParticleTypes.SOUL_FIRE_FLAME, at, 1.2, 50);
            Fx.burst(w, ParticleTypes.END_ROD, at, 30, 1.2, 0.2);
            Wave.spawn(w, at.add(0, 0.2, 0), ParticleTypes.SOUL_FIRE_FLAME, 7, 6, 0);
            Fx.debris(w, w.getBlockState(BlockPos.ofFloored(at.x, at.y - 0.5, at.z)), at.add(0, 0.4, 0), 40, 1.8);
            Compat.sound(w, at, SoundEvents.ENTITY_GENERIC_EXPLODE, 2.0f, 0.7f);
            CameraFx.shake(w, at, 32, 0.7f, 8, 0f);
        }
    }
}
