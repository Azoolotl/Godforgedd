package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.GodforgedAbilities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

public final class GodforgedGem extends Gem {
    public GodforgedGem() {
        super("godforged", 0xFFD060,
                new Ability("Divine Ascension", 1200, GodforgedAbilities::ascension),
                new Ability("Heaven's Punishment", 700, GodforgedAbilities::punishment));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        if (serverTick % 40 != 0) return;
        pulse(p, StatusEffects.STRENGTH, 1, 120);
        pulse(p, StatusEffects.SPEED, 1, 120);
        pulse(p, StatusEffects.RESISTANCE, 1, 120);
        // Fire / wither / fall immunity is enforced in ModEvents (damage filter).
    }
}
