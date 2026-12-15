package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** CHRONOS gem: Temporal Prison (G) and Rewind (H). */
public final class ChronosAbilities {
    private ChronosAbilities() {}

    // ===================================================================== TEMPORAL PRISON

    public static boolean prison(ServerPlayerEntity p) {
        Vec3d c = Targeting.focus(p, 12).add(0, 0.1, 0);
        Scheduler.add(p.getUuid(), new Prison(p.getUuid(), c), false);
        return true;
    }

    /** An area where enemies live at one third of normal speed for about 8 seconds. */
    private static final class Prison extends PlayerTask {
        private static final int DURATION = 160;
        private static final double RADIUS = 7.0;
        private final Vec3d c;

        Prison(UUID id, Vec3d c) {
            super(id);
            this.c = c;
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Compat.sound(w, c, SoundEvents.BLOCK_BELL_RESONATE, 1.8f, 0.6f);
                Compat.sound(w, c, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.2f, 0.5f);
                Wave.spawn(w, c.add(0, 0.1, 0), ParticleTypes.WAX_ON, RADIUS, 10, 0);
                CameraFx.shake(w, c, 24, 0.3f, 6, 0f);
            }
            if (t >= DURATION) {
                Fx.burst(w, ParticleTypes.END_ROD, c.add(0, 1.5, 0), 40, RADIUS * 0.4, 0.15);
                Compat.sound(w, c, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.2f, 1.6f);
                return true;
            }
            if (t % 5 == 0) { // re-apply while inside; a short lingering window keeps them slow as they leave
                for (LivingEntity e : Targeting.nearby(p, c, RADIUS)) {
                    TimeSlow.apply(e, 14);
                    if (e instanceof PlayerEntity) { // a player's movement is simulated by their own client, so add a light slow
                        e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 14, 0, false, false, false));
                    }
                    Fx.burst(w, ParticleTypes.ENCHANT, e.getPos().add(0, e.getHeight() * 0.6, 0), 6, 0.35, 0.3);
                }
            }
            // a slowly turning clock hangs over the zone: fast minute hand, slow hour hand, gold rim, rising sand
            Vec3d dial = c.add(0, 3.2, 0);
            double minute = t * 0.12;
            double hour = minute / 12.0;
            if (t % 2 == 0) {
                Fx.line(w, ParticleTypes.END_ROD, dial, dial.add(Math.cos(minute) * 5.0, 0, Math.sin(minute) * 5.0), 0.8);
                Fx.line(w, ParticleTypes.WAX_ON, dial, dial.add(Math.cos(hour) * 3.2, 0, Math.sin(hour) * 3.2), 0.8);
            }
            if (t % 4 == 0) {
                Fx.ring(w, ParticleTypes.WAX_ON, dial, 5.4, 26);
                Fx.ring(w, ParticleTypes.WAX_ON, c.add(0, 0.15, 0), RADIUS, 30);
            }
            Fx.helix(w, ParticleTypes.ENCHANT, c, new Vec3d(0, 1, 0), RADIUS * 0.85, t, 4);
            if (t % 10 == 0) Compat.sound(w, c, SoundEvents.BLOCK_COMPARATOR_CLICK, 0.9f, 0.5f); // a slow tick
            return false;
        }
    }

    // ===================================================================== REWIND

    private record Snap(long tick, RegistryKey<World> dim, Vec3d pos, float yaw, float pitch, float health) {}

    private static final int HISTORY_TICKS = 100;   // remembers the last 5 seconds
    private static final int REWIND_TICKS = 80;     // goes back about 4 seconds
    private static final Map<UUID, ArrayDeque<Snap>> HISTORY = new HashMap<>();

    /** Called every 4 ticks. Only players who own the gem are recorded. */
    public static void record(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.isAlive() || p.isSpectator() || !ModData.of(p).owned.contains("chronos")) {
                HISTORY.remove(p.getUuid());
                continue;
            }
            ArrayDeque<Snap> h = HISTORY.computeIfAbsent(p.getUuid(), k -> new ArrayDeque<>());
            h.addLast(new Snap(Flags.tick, Compat.world(p).getRegistryKey(), p.getPos(), p.getYaw(), p.getPitch(), p.getHealth()));
            while (!h.isEmpty() && Flags.tick - h.peekFirst().tick() > HISTORY_TICKS) h.pollFirst();
        }
    }

    public static void forget(UUID id) {
        HISTORY.remove(id);
    }

    public static boolean rewind(ServerPlayerEntity p) {
        ArrayDeque<Snap> h = HISTORY.get(p.getUuid());
        ServerWorld w = Compat.world(p);
        Snap target = null;
        float peak = p.getHealth();
        if (h != null) {
            for (Snap s : h) {
                if (!s.dim().equals(w.getRegistryKey())) continue; // never rewinds across dimensions
                if (target == null && Flags.tick - s.tick() <= REWIND_TICKS) target = s;
                peak = Math.max(peak, s.health());
            }
        }
        if (target == null) {
            Msg.bar(p, "Not enough time to rewind yet.");
            return false;
        }
        Vec3d from = p.getPos();
        Vec3d to = target.pos();
        // afterimage trail + time rings at both ends
        Fx.line(w, ParticleTypes.WAX_ON, from.add(0, 1, 0), to.add(0, 1, 0), 0.6);
        Fx.line(w, ParticleTypes.END_ROD, from.add(0, 1.4, 0), to.add(0, 1.4, 0), 0.9);
        Fx.implosion(w, ParticleTypes.ENCHANT, from.add(0, 1, 0), 3.0, 36, 6);
        Wave.spawn(w, from.add(0, 0.2, 0), ParticleTypes.WAX_ON, 4, 6, 0);
        Compat.sound(w, from, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.4f, 1.8f);
        Compat.sound(w, from, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.2f, 1.6f);

        Compat.teleportFacing(p, to.x, to.y, to.z, target.yaw(), target.pitch());
        Compat.launch(p, Vec3d.ZERO);
        float lost = Math.max(0f, peak - p.getHealth());
        p.heal(Math.min(14f, lost * 0.6f)); // 60 % of what was lost in the last few seconds
        p.setFireTicks(0);
        Flags.of(p).untouchableUntil = Flags.tick + 10;
        Flags.of(p).noFallUntil = Flags.tick + 40;

        Fx.implosion(w, ParticleTypes.WAX_ON, to.add(0, 1, 0), 3.0, 36, 6);
        Fx.burst(w, ParticleTypes.END_ROD, to.add(0, 1, 0), 30, 0.5, 0.15);
        Wave.spawn(w, to.add(0, 0.2, 0), ParticleTypes.ENCHANT, 5, 7, 0);
        Compat.sound(w, to, SoundEvents.BLOCK_BELL_RESONATE, 1.4f, 1.4f);
        CameraFx.owner(p, 0.25f, 8, -0.06f);
        HISTORY.remove(p.getUuid()); // no chained rewinds
        return true;
    }
}
