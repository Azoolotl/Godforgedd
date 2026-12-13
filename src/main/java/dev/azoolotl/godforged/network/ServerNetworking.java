package dev.azoolotl.godforged.network;

import dev.azoolotl.godforged.ability.AbilityManager;
import dev.azoolotl.godforged.data.ModData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;

public final class ServerNetworking {
    private ServerNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(AbilityPayload.ID, AbilityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CooldownPayload.ID, CooldownPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(VfxPayload.ID, VfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CameraFxPayload.ID, CameraFxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GlidePayload.ID, GlidePayload.CODEC);
        // Handlers run on the server thread. The client only sends "I pressed key N".
        ServerPlayNetworking.registerGlobalReceiver(AbilityPayload.ID,
                (payload, context) -> AbilityManager.request(context.player(), payload.slot()));
    }

    public static void syncCooldown(ServerPlayerEntity p, String key, long end) {
        ServerPlayNetworking.send(p, new CooldownPayload(key, end));
    }

    public static void syncAll(ServerPlayerEntity p) {
        for (Map.Entry<String, Long> e : ModData.of(p).cooldowns.entrySet()) {
            syncCooldown(p, e.getKey(), e.getValue());
        }
    }
}
