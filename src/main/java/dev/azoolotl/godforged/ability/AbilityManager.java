package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.GodForged;
import dev.azoolotl.godforged.data.GemData;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.effect.GemFx;
import dev.azoolotl.godforged.gem.Ability;
import dev.azoolotl.godforged.gem.Gem;
import dev.azoolotl.godforged.gem.Gems;
import dev.azoolotl.godforged.network.ServerNetworking;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.minecraft.server.network.ServerPlayerEntity;

/** The only entry point for activating abilities. Everything is validated here, server side. */
public final class AbilityManager {
    private AbilityManager() {}

    public static void request(ServerPlayerEntity p, int slot) {
        if (slot != 1 && slot != 2) return;
        Flags.F flags = Flags.of(p.getUuid());
        if (Flags.tick - flags.lastRequest < 4) return; // packet-spam / duplicate guard
        flags.lastRequest = Flags.tick;
        if (!p.isAlive() || p.isSpectator()) return;

        Gem gem = Gems.activeGem(p);
        if (gem == null) return;
        GemData data = ModData.of(p);
        if (!data.owned.contains(gem.id)) {
            Msg.bar(p, "This gem does not belong to you.");
            return;
        }
        Ability ability = gem.ability(slot);
        String key = gem.id + ":" + slot;
        long now = Compat.server(p).getOverworld().getTime();
        long end = data.cooldownEnd(key);
        if (end > now) {
            Msg.bar(p, ability.name() + " ready in " + ((end - now + 19) / 20) + "s");
            return;
        }
        if (Scheduler.busy(p.getUuid())) {
            Msg.bar(p, "Another ability is still active.");
            return;
        }
        boolean started;
        try {
            started = ability.exec().run(p);
        } catch (Throwable t) {
            GodForged.LOG.error("Ability {} failed for {}", key, p.getName().getString(), t);
            started = false;
        }
        if (started) {
            long newEnd = now + ability.cooldownTicks();
            data.cooldowns.put(key, newEnd);
            ServerNetworking.syncCooldown(p, key, newEnd);
            GemFx.activation(p, gem, slot);   // build-up, flash, gem animation + layered sound
            Msg.bar(p, ability.name() + "!");
        }
    }
}
