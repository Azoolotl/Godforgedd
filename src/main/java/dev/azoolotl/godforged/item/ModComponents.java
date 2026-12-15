package dev.azoolotl.godforged.item;

import com.mojang.serialization.Codec;
import dev.azoolotl.godforged.GodForged;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModComponents {
    /** Present on a gem crafted from a Forgemaster's Core until its owner right-clicks it (attunes it). */
    public static final ComponentType<Boolean> UNATTUNED = Registry.register(Registries.DATA_COMPONENT_TYPE,
            GodForged.id("unattuned"),
            ComponentType.<Boolean>builder().codec(Codec.BOOL).packetCodec(PacketCodecs.BOOLEAN).build());

    private ModComponents() {}

    public static void init() {
        // forces class loading so the component is registered during mod init
    }
}
