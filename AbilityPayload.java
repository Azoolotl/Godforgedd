package dev.azoolotl.godforged.network;

import dev.azoolotl.godforged.GodForged;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** C2S: the player pressed ability key 1 (G) or 2 (H). The server decides everything else. */
public record AbilityPayload(int slot) implements CustomPayload {
    public static final Id<AbilityPayload> ID = new Id<>(GodForged.id("ability"));
    public static final PacketCodec<RegistryByteBuf, AbilityPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, AbilityPayload::slot, AbilityPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
