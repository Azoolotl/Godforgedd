package dev.azoolotl.godforged.network;

import dev.azoolotl.godforged.GodForged;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * S2C: one compact "visual effect" instead of hundreds of vanilla particle packets. The client
 * expands it into particles according to its own quality setting. Field meaning depends on
 * {@code kind}; see {@link dev.azoolotl.godforged.effect.Vfx}.
 */
public record VfxPayload(byte kind, int particle, double x, double y, double z,
                         float a, float b, float c, int n, int t) implements CustomPayload {
    public static final Id<VfxPayload> ID = new Id<>(GodForged.id("vfx"));
    public static final PacketCodec<RegistryByteBuf, VfxPayload> CODEC = new PacketCodec<>() {
        @Override
        public VfxPayload decode(RegistryByteBuf buf) {
            return new VfxPayload(buf.readByte(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public void encode(RegistryByteBuf buf, VfxPayload v) {
            buf.writeByte(v.kind);
            buf.writeVarInt(v.particle);
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
            buf.writeFloat(v.a);
            buf.writeFloat(v.b);
            buf.writeFloat(v.c);
            buf.writeVarInt(v.n);
            buf.writeVarInt(v.t);
        }
    };

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
