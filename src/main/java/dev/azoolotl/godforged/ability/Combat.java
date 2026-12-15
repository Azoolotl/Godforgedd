package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.util.Compat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Shared damage + knockback logic. All abilities go through here. */
public final class Combat {
    private Combat() {}

    public static boolean hit(ServerPlayerEntity owner, LivingEntity target, float amount) {
        return Compat.damage(owner, target, (float) (amount * Config.damageScale), false);
    }

    public static boolean magic(ServerPlayerEntity owner, LivingEntity target, float amount) {
        return Compat.damage(owner, target, (float) (amount * Config.damageScale), true);
    }

    /**
     * Launches {@u007b@code target} away from {@u007b@code from}. The horizontal direction is computed on the XZ plane
     * only, independently from the vertical component, so an attacker directly above or below the
     * target still produces a real launch. If the horizontal offset is ~0, {@u007b@code fallbackDir} (or a
     * deterministic per-entity direction) is used instead.
     */
    public static void knock(Entity target, Vec3d from, double horizontal, double vertical, Vec3d fallbackDir) {
        double dx = target.getX() - from.x;
        double dz = target.getZ() - from.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        double nx, nz;
        if (len > 1.0E-3) {
            nx = dx / len;
            nz = dz / len;
        } else {
            double fx = fallbackDir == null ? 0 : fallbackDir.x;
            double fz = fallbackDir == null ? 0 : fallbackDir.z;
            double fl = Math.sqrt(fx * fx + fz * fz);
            if (fl > 1.0E-3) {
                nx = fx / fl;
                nz = fz / fl;
            } else {
                double a = ((target.getId() * 0.6180339887) % 1.0) * Math.PI * 2;
                nx = Math.cos(a);
                nz = Math.sin(a);
            }
        }
        Compat.launch(target, new Vec3d(nx * horizontal, vertical, nz * horizontal));
    }

    /**
     * Area damage with linear falloff from {@u007b@code maxDamage} at the centre down to
     * {@u007b@code maxDamage * minFraction} at the edge. No sounds/particles (caller decides), knockback optional.
     */
    public static List<LivingEntity> damageArea(ServerPlayerEntity owner, Vec3d at, double radius, float maxDamage,
                                                double minFraction, double horizontalKb, double verticalKb) {
        List<LivingEntity> hit = Targeting.nearby(owner, at, radius);
        for (LivingEntity e : hit) {
            double d = e.getPos().add(0, e.getHeight() * 0.5, 0).distanceTo(at);
            float dmg = (float) (maxDamage * (1.0 - (1.0 - minFraction) * Math.min(1.0, d / radius)));
            hit(owner, e, dmg);
            if (e.isAlive() && horizontalKb > 0) knock(e, at, horizontalKb, verticalKb, null);
        }
        return hit;
    }

    /**
     * Server-authoritative explosion that only harms valid targets and only carves safe terrain
     * (done by the caller). Returns the entities that were hit.
     */
    public static List<LivingEntity> blast(ServerPlayerEntity owner, Vec3d at, double radius, float maxDamage,
                                           double horizontalKb, double verticalKb) {
        List<LivingEntity> hit = Targeting.nearby(owner, at, radius);
        for (LivingEntity e : hit) {
            double d = e.getPos().add(0, e.getHeight() * 0.5, 0).distanceTo(at);
            float dmg = (float) (maxDamage * (1.0 - 0.5 * Math.min(1.0, d / radius)));
            hit(owner, e, dmg);
            if (e.isAlive()) knock(e, at, horizontalKb, verticalKb, null);
        }
        var w = Compat.world(owner);
        Fx.burst(w, ParticleTypes.EXPLOSION, at, 2, 0.6, 0);
        Compat.sound(w, at, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2f, 0.9f);
        return hit;
    }
}
