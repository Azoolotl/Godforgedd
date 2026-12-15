package dev.azoolotl.godforged.client;

import dev.azoolotl.godforged.effect.Vfx;
import dev.azoolotl.godforged.network.VfxPayload;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Client half of the visual-effects framework. Expands compact {@link VfxPayload}s into particles,
 * scaled by the local quality setting and a hard per-tick particle budget, and animates waves and
 * auras without any server involvement.
 */
public final class VfxClient {
    private interface Anim {
        /** @return true when finished */
        boolean tick(ClientWorld w);
    }

    private static final List<Anim> ANIMS = new ArrayList<>();
    private static int budget;

    private VfxClient() {}

    public static void tick(MinecraftClient mc) {
        budget = ClientSettings.quality.budget;
        CameraShake.tick();
        if (mc.world == null) {
            ANIMS.clear();
            return;
        }
        ANIMS.removeIf(a -> a.tick(mc.world));
    }

    private static double rnd() {
        return ThreadLocalRandom.current().nextDouble();
    }

    private static double sym() {
        return rnd() * 2 - 1;
    }

    private static int scaled(int n, int cap) {
        int v = n <= 2 ? n : Math.round(n * ClientSettings.quality.scale);
        return Math.max(n > 0 ? 1 : 0, Math.min(v, cap));
    }

    private static void spawn(ClientWorld w, ParticleEffect e, double x, double y, double z, double vx, double vy, double vz) {
        if (budget <= 0) return;
        budget--;
        ClientCompat.particle(w, e, x, y, z, vx, vy, vz);
    }

    private static ParticleEffect effect(int rawId) {
        ParticleType<?> t = Registries.PARTICLE_TYPE.get(rawId);
        return t instanceof SimpleParticleType s ? s : null;
    }

    public static void handle(VfxPayload v) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld w = mc.world;
        if (w == null) return;
        if (v.kind() == Vfx.DEBRIS) {
            debris(w, v);
            return;
        }
        ParticleEffect e = effect(v.particle());
        if (e == null) return;
        Vec3d c = new Vec3d(v.x(), v.y(), v.z());
        switch (v.kind()) {
            case Vfx.BURST -> burst(w, e, c, v);
            case Vfx.RING -> ring(w, e, c, v.a(), scaled(v.n(), 160));
            case Vfx.WAVE -> ANIMS.add(new WaveAnim(e, c, v.a(), Math.max(1, v.t()), Math.max(0, v.n())));
            case Vfx.PILLAR -> pillar(w, e, c, v.a(), Math.max(0.2, v.b()));
            case Vfx.LINE -> line(w, e, c, new Vec3d(v.a(), v.b(), v.c()), scaled(v.n(), 64));
            case Vfx.HELIX -> helix(w, e, c, new Vec3d(v.a(), v.b(), v.c()), Math.max(1, v.n()), v.t());
            case Vfx.IMPLOSION -> implosion(w, e, c, v.a(), scaled(v.n(), 120), Math.max(2, v.t()));
            case Vfx.SPHERE -> sphere(w, e, c, v.a(), scaled(v.n(), 160));
            case Vfx.SLASH -> slash(w, e, c, new Vec3d(v.a(), v.b(), v.c()), scaled(v.n(), 48));
            case Vfx.BOLT -> bolt(w, e, c, v.a(), v.b(), v.n());
            case Vfx.AURA -> {
                if (ClientSettings.auras) ANIMS.add(new AuraAnim(e, v.n(), Math.min(200, v.t()), v.a()));
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ one-shot effects

    private static void burst(ClientWorld w, ParticleEffect e, Vec3d c, VfxPayload v) {
        int count = scaled(v.n(), 200);
        double speed = v.t() / 1000.0;
        for (int i = 0; i < count; i++) {
            spawn(w, e, c.x + sym() * v.a(), c.y + sym() * v.b(), c.z + sym() * v.c(),
                    sym() * speed, sym() * speed, sym() * speed);
        }
    }

    private static void ring(ClientWorld w, ParticleEffect e, Vec3d c, double r, int points) {
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            spawn(w, e, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 0, 0.01, 0);
        }
    }

    private static void pillar(ClientWorld w, ParticleEffect e, Vec3d base, double height, double spacing) {
        double step = spacing / Math.max(0.25f, ClientSettings.quality.scale);
        for (double y = 0; y <= height; y += step) {
            spawn(w, e, base.x + sym() * 0.08, base.y + y, base.z + sym() * 0.08, 0, 0.02, 0);
        }
    }

    private static void line(ClientWorld w, ParticleEffect e, Vec3d from, Vec3d d, int points) {
        int n = Math.max(2, points);
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            spawn(w, e, from.x + d.x * t, from.y + d.y * t, from.z + d.z * t, 0, 0, 0);
        }
    }

    private static void helix(ClientWorld w, ParticleEffect e, Vec3d c, Vec3d axisTimesRadius, int strands, int phase) {
        double radius = axisTimesRadius.length();
        if (radius < 1e-4) return;
        Vec3d d = axisTimesRadius.multiply(1.0 / radius);
        Vec3d ref = Math.abs(d.y) < 0.95 ? new Vec3d(0, 1, 0) : new Vec3d(1, 0, 0);
        Vec3d u = d.crossProduct(ref).normalize();
        Vec3d vv = d.crossProduct(u).normalize();
        int n = Math.max(1, scaled(strands, strands));
        for (int k = 0; k < n; k++) {
            double a = phase * 0.7 + k * 2 * Math.PI / n;
            Vec3d off = u.multiply(Math.cos(a) * radius).add(vv.multiply(Math.sin(a) * radius));
            spawn(w, e, c.x + off.x, c.y + off.y, c.z + off.z, 0, 0, 0);
        }
    }

    private static void implosion(ClientWorld w, ParticleEffect e, Vec3d c, double radius, int count, int ticks) {
        for (int i = 0; i < count; i++) {
            Vec3d dir = new Vec3d(sym(), sym(), sym());
            if (dir.lengthSquared() < 1e-4) continue;
            dir = dir.normalize();
            Vec3d p = c.add(dir.multiply(radius));
            double speed = radius / (ticks * 4.0); // end-rod style drag: total travel ~ v * 4..10 ticks
            spawn(w, e, p.x, p.y, p.z, -dir.x * speed, -dir.y * speed, -dir.z * speed);
        }
    }

    private static void sphere(ClientWorld w, ParticleEffect e, Vec3d c, double radius, int count) {
        for (int i = 0; i < count; i++) {
            Vec3d dir = new Vec3d(sym(), sym(), sym());
            if (dir.lengthSquared() < 1e-4) continue;
            dir = dir.normalize();
            spawn(w, e, c.x + dir.x * radius, c.y + dir.y * radius, c.z + dir.z * radius, dir.x * 0.06, dir.y * 0.06, dir.z * 0.06);
        }
    }

    private static void slash(ClientWorld w, ParticleEffect e, Vec3d c, Vec3d dirTimesRadius, int points) {
        double radius = dirTimesRadius.length();
        if (radius < 1e-4) return;
        Vec3d d = dirTimesRadius.multiply(1.0 / radius);
        Vec3d up = new Vec3d(0, 1, 0);
        int n = Math.max(3, points);
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(-70 + 140.0 * i / (n - 1));
            Vec3d p = c.add(d.multiply(Math.cos(a) * radius * 0.9)).add(up.multiply(Math.sin(a) * radius * 0.7));
            spawn(w, e, p.x, p.y, p.z, d.x * 0.12, 0.0, d.z * 0.12);
        }
    }

    /** Jagged strike: a random walk that is pulled onto the impact point as it nears the ground. */
    private static void bolt(ClientWorld w, ParticleEffect e, Vec3d base, double height, double jitter, int segments) {
        int n = Math.max(6, scaled(segments, 80));
        double wx = 0, wz = 0;
        for (int k = 0; k <= n; k++) {
            double fade = 1.0 - k / (double) n;
            wx += sym() * jitter * 0.55;
            wz += sym() * jitter * 0.55;
            double x = base.x + wx * fade, z = base.z + wz * fade, y = base.y + height * fade;
            spawn(w, e, x, y, z, 0, 0, 0);
            if ((k & 1) == 0) spawn(w, ParticleTypes.END_ROD, x, y, z, 0, 0, 0);
        }
    }

    private static void debris(ClientWorld w, VfxPayload v) {
        BlockState state = Block.getStateFromRawId(v.particle());
        if (state == null || state.isAir()) return;
        ParticleEffect e = new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
        int count = scaled(v.n(), 120);
        for (int i = 0; i < count; i++) {
            spawn(w, e, v.x() + sym() * v.a(), v.y() + rnd() * 0.5, v.z() + sym() * v.a(), sym() * 0.25, 0.2 + rnd() * 0.3, sym() * 0.25);
        }
    }

    // ------------------------------------------------------------------ animated effects

    /** Expanding ring, animated entirely client side. */
    private static final class WaveAnim implements Anim {
        private final ParticleEffect e;
        private final Vec3d c;
        private final double maxR;
        private final int duration;
        private final int delay;
        private int age;

        WaveAnim(ParticleEffect e, Vec3d c, double maxR, int duration, int delay) {
            this.e = e;
            this.c = c;
            this.maxR = maxR;
            this.duration = duration;
            this.delay = delay;
        }

        @Override
        public boolean tick(ClientWorld w) {
            int a = age++;
            if (a < delay) return false;
            int step = a - delay + 1;
            double r = maxR * step / duration;
            int points = Math.max(8, Math.round((float) (r * 6.0 * ClientSettings.quality.scale)));
            ring(w, e, c, r, points);
            return step >= duration;
        }
    }

    /** Subtle persistent aura orbiting an entity (idle gem animation). */
    private static final class AuraAnim implements Anim {
        private final ParticleEffect e;
        private final int entityId;
        private final int ticks;
        private final double radius;
        private int age;

        AuraAnim(ParticleEffect e, int entityId, int ticks, double radius) {
            this.e = e;
            this.entityId = entityId;
            this.ticks = ticks;
            this.radius = radius;
        }

        @Override
        public boolean tick(ClientWorld w) {
            Entity ent = w.getEntityById(entityId);
            if (ent == null || ent.isRemoved() || age >= ticks) return true;
            if (age % 3 == 0 && ClientSettings.quality.scale > 0.4f || age % 6 == 0) {
                double a = age * 0.35;
                double y = ent.getY() + 0.2 + ((age * 0.05) % 1.6);
                spawn(w, e, ent.getX() + Math.cos(a) * radius, y, ent.getZ() + Math.sin(a) * radius, 0, 0.012, 0);
            }
            age++;
            return false;
        }
    }
}
