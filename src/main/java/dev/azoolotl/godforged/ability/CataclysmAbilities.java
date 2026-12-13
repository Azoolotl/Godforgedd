package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import dev.azoolotl.godforged.util.Terrain;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** CATACLYSM gem: Orbital Strike Cannon (G) and Stab Shot (H). */
public final class CataclysmAbilities {
    private CataclysmAbilities() {}

    // ===================================================================== ORBITAL STRIKE CANNON

    public static boolean orbital(ServerPlayerEntity p) {
        LivingEntity target = Targeting.nearest(p, p.getEntityPos(), 40);
        if (target == null) {
            Msg.bar(p, "No valid target within 40 blocks.");
            return false;
        }
        ServerWorld w = Compat.world(p);
        double top = w.getBottomY() + w.getHeight() - 3;
        Vec3d c = new Vec3d(target.getX(), Math.min(target.getY() + 14, top), target.getZ());
        Scheduler.add(p.getUuid(), new Orbital(p.getUuid(), c, target.getY() + 0.5), false);
        return true;
    }

    /**
     * Four rings of TNT (20 @ r17, 16 @ r13, 12 @ r9, 8 @ r5) plus one in the centre hover on one
     * horizontal plane. At the release tick ALL of them start falling together at the same speed, so
     * they reach the target plane on the same tick and ALL explode on that tick. Each bomb is a real TNT
     * entity for the visuals; the blast itself is the controlled, friendly-fire-safe kind.
     */
    private static final class Orbital extends PlayerTask {
        private static final int[] COUNTS = {20, 16, 12, 8, 1};
        private static final double[] RADII = {17.0, 13.0, 9.0, 5.0, 0.0};
        private static final int RELEASE_AT = 32;          // short wind-up
        private static final float TNT_DAMAGE = 35f;        // vanilla TNT is ~29 at point blank (Normal); this is ~20 % stronger
        private static final double TNT_RADIUS = 8.0;

        private final Vec3d c;
        private final double impactY;
        private final List<TntEntity> bombs = new ArrayList<>();
        private double fallen;
        private boolean detonated;

        Orbital(UUID id, Vec3d c, double impactY) {
            super(id);
            this.c = c;
            this.impactY = impactY;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                for (int g = 0; g < COUNTS.length; g++) {
                    for (int i = 0; i < COUNTS[g]; i++) {
                        double angle = 2 * Math.PI * i / COUNTS[g]; // even angular spacing = clean circles
                        TntEntity tnt = new TntEntity(EntityType.TNT, w);
                        tnt.setPosition(c.x + Math.cos(angle) * RADII[g], c.y, c.z + Math.sin(angle) * RADII[g]);
                        tnt.setFuse(1000);        // never goes off by itself; we detonate it
                        tnt.setNoGravity(true);   // we drive the fall so every bomb moves identically
                        tnt.setVelocity(Vec3d.ZERO);
                        w.spawnEntity(tnt);
                        bombs.add(tnt);
                    }
                }
                Compat.sound(w, c, SoundEvents.ENTITY_WITHER_SPAWN, 2.0f, 0.7f);
                Compat.sound(w, c, SoundEvents.BLOCK_BEACON_ACTIVATE, 2.0f, 0.5f);
                CameraFx.shake(w, new Vec3d(c.x, impactY, c.z), 40, 0.35f, 10, 0f);
            }

            if (t < RELEASE_AT) { // lock-on phase: glowing circles + rising warning pings
                if (t % 3 == 0) {
                    for (int g = 0; g < 4; g++) Fx.ring(w, ParticleTypes.END_ROD, c, RADII[g], COUNTS[g] * 3);
                    Fx.ring(w, ParticleTypes.FLAME, new Vec3d(c.x, impactY, c.z), 17.0 * (0.4 + 0.6 * t / RELEASE_AT), 36); // ground marker
                }
                if (t % 8 == 0) {
                    Compat.sound(w, c, SoundEvents.BLOCK_NOTE_BLOCK_PLING, 1.6f, 0.8f + 0.12f * (t / 8));
                    CameraFx.shake(w, new Vec3d(c.x, impactY, c.z), 40, 0.15f + 0.04f * t, 6, 0f);
                }
                return false;
            }

            // synchronized fall: identical acceleration for every bomb, one shared progress value
            int k = t - RELEASE_AT;
            double speed = 0.5 + 0.09 * k;
            fallen += speed;
            double planeY = c.y - fallen;
            for (TntEntity tnt : bombs) {
                if (!tnt.isRemoved()) Compat.launch(tnt, new Vec3d(0, -speed, 0));
            }
            for (int g = 0; g < 4; g++) Fx.ring(w, ParticleTypes.FLAME, new Vec3d(c.x, planeY, c.z), RADII[g], COUNTS[g] * 2);
            if (k % 3 == 0) Compat.sound(w, new Vec3d(c.x, planeY, c.z), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.4f, 0.5f);

            if (fallen >= c.y - impactY || k > 50) { // everything arrives together...
                detonateAll(p, w);                   // ...and explodes on the very same tick
                return true;
            }
            return false;
        }

        private void detonateAll(ServerPlayerEntity p, ServerWorld w) {
            detonated = true;
            int blocksLeft = Config.orbitalBlockCap;
            for (TntEntity tnt : bombs) {
                Vec3d at = tnt.getEntityPos();
                if (!tnt.isRemoved()) tnt.discard();
                Combat.damageArea(p, at, TNT_RADIUS, TNT_DAMAGE, 0.15, 1.7, 1.0);
                if (Config.cratersBreakBlocks && blocksLeft > 0) {
                    blocksLeft -= Terrain.carveSphereQuiet(w, at.add(0, 0.5, 0), 3.2, blocksLeft);
                }
                Fx.burst(w, ParticleTypes.EXPLOSION, at, 1, 0.3, 0);
            }
            Vec3d ground = new Vec3d(c.x, impactY, c.z);
            Compat.lightning(w, ground);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, ground, 1, 0, 0);
            Fx.burst(w, ParticleTypes.SONIC_BOOM, ground.add(0, 1, 0), 1, 0, 0);
            Fx.sphere(w, ParticleTypes.FLAME, ground.add(0, 1, 0), 3.0, 120);
            Wave.spawn(w, ground.add(0, 0.3, 0), ParticleTypes.FLAME, 20, 9, 0);
            Wave.spawn(w, ground.add(0, 0.3, 0), ParticleTypes.LAVA, 14, 8, 1);
            Wave.spawn(w, ground.add(0, 0.3, 0), ParticleTypes.LARGE_SMOKE, 10, 7, 2);
            Fx.pillar(w, ParticleTypes.FLAME, ground, 14, 0.9);
            Fx.debris(w, w.getBlockState(BlockPos.ofFloored(ground.x, ground.y - 0.5, ground.z)), ground.add(0, 0.5, 0), 100, 5.0);
            Compat.sound(w, ground, SoundEvents.ENTITY_GENERIC_EXPLODE, 3.0f, 0.55f);
            Compat.sound(w, ground, SoundEvents.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.5f, 0.7f);
            CameraFx.shake(w, ground, 64, 2.0f, 16, -0.05f);
        }

        @Override
        protected void cleanup(ServerPlayerEntity p) {
            if (!detonated) {
                for (TntEntity tnt : bombs) if (!tnt.isRemoved()) tnt.discard(); // aborted: leave no live TNT behind
            }
            bombs.clear();
        }
    }

    // ===================================================================== STAB SHOT

    public static boolean stabShot(ServerPlayerEntity p) {
        ServerWorld w = Compat.world(p);
        Vec3d eye = p.getEyePos();
        Vec3d end = eye.add(p.getRotationVector().multiply(96));
        BlockHitResult hit = w.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            Msg.bar(p, "No block within 96 blocks.");
            return false;
        }
        Scheduler.add(p.getUuid(), new StabShot(p.getUuid(), hit.getEntityPos()), false);
        return true;
    }

    private static final class StabShot extends PlayerTask {
        private static final int TRAIL_TICKS = 14;       // shorter wind-up
        private static final double RADIUS = 9.0;
        private static final float DAMAGE_CENTER = 70f;  // was 30
        private static final float DAMAGE_EDGE = 45f;
        private final Vec3d at;

        StabShot(UUID id, Vec3d at) {
            super(id);
            this.at = at;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Compat.sound(w, at, SoundEvents.BLOCK_BEACON_ACTIVATE, 2.5f, 0.5f);
                Compat.sound(w, p.getEntityPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.5f, 0.5f);
                Fx.burst(w, ParticleTypes.SONIC_BOOM, p.getEyePos().add(p.getRotationVector().multiply(1.5)), 1, 0, 0);
            }
            if (t < TRAIL_TICKS) {
                double prog = (t + 1) / (double) TRAIL_TICKS;
                double head = at.y + 70.0 * (1.0 - prog);
                Vec3d top = new Vec3d(at.x, head + 10, at.z);
                Vec3d tip = new Vec3d(at.x, head, at.z);
                Fx.line(w, ParticleTypes.END_ROD, top, tip, 0.6);                 // the spear itself
                for (int k = 0; k < 4; k++) {                                     // thick flaming sheath
                    double a = k * Math.PI / 2 + t * 0.6;
                    Vec3d off = new Vec3d(Math.cos(a) * 0.7, 0, Math.sin(a) * 0.7);
                    Fx.line(w, ParticleTypes.FLAME, top.add(off), tip.add(off), 1.0);
                }
                Fx.ring(w, ParticleTypes.LAVA, new Vec3d(at.x, at.y + 0.2, at.z), RADIUS * (1.0 - prog) + 0.5, 12); // converging warning ring
                if (t % 4 == 0) CameraFx.shake(w, at, 40, 0.15f + 0.3f * (float) prog, 6, 0f);
                return false;
            }

            // 1) explosion + damage; entities are captured BEFORE the terrain disappears
            List<LivingEntity> hit = Targeting.nearby(p, at, RADIUS);
            for (LivingEntity e : hit) {
                double d = e.getEntityPos().distanceTo(at);
                Combat.hit(p, e, (float) (DAMAGE_CENTER - (DAMAGE_CENTER - DAMAGE_EDGE) * Math.min(1.0, d / RADIUS)));
                if (e.isAlive()) Compat.ignite(e, 4);
            }
            Compat.lightning(w, at);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, at.add(2.5, 0, 0), 1, 0, 0);
            Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, at.add(-2.5, 0, 1.5), 1, 0, 0);
            Compat.sound(w, at, SoundEvents.ENTITY_GENERIC_EXPLODE, 3.0f, 0.5f);
            Compat.sound(w, at, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 2.5f, 0.6f);

            // 2) crater / vertical shaft (bedrock, block entities, fluids and unbreakables are preserved by Terrain)
            if (Config.cratersBreakBlocks) carveShaft(w);

            // 3) heavy knockback AFTER the crater exists, so survivors are launched out, not dropped in
            for (LivingEntity e : hit) {
                if (e.isAlive()) Combat.knock(e, at, 2.2, 1.3, null);
            }

            Vec3d ground = at.add(0, 0.3, 0);
            Fx.burst(w, ParticleTypes.SONIC_BOOM, at.add(0, 1, 0), 1, 0, 0);
            Wave.spawn(w, ground, ParticleTypes.FLAME, 14, 8, 0);
            Wave.spawn(w, ground, ParticleTypes.LAVA, 10, 7, 1);
            Wave.spawn(w, ground, ParticleTypes.END_ROD, 8, 6, 2);
            Fx.pillar(w, ParticleTypes.FLAME, at, 25, 0.8);                      // column of fire from the shaft
            Fx.burst(w, ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 40, 2.0, 0.05);
            Fx.debris(w, w.getBlockState(BlockPos.ofFloored(at.x, at.y - 0.5, at.z)), at.add(0, 0.5, 0), 100, 3.5);
            CameraFx.shake(w, at, 64, 2.2f, 18, -0.06f);
            return true;
        }

        private void carveShaft(ServerWorld w) {
            int cap = Config.blockBreakCapPerAction;
            int removed = 0;
            int startY = (int) Math.floor(at.y);
            for (int d = 0; d <= 34; d++) {
                int y = startY - d;
                if (y <= w.getBottomY()) break;
                double r = d < 6 ? 5.5 - d * 0.4 : 3.0; // wide funnel mouth narrowing into a shaft
                removed += Terrain.carveDisk(w, at.x, y, at.z, r, cap - removed);
                if (removed >= cap) break;
            }
        }
    }
}
