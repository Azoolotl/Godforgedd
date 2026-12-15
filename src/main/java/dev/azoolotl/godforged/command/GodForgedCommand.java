package dev.azoolotl.godforged.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.azoolotl.godforged.ability.Flags;
import dev.azoolotl.godforged.ability.Scheduler;
import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.data.GemData;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.entity.Summons;
import dev.azoolotl.godforged.entity.boss.Encounter;
import dev.azoolotl.godforged.gem.Ability;
import dev.azoolotl.godforged.gem.Gem;
import dev.azoolotl.godforged.gem.Gems;
import dev.azoolotl.godforged.network.ServerNetworking;
import dev.azoolotl.godforged.util.Compat;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * /godforged give|remove|list|inspect|reset|reload|summons (op level 2)
 * /godforged trust add|remove|list (any player: manages their own protected allies)
 */
public final class GodForgedCommand {
    private static final SuggestionProvider<ServerCommandSource> GEM_SUGGESTIONS =
            (ctx, builder) -> CommandSource.suggestMatching(Gems.ALL.keySet(), builder);

    private GodForgedCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(build()));
    }

    private static LiteralArgumentBuilder<ServerCommandSource> build() {
        return literal("godforged")
                .then(literal("give").requires(Compat::isAdmin)
                        .then(argument("gem", StringArgumentType.word()).suggests(GEM_SUGGESTIONS)
                                .then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::give))))
                .then(literal("remove").requires(Compat::isAdmin)
                        .then(argument("gem", StringArgumentType.word()).suggests(GEM_SUGGESTIONS)
                                .then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::remove))))
                .then(literal("list").requires(Compat::isAdmin).executes(GodForgedCommand::list))
                .then(literal("reload").requires(Compat::isAdmin).executes(GodForgedCommand::reload))
                .then(literal("inspect").requires(Compat::isAdmin)
                        .then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::inspect)))
                .then(literal("reset").requires(Compat::isAdmin)
                        .then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::reset)))
                .then(literal("summons").requires(Compat::isAdmin)
                        .then(literal("remove")
                                .then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::removeSummons))))
                .then(literal("boss").requires(Compat::isAdmin)
                        .then(literal("summon").then(literal("forgemaster").executes(GodForgedCommand::bossSummon)))
                        .then(literal("despawn").executes(GodForgedCommand::bossDespawn))
                        .then(literal("status").executes(GodForgedCommand::bossStatus))
                        .then(literal("reset").executes(GodForgedCommand::bossReset)))
                .then(literal("trust")
                        .then(literal("add").then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::trustAdd)))
                        .then(literal("remove").then(argument("player", EntityArgumentType.player()).executes(GodForgedCommand::trustRemove)))
                        .then(literal("list").executes(GodForgedCommand::trustList)));
    }

    private static Gem gem(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, "gem").toLowerCase(Locale.ROOT);
        Gem g = Gems.get(id);
        if (g == null) {
            throw new SimpleCommandExceptionType(Text.literal("Unknown gem '" + id + "'. Use /godforged list")).create();
        }
        return g;
    }

    private static int give(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        Gem g = gem(c);
        ServerPlayerEntity target = EntityArgumentType.getPlayer(c, "player");
        ModData.of(target).owned.add(g.id);
        if (!Gems.carries(target, g.id)) Gems.issue(target, g);
        c.getSource().sendFeedback(() -> Text.literal("Gave the " + g.displayName() + " gem to " + target.getName().getString()), true);
        return 1;
    }

    private static int remove(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        Gem g = gem(c);
        ServerPlayerEntity target = EntityArgumentType.getPlayer(c, "player");
        GemData d = ModData.of(target);
        boolean had = d.owned.remove(g.id);
        Gems.removeItems(target, g.id);
        Scheduler.cancelFor(c.getSource().getServer(), target.getUuid());
        for (int slot = 1; slot <= 2; slot++) {
            String key = g.id + ":" + slot;
            if (d.cooldowns.remove(key) != null) ServerNetworking.syncCooldown(target, key, 0);
        }
        if (g.id.equals("dominion")) Summons.removeAll(target.getUuid());
        if (g.id.equals("vitalis")) dev.azoolotl.godforged.gem.VitalisGem.removeHealthBoost(target);
        c.getSource().sendFeedback(() -> Text.literal(had
                ? "Removed the " + g.displayName() + " gem from " + target.getName().getString()
                : target.getName().getString() + " did not own the " + g.displayName() + " gem"), true);
        return had ? 1 : 0;
    }

    private static int list(CommandContext<ServerCommandSource> c) {
        for (Gem g : Gems.ALL.values()) {
            Ability a1 = g.ability(1), a2 = g.ability(2);
            c.getSource().sendFeedback(() -> Text.literal("- " + g.id + ": [G] " + a1.name() + " (" + a1.cooldownTicks() / 20
                    + "s), [H] " + a2.name() + " (" + a2.cooldownTicks() / 20 + "s)"), false);
        }
        return Gems.ALL.size();
    }

    private static int reload(CommandContext<ServerCommandSource> c) {
        Config.load();
        c.getSource().sendFeedback(() -> Text.literal("GODFORGED config reloaded."), true);
        return 1;
    }

    private static int inspect(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
        GemData d = ModData.of(t);
        long now = Compat.server(t).getOverworld().getTime();
        StringBuilder sb = new StringBuilder(t.getName().getString()).append(": gems=").append(d.owned);
        sb.append(", trusted=").append(d.trusted.size()).append(", summons=").append(Summons.total(t.getUuid()));
        for (Map.Entry<String, Long> e : d.cooldowns.entrySet()) {
            long rem = e.getValue() - now;
            if (rem > 0) sb.append(", ").append(e.getKey()).append("=").append((rem + 19) / 20).append("s");
        }
        if (d.resurrectReadyAt > now) sb.append(", resurrection=").append((d.resurrectReadyAt - now + 19) / 20).append("s");
        c.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
        return 1;
    }

    private static int reset(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
        GemData d = ModData.of(t);
        for (String key : new ArrayList<>(d.cooldowns.keySet())) ServerNetworking.syncCooldown(t, key, 0);
        ServerNetworking.syncCooldown(t, "vitalis:res", 0);
        d.cooldowns.clear();
        d.resurrectReadyAt = 0;
        Scheduler.cancelFor(c.getSource().getServer(), t.getUuid());
        Flags.clear(t.getUuid());
        Summons.removeAll(t.getUuid());
        c.getSource().sendFeedback(() -> Text.literal("Reset gem state (cooldowns, active abilities, summons) for " + t.getName().getString()), true);
        return 1;
    }

    private static int removeSummons(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
        int n = Summons.removeAll(t.getUuid());
        c.getSource().sendFeedback(() -> Text.literal("Removed " + n + " summon(s) of " + t.getName().getString()), true);
        return n;
    }

    // ---- The First Forgemaster ----

    private static int bossSummon(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
        String error = Encounter.summon(Compat.world(p), p.getPos(), p);
        if (error != null) throw new SimpleCommandExceptionType(Text.literal(error)).create();
        c.getSource().sendFeedback(() -> Text.literal("The Origin Forge is forming above " + p.getName().getString() + ". Challengers within 20 blocks will be carried up."), true);
        return 1;
    }

    private static int bossDespawn(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        Encounter e = Encounter.current();
        if (e == null) throw new SimpleCommandExceptionType(Text.literal("There is no Forgemaster encounter.")).create();
        e.abort("The Forgemaster has been dismissed.");
        c.getSource().sendFeedback(() -> Text.literal("Forgemaster dismissed. Players are being returned and the arena is being removed."), true);
        return 1;
    }

    private static int bossStatus(CommandContext<ServerCommandSource> c) {
        Encounter e = Encounter.current();
        String msg = e == null ? "No Forgemaster encounter is active." : e.status();
        c.getSource().sendFeedback(() -> Text.literal(msg), false);
        return 1;
    }

    private static int bossReset(CommandContext<ServerCommandSource> c) {
        Encounter e = Encounter.current();
        if (e != null) e.abort("The encounter was reset by an administrator.");
        else Encounter.recover(c.getSource().getServer()); // also sweeps any arena left over from a crash
        c.getSource().sendFeedback(() -> Text.literal("Forgemaster encounter reset."), true);
        return 1;
    }

    // ---- trust list (self-service) ----

    private static int trustAdd(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity self = c.getSource().getPlayerOrThrow();
        ServerPlayerEntity other = EntityArgumentType.getPlayer(c, "player");
        if (other == self) throw new SimpleCommandExceptionType(Text.literal("You are always protected from your own abilities.")).create();
        boolean added = ModData.of(self).trusted.add(other.getUuid());
        c.getSource().sendFeedback(() -> Text.literal(added
                ? other.getName().getString() + " is now protected from your gem abilities and summons."
                : other.getName().getString() + " is already trusted."), false);
        return 1;
    }

    private static int trustRemove(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity self = c.getSource().getPlayerOrThrow();
        ServerPlayerEntity other = EntityArgumentType.getPlayer(c, "player");
        boolean removed = ModData.of(self).trusted.remove(other.getUuid());
        c.getSource().sendFeedback(() -> Text.literal(removed
                ? other.getName().getString() + " is no longer trusted."
                : other.getName().getString() + " was not trusted."), false);
        return removed ? 1 : 0;
    }

    private static int trustList(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        ServerPlayerEntity self = c.getSource().getPlayerOrThrow();
        StringBuilder sb = new StringBuilder("Trusted allies: ");
        var pm = c.getSource().getServer().getPlayerManager();
        boolean any = false;
        for (UUID u : ModData.of(self).trusted) {
            ServerPlayerEntity p = pm.getPlayer(u);
            sb.append(any ? ", " : "").append(p != null ? p.getName().getString() : u.toString());
            any = true;
        }
        if (!any) sb.append("none");
        c.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
        return 1;
    }
}
