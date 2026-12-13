package dev.azoolotl.godforged.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Keeps the elytra flight pose on entities the server told us are in an ability flight. It sets a
 * client-local flag only; nothing is sent back and the server's entity state is never touched.
 * Entries expire on their own (TTL) so a lost "off" packet can never leave someone stuck in the pose.
 */
public final class ClientGlide {
    private static final int TTL_TICKS = 30;
    private static final Map<Integer, Integer> ACTIVE = new HashMap<>();

    private ClientGlide() {}

    public static void set(int entityId, boolean on) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (on) {
            ACTIVE.put(entityId, TTL_TICKS);
        } else if (ACTIVE.remove(entityId) != null && mc.world != null) {
            Entity e = mc.world.getEntityById(entityId);
            if (e instanceof LivingEntity le) ClientCompat.setGliding(le, false);
        }
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            ACTIVE.clear();
            return;
        }
        for (Iterator<Map.Entry<Integer, Integer>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Integer> en = it.next();
            Entity e = mc.world.getEntityById(en.getKey());
            int ttl = en.getValue() - 1;
            if (!(e instanceof LivingEntity le) || e.isRemoved()) {
                it.remove();
                continue;
            }
            if (ttl <= 0) {
                ClientCompat.setGliding(le, false);
                it.remove();
                continue;
            }
            en.setValue(ttl);
            ClientCompat.setGliding(le, true); // re-applied every tick: metadata updates may reset it
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
