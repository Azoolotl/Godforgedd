package dev.azoolotl.godforged.network;

import dev.azoolotl.godforged.GodForged;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * S2C: show (or stop showing) the elytra flight POSE on an entity. Purely visual: the server never
 * sets the real gliding flag, so none of vanilla's gliding logic runs for that player.
 */
public record GlidePayload(int entityId, boolean on) implements CustomPayload {
    public static final Id<GlidePayload> ID = new Id<>(GodForged.id("glide"));
    public static final PacketCodec<RegistryByteBuf, GlidePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, GlidePayload::entityId,
            PacketCodecs.BOOLEAN, GlidePayload::on,
            GlidePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
