package dev.azoolotl.godforged.effect;

import dev.azoolotl.godforged.network.GlidePayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Elytra-style flight animation for ability flights. The pose is applied on the CLIENTS only
 * (see ClientGlide). Setting the real gliding flag on the server is deliberately avoided: vanilla's
 * glide tick then expects a glider item and picks a random equipment slot to damage, which crashes
 * with "Bound must be positive" when none is equipped.
 */
public final class GlideFx {
    private GlideFx() {}

    /** Call with {@code true} at the start and about every second while flying; {@code false} at the end. */
    public static void set(ServerPlayerEntity p, boolean on) {
        GlidePayload payload = new GlidePayload(p.getId(), on);
        ServerPlayNetworking.send(p, payload);
        for (ServerPlayerEntity other : PlayerLookup.tracking(p)) {
            if (other != p) ServerPlayNetworking.send(other, payload);
        }
    }
}
