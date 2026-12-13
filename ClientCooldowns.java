package dev.azoolotl.godforged.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Client mirror of the server's cooldowns (display / feedback only; the server is authoritative). */
public final class ClientCooldowns {
    private static final Map<String, Long> ENDS = new HashMap<>();
    private static final Set<String> PENDING = new HashSet<>(); // cooldowns we still owe a "ready" chime

    private ClientCooldowns() {}

    public static void set(String key, long end) {
        if (end <= 0) {
            ENDS.remove(key);
            PENDING.remove(key);
        } else {
            ENDS.put(key, end);
            PENDING.add(key);
        }
    }

    public static long remaining(String key, long now) {
        return Math.max(0, ENDS.getOrDefault(key, 0L) - now);
    }

    /** Keys whose cooldown has just finished (each is returned once). */
    public static List<String> pollReady(long now) {
        List<String> ready = new ArrayList<>();
        for (String key : new ArrayList<>(PENDING)) {
            if (ENDS.getOrDefault(key, 0L) <= now) {
                ready.add(key);
                PENDING.remove(key);
                ENDS.remove(key);
            }
        }
        return ready;
    }

    public static void clear() {
        ENDS.clear();
        PENDING.clear();
    }
}
