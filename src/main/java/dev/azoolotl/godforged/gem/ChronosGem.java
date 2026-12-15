package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.ChronosAbilities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

/** CHRONOS: control over the flow of time. Passive: Resistance II for as long as the gem is carried. */
public final class ChronosGem extends Gem {
    public ChronosGem() {
        super("chronos", 0xE8B84A,
                new Ability("Temporal Prison", 800, ChronosAbilities::prison),
                new Ability("Rewind", 500, ChronosAbilities::rewind));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        if (serverTick % 40 != 0) return;
        pulse(p, StatusEffects.RESISTANCE, 1, 120); // Resistance II, permanent while carried
    }
}
