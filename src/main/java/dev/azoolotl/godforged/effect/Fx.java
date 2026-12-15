package dev.azoolotl.godforged.effect;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Ability-facing visual helpers. Each call is a single compact packet (see {@link Vfx}); counts passed
 * here are the "high quality" amounts and are scaled down on the client for LOW/MEDIUM settings.
 */
public final class Fx {
    private Fx() {}

    public static void burst(ServerWorld w, ParticleEffect p, Vec3d at, int count, double spread, double speed) {
        Vfx.burst(w, p, at, count, spread, spread, spread, speed);
    }

    public static void ring(ServerWorld w, ParticleEffect p, Vec3d c, double r, int n) {
        Vfx.ring(w, p, c, r, n);
    }

    public static void line(ServerWorld w, ParticleEffect p, Vec3d a, Vec3d b, double step) {
        int points = (int) Math.min(64, Math.max(2, Math.ceil(a.distanceTo(b) / Math.max(0.2, step)) + 1));
        Vfx.line(w, p, a, b, points);
    }

    /** Vertical column of particles (light beams, summoning pillars). */
    public static void pillar(ServerWorld w, ParticleEffect p, Vec3d base, double height, double step) {
        Vfx.pillar(w, p, base, height, step);
    }

    /** Spiral strands around an axis (flight trails). */
    public static void helix(ServerWorld w, ParticleEffect p, Vec3d center, Vec3d dir, double radius, int t, int strands) {
        Vfx.helix(w, p, center, dir, radius, strands, t);
    }

    /** Particles flying INWARD to a point: energy build-up / gravity pull. */
    public static void implosion(ServerWorld w, ParticleEffect p, Vec3d c, double radius, int count, int ticks) {
        Vfx.implosion(w, p, c, radius, count, ticks);
    }

    /** Shell of particles drifting outward (domes, explosions' outer layer). */
    public static void sphere(ServerWorld w, ParticleEffect p, Vec3d c, double radius, int count) {
        Vfx.sphere(w, p, c, radius, count);
    }

    /** Jagged lightning strike from {@code height} blocks above {@code base} down to it (drawn client side). */
    public static void bolt(ServerWorld w, ParticleEffect p, Vec3d base, double height) {
        Vfx.bolt(w, p, base, height, 1.0, (int) Math.max(8, height * 1.4));
    }

    /** Crescent slash arc facing {@code dir}. */
    public static void slash(ServerWorld w, ParticleEffect p, Vec3d c, Vec3d dir, double radius, int points) {
        Vfx.slash(w, p, c, dir.normalize().multiply(radius), points);
    }

    /** Block-chunk debris using the block that is actually there (falls back to stone). */
    public static void debris(ServerWorld w, BlockState state, Vec3d at, int count, double spread) {
        Vfx.debris(w, (state == null || state.isAir()) ? Blocks.STONE.getDefaultState() : state, at, count, spread);
    }

    /** Feathered wings swept behind a gliding player (a few line segments per wing). */
    public static void wings(ServerWorld w, ParticleEffect p, Vec3d body, Vec3d look, double scale) {
        Vec3d d = look.normalize();
        Vec3d right = d.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 1e-4) return;
        right = right.normalize();
        double[][] feathers = {{1.4, 1.0, 0.55}, {2.1, 1.7, 0.35}, {2.7, 2.5, 0.1}};
        for (int side = -1; side <= 1; side += 2) {
            Vec3d root = body.add(right.multiply(0.25 * side)).add(0, 0.25, 0);
            for (double[] f : feathers) {
                Vec3d tip = body.add(right.multiply(f[0] * side * scale)).subtract(d.multiply(f[1] * scale)).add(0, f[2] * scale, 0);
                Vfx.line(w, p, root, tip, 6);
            }
        }
    }
}
