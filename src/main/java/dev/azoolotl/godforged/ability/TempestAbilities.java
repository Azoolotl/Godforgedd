package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.gem.Gems;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/** TEMPEST gem: Thunderclap (G), Heaven's Wrath (H) and the critical-hit lightning passive. */
public final class TempestAbilities {
    private static final double CRIT_LIGHTNING_CHANCE = 0.20;

    private TempestAbilities() {}

    /**
     * One cyan strike. The damage is magic damage, which bypasses armour (armour-piercing). The bolt itself is
     * drawn as particles (cyan, never the vanilla yellow bolt) and never sets anything on fire.
     */
    public static void strike(ServerPlayerEntity p, LivingEntity e, float damage, double kbH, double kbV) {
        ServerWorld w = Compat.world(p);
        Vec3d at = e.getPos();
        Fx.bolt(w, ParticleTypes.ELECTRIC_SPARK, at, 24);
        Fx.bolt(w, ParticleTypes.SOUL_FIRE_FLAME, at, 24);
        Fx.burst(w, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 22, 0.5, 0.25);
        Wave.spawn(w, at.add(0, 0.15, 0), ParticleTypes.SOUL_FIRE_FLAME, 2.6, 4, 0); // electric-blue ring
        Compat.sound(w, at, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.9f, 1.3f);
        Compat.sound(w, at, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.0f + ThreadLocalRandom.current().nextFloat() * 0.4f);
        Combat.magic(p, e, damage);
        if (e.isAlive() && kbH > 0) Combat.knock(e, p.getPos(), kbH, kbV, p.getRotationVector());
    }

    private static void stormCloud(ServerWorld w, Vec3d above, double spread) {
        Fx.burst(w, ParticleTypes.CLOUD, above, 16, spread, 0.0);
        Fx.burst(w, ParticleTypes.LARGE_SMOKE, above, 5, spread * 0.8, 0.0);
        Fx.burst(w, ParticleTypes.ELECTRIC_SPARK, above, 4, spread * 0.7, 0.05);
    }

    // ===================================================================== THUNDERCLAP

    public static boolean thunderclap(ServerPlayerEntity p) {
        Scheduler.add(p.getUuid(), new Thunderclap(p.getUuid()), false);
        return true;
    }

    /** 15 seconds: every entity near the caster is struck, two bolts at a time. */
    private static final class Thunderclap extends PlayerTask {
        private static final int DURATION = 300;
        private static final double RADIUS = 12.0;

        Thunderclap(UUID id) {
            super(id);
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Compat.sound(w, p.getPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.6f, 0.8f);
                Wave.spawn(w, p.getPos().add(0, 0.2, 0), ParticleTypes.SOUL_FIRE_FLAME, RADIUS, 10, 0);
                CameraFx.shake(w, p.getPos(), 28, 0.5f, 8, 0f);
            }
            if (t >= DURATION) return true;
            Vec3d above = p.getPos().add(0, 7, 0);
            if (t % 10 == 0) stormCloud(w, above, 3.5);                       // the storm hangs over the caster
            if (t % 20 == 0) Wave.spawn(w, p.getPos().add(0, 0.2, 0), ParticleTypes.ELECTRIC_SPARK, RADIUS, 12, 0);
            if (t % 8 == 0) {
                List<LivingEntity> near = new ArrayList<>(Targeting.nearby(p, p.getPos(), RADIUS));
                Collections.shuffle(near);
                for (int i = 0; i < Math.min(2, near.size()); i++) strike(p, near.get(i), 4.5f, 0.35, 0.25);
            }
            return false;
        }
    }

    // ===================================================================== HEAVEN'S WRATH

    public static boolean wrath(ServerPlayerEntity p) {
        List<UUID> targets = Targeting.nearby(p, p.getPos(), 16).stream().limit(8).map(LivingEntity::getUuid).collect(Collectors.toList());
        if (targets.isEmpty()) {
            Msg.bar(p, "No enemies in range.");
            return false;
        }
        Scheduler.add(p.getUuid(), new Wrath(p.getUuid(), targets), true);
        return true;
    }

    /** Marks enemies, then five heavy armour-piercing strikes, each leaving 15 s of debuffs. */
    private static final class Wrath extends PlayerTask {
        private static final int MARK_TICKS = 24;
        private static final int STRIKES = 5;
        private static final int INTERVAL = 12;
        private static final int DEBUFF_TICKS = 300; // 15 seconds
        private final List<UUID> targets;
        private int strikes;

        Wrath(UUID id, List<UUID> targets) {
            super(id);
            this.targets = targets;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Compat.sound(w, p.getPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.8f, 0.6f);
                Compat.sound(w, p.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4f, 1.6f);
                stormCloud(w, p.getPos().add(0, 9, 0), 6.0);
                Wave.spawn(w, p.getPos().add(0, 0.2, 0), ParticleTypes.SOUL_FIRE_FLAME, 16, 10, 0);
                CameraFx.shake(w, p.getPos(), 32, 0.6f, 10, 0f);
            }
            if (t < MARK_TICKS && t % 4 == 0) { // marks: a closing ring and a thin beam over every victim
                double r = 3.0 - 2.0 * t / MARK_TICKS;
                for (UUID u : targets) {
                    if (w.getEntity(u) instanceof LivingEntity le && le.isAlive()) {
                        Fx.ring(w, ParticleTypes.SOUL_FIRE_FLAME, le.getPos().add(0, 0.1, 0), r, 14);
                        Fx.pillar(w, ParticleTypes.ELECTRIC_SPARK, le.getPos(), 6, 0.9);
                    }
                }
            }
            if (t >= MARK_TICKS && (t - MARK_TICKS) % INTERVAL == 0 && strikes < STRIKES) {
                strikes++;
                for (UUID u : targets) {
                    if (!(w.getEntity(u) instanceof LivingEntity le) || !le.isAlive()) continue;
                    strike(p, le, 11f, 1.5, 0.7); // heavy knockback
                    if (le.isAlive()) {
                        le.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, DEBUFF_TICKS, 1, false, true, true));
                        le.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, DEBUFF_TICKS, 0, false, true, true));
                        le.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, DEBUFF_TICKS, 0, false, true, true));
                    }
                }
                CameraFx.shake(w, p.getPos(), 30, 0.65f, 7, -0.03f);
                stormCloud(w, p.getPos().add(0, 9, 0), 6.0);
            }
            return strikes >= STRIKES && t >= MARK_TICKS + (STRIKES - 1) * INTERVAL + 8;
        }
    }

    // ===================================================================== PASSIVE: crits call lightning

    /** Replicates vanilla's critical-hit conditions at the moment of the swing. */
    private static boolean isCriticalHit(ServerPlayerEntity p) {
        return p.getAttackCooldownProgress(0.5f) > 0.9f
                && p.fallDistance > 0 && !p.isOnGround() && !p.isClimbing() && !p.isTouchingWater()
                && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !p.hasVehicle() && !p.isSprinting();
    }

    /** Called from the attack event (server side only). */
    public static void onAttack(ServerPlayerEntity p, LivingEntity target) {
        if (!ModData.of(p).owned.contains("tempest") || !Gems.carries(p, "tempest")) return;
        if (!Targeting.valid(p, target) || !isCriticalHit(p)) return;
        if (ThreadLocalRandom.current().nextDouble() >= CRIT_LIGHTNING_CHANCE) return;
        strike(p, target, 7f, 0.5, 0.3);
    }
}
