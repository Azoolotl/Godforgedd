package dev.azoolotl.godforged.network;

import dev.azoolotl.godforged.GodForged;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** S2C: cooldown {@code key} ("gem:slot") ends at world game time {@code endTime} (0 = ready). */
public record CooldownPayload(String key, long endTime) implements CustomPayload {
    public static final Id<CooldownPayload> ID = new Id<>(GodForged.id("cooldown"));
    public static final PacketCodec<RegistryByteBuf, CooldownPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.STRING, CooldownPayload::key,
            PacketCodecs.VAR_LONG, CooldownPayload::endTime,
            CooldownPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
