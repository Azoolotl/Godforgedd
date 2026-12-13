package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.DominionAbilities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

public final class DominionGem extends Gem {
    public DominionGem() {
        super("dominion", 0x8A4DE0,
                new Ability("Piglin Legion", 1200, DominionAbilities::legion),
                new Ability("Warden", 3000, DominionAbilities::warden));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        if (serverTick % 40 != 0) return;
        pulse(p, StatusEffects.STRENGTH, 0, 120);
        pulse(p, StatusEffects.RESISTANCE, 0, 120);
    }
}
