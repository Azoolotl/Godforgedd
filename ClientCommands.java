package dev.azoolotl.godforged.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.text.Text;

import java.util.Locale;

/** /gfx quality|camera|shake|aura|status : per-player visual settings, saved to config/godforged-client.json. */
public final class ClientCommands {
    private ClientCommands() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal("gfx")
                        .then(ClientCommandManager.literal("quality")
                                .then(ClientCommandManager.argument("level", StringArgumentType.word())
                                        .suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(new String[]{"low", "medium", "high"}, b))
                                        .executes(c -> {
                                            String s = StringArgumentType.getString(c, "level").toUpperCase(Locale.ROOT);
                                            try {
                                                ClientSettings.quality = ClientSettings.Quality.valueOf(s);
                                            } catch (IllegalArgumentException ex) {
                                                c.getSource().sendFeedback(Text.literal("Use low, medium or high."));
                                                return 0;
                                            }
                                            ClientSettings.save();
                                            c.getSource().sendFeedback(Text.literal("GODFORGED effects quality: " + s.toLowerCase(Locale.ROOT)));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("camera")
                                .then(ClientCommandManager.literal("on").executes(c -> setCamera(c.getSource(), true)))
                                .then(ClientCommandManager.literal("off").executes(c -> setCamera(c.getSource(), false))))
                        .then(ClientCommandManager.literal("shake")
                                .then(ClientCommandManager.argument("intensity", FloatArgumentType.floatArg(0f, 2f))
                                        .executes(c -> {
                                            ClientSettings.shakeIntensity = FloatArgumentType.getFloat(c, "intensity");
                                            ClientSettings.save();
                                            c.getSource().sendFeedback(Text.literal("Camera shake intensity: " + ClientSettings.shakeIntensity));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("aura")
                                .then(ClientCommandManager.literal("on").executes(c -> setAura(c.getSource(), true)))
                                .then(ClientCommandManager.literal("off").executes(c -> setAura(c.getSource(), false))))
                        .then(ClientCommandManager.literal("status").executes(c -> {
                            c.getSource().sendFeedback(Text.literal("GODFORGED effects: quality=" + ClientSettings.quality.name().toLowerCase(Locale.ROOT)
                                    + ", camera=" + (ClientSettings.cameraEffects ? "on" : "off")
                                    + ", shake=" + ClientSettings.shakeIntensity
                                    + ", auras=" + (ClientSettings.auras ? "on" : "off")));
                            return 1;
                        }))));
    }

    private static int setCamera(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource src, boolean on) {
        ClientSettings.cameraEffects = on;
        ClientSettings.save();
        src.sendFeedback(Text.literal("Camera effects " + (on ? "enabled" : "disabled")));
        return 1;
    }

    private static int setAura(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource src, boolean on) {
        ClientSettings.auras = on;
        ClientSettings.save();
        src.sendFeedback(Text.literal("Gem auras " + (on ? "enabled" : "disabled")));
        return 1;
    }
}
