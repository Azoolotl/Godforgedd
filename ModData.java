package dev.azoolotl.godforged.data;

import dev.azoolotl.godforged.GodForged;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.player.PlayerEntity;

public final class ModData {
    public static final AttachmentType<GemData> GEM_DATA = AttachmentRegistry.create(
            GodForged.id("gem_data"),
            b -> b.initializer(GemData::new).persistent(GemData.CODEC).copyOnDeath());

    private ModData() {}

    public static void init() {
        // Forces class loading so the attachment is registered during mod init.
    }

    /** Server-side only. */
    public static GemData of(PlayerEntity player) {
        return player.getAttachedOrCreate(GEM_DATA);
    }
}
