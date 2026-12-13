package dev.azoolotl.godforged.effect;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Expanding shockwave ring. The server sends a single packet; the CLIENT animates the expansion
 * over {@code ticks}, so no server task, no entity and no per-tick traffic is involved.
 */
public final class Wave {
    private Wave() {}

    public static void spawn(ServerWorld world, Vec3d center, ParticleEffect particle, double maxRadius, int ticks, int delay) {
        Vfx.wave(world, particle, center, maxRadius, ticks, delay);
    }
}
