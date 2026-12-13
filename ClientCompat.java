package dev.azoolotl.godforged.client;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;

/** Client-side API calls that differ between 1.21.x mappings, isolated in one place. */
public final class ClientCompat {
    private ClientCompat() {}

    /** Client-local elytra flight pose (sets/clears the gliding flag on the client entity only). */
    public static void setGliding(net.minecraft.entity.LivingEntity e, boolean on) {
        if (on) e.startGliding();
        else e.stopGliding();
    }

    public static void particle(ClientWorld w, ParticleEffect e, double x, double y, double z, double vx, double vy, double vz) {
        w.addParticleClient(e, x, y, z, vx, vy, vz); // older mappings: w.addParticle(...)
    }
}
