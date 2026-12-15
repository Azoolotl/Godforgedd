package dev.azoolotl.godforged.effect;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.network.VfxPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Server half of the visual-effects framework. Every method sends ONE small packet to the players
 * who can actually see the effect (within Config.vfxRange); the client builds the particles itself,
 * scaled by its own quality setting. Nothing here creates entities or ticks on the server.
 *
 * <pre>
 * BURST     a,b,c = spread xyz, n = count, t = speed*1000
 * RING      a = radius, n = points
 * WAVE      a = max radius, t = duration ticks, n = start delay ticks (client animated)
 * PILLAR    a = height, b = spacing
 * LINE      (a,b,c) = offset to the end point, n = points
 * HELIX     (a,b,c) = axis * radius, n = strands, t = phase
 * IMPLOSION a = start radius, n = count, t = travel ticks
 * DEBRIS    particle = block-state id, a = spread, n = count
 * AURA      n = entity id, t = duration ticks, a = radius (client animated)
 * SPHERE    a = radius, n = count (shell, drifting outward)
 * SLASH     (a,b,c) = direction * radius, n = points (crescent arc)
 * BOLT      a = height of the bolt above the base point, b = jitter, n = segments (client draws a jagged strike)
 * </pre>
 */
public final class Vfx {
    public static final byte BURST = 0, RING = 1, WAVE = 2, PILLAR = 3, LINE = 4, HELIX = 5,
            IMPLOSION = 6, DEBRIS = 7, AURA = 8, SPHERE = 9, SLASH = 10, BOLT = 11;

    private Vfx() {}

    private static int id(ParticleEffect e) {
        return Registries.PARTICLE_TYPE.getRawId(e.getType());
    }

    private static void send(ServerWorld w, Vec3d at, VfxPayload p) {
        for (ServerPlayerEntity pl : PlayerLookup.around(w, at, Config.vfxRange)) {
            ServerPlayNetworking.send(pl, p);
        }
    }

    public static void burst(ServerWorld w, ParticleEffect e, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        send(w, at, new VfxPayload(BURST, id(e), at.x, at.y, at.z, (float) dx, (float) dy, (float) dz, count, (int) Math.round(speed * 1000)));
    }

    public static void ring(ServerWorld w, ParticleEffect e, Vec3d c, double radius, int points) {
        send(w, c, new VfxPayload(RING, id(e), c.x, c.y, c.z, (float) radius, 0, 0, points, 0));
    }

    public static void wave(ServerWorld w, ParticleEffect e, Vec3d c, double maxRadius, int ticks, int delay) {
        send(w, c, new VfxPayload(WAVE, id(e), c.x, c.y, c.z, (float) maxRadius, 0, 0, delay, ticks));
    }

    public static void pillar(ServerWorld w, ParticleEffect e, Vec3d base, double height, double spacing) {
        send(w, base, new VfxPayload(PILLAR, id(e), base.x, base.y, base.z, (float) height, (float) spacing, 0, 0, 0));
    }

    public static void line(ServerWorld w, ParticleEffect e, Vec3d from, Vec3d to, int points) {
        Vec3d d = to.subtract(from);
        send(w, from.add(d.multiply(0.5)), new VfxPayload(LINE, id(e), from.x, from.y, from.z, (float) d.x, (float) d.y, (float) d.z, points, 0));
    }

    public static void helix(ServerWorld w, ParticleEffect e, Vec3d center, Vec3d axis, double radius, int strands, int phase) {
        Vec3d v = axis.normalize().multiply(radius);
        send(w, center, new VfxPayload(HELIX, id(e), center.x, center.y, center.z, (float) v.x, (float) v.y, (float) v.z, strands, phase));
    }

    public static void implosion(ServerWorld w, ParticleEffect e, Vec3d c, double radius, int count, int ticks) {
        send(w, c, new VfxPayload(IMPLOSION, id(e), c.x, c.y, c.z, (float) radius, 0, 0, count, ticks));
    }

    public static void debris(ServerWorld w, BlockState state, Vec3d at, int count, double spread) {
        send(w, at, new VfxPayload(DEBRIS, Block.getRawIdFromState(state), at.x, at.y, at.z, (float) spread, 0, 0, count, 0));
    }

    public static void aura(ServerWorld w, int entityId, Vec3d at, ParticleEffect e, int ticks, double radius) {
        send(w, at, new VfxPayload(AURA, id(e), at.x, at.y, at.z, (float) radius, 0, 0, entityId, ticks));
    }

    public static void sphere(ServerWorld w, ParticleEffect e, Vec3d c, double radius, int count) {
        send(w, c, new VfxPayload(SPHERE, id(e), c.x, c.y, c.z, (float) radius, 0, 0, count, 0));
    }

    public static void bolt(ServerWorld w, ParticleEffect e, Vec3d base, double height, double jitter, int segments) {
        send(w, base, new VfxPayload(BOLT, id(e), base.x, base.y, base.z, (float) height, (float) jitter, 0, segments, 0));
    }

    public static void slash(ServerWorld w, ParticleEffect e, Vec3d c, Vec3d dirTimesRadius, int points) {
        send(w, c, new VfxPayload(SLASH, id(e), c.x, c.y, c.z, (float) dirTimesRadius.x, (float) dirTimesRadius.y, (float) dirTimesRadius.z, points, 0));
    }
}
