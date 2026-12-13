package dev.azoolotl.godforged.ability;

import net.minecraft.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Transient (non-persisted) per-player combat flags. Cleared on disconnect. */
public final class Flags {
    /** Server tick counter, incremented once per END_SERVER_TICK. */
    public static long tick = 0;

    public static final class F {
        public long untouchableUntil;
        public long noFallUntil;
        public long lastRequest = -100;
        public boolean bastion;
        public boolean healing; // re-entrancy guard for Last Bastion
    }

    private static final Map<UUID, F> MAP = new HashMap<>();

    private Flags() {}

    public static F of(UUID id) {
        return MAP.computeIfAbsent(id, k -> new F());
    }

    public static F of(Entity e) {
        return of(e.getUuid());
    }

    public static boolean untouchable(UUID id) {
        F f = MAP.get(id);
        return f != null && f.untouchableUntil > tick;
    }

    public static boolean noFall(UUID id) {
        F f = MAP.get(id);
        return f != null && f.noFallUntil > tick;
    }

    public static void clear(UUID id) {
        MAP.remove(id);
    }
}
