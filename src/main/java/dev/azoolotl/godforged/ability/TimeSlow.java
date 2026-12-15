package dev.azoolotl.godforged.ability;

import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Chronos time dilation: an affected living entity only gets 1 of every 3 of its ticks, so EVERYTHING
 * it does is slower (movement, eating, regeneration, cooldowns, status effects, ...). Applied from
 * LivingEntityMixin; the mixin does nothing while the map is empty.
 */
public final class TimeSlow {
    private static final Map<UUID, Long> SLOWED = new HashMap<>();
    private static final int RUN_ONE_TICK_IN = 3;

    private TimeSlow() {}

    public static void apply(LivingEntity e, int ticks) {
        SLOWED.merge(e.getUuid(), Flags.tick + ticks, Math::max);
    }

    public static boolean isSlowed(LivingEntity e) {
        Long end = SLOWED.get(e.getUuid());
        return end != null && end > Flags.tick;
    }

    /** @return true if this entity's tick must be skipped right now. Server thread only. */
    public static boolean shouldSkip(LivingEntity e) {
        if (SLOWED.isEmpty() || !(e.getEntityWorld() instanceof ServerWorld) || !e.isAlive()) return false;
        Long end = SLOWED.get(e.getUuid());
        if (end == null || end <= Flags.tick) return false;
        return (Flags.tick + e.getId()) % RUN_ONE_TICK_IN != 0; // staggered by id so groups do not stutter in sync
    }

    public static void cleanup() {
        for (Iterator<Map.Entry<UUID, Long>> it = SLOWED.entrySet().iterator(); it.hasNext(); ) {
            if (it.next().getValue() <= Flags.tick) it.remove();
        }
    }
}
