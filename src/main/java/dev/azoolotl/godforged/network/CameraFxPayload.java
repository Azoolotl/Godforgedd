package dev.azoolotl.godforged.network;

import dev.azoolotl.godforged.GodForged;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** S2C: short camera emphasis. Purely cosmetic; clients can disable or scale it. fov &gt; 0 widens, &lt; 0 narrows. */
public record CameraFxPayload(float shake, float fov, int ticks) implements CustomPayload {
    public static final Id<CameraFxPayload> ID = new Id<>(GodForged.id("camera_fx"));
    public static final PacketCodec<RegistryByteBuf, CameraFxPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.FLOAT, CameraFxPayload::shake,
            PacketCodecs.FLOAT, CameraFxPayload::fov,
            PacketCodecs.VAR_INT, CameraFxPayload::ticks,
            CameraFxPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
