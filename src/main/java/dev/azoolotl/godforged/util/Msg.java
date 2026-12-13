package dev.azoolotl.godforged.util;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class Msg {
    private Msg() {}

    /** Action-bar message. */
    public static void bar(ServerPlayerEntity p, String text) {
        p.sendMessage(Text.literal(text).formatted(Formatting.GOLD), true);
    }

    public static void chat(ServerPlayerEntity p, String text) {
        p.sendMessage(Text.literal(text).formatted(Formatting.GOLD), false);
    }
}
