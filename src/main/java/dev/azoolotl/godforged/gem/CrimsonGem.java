package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.CrimsonAbilities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

public final class CrimsonGem extends Gem {
    public CrimsonGem() {
        super("crimson", 0xE0243A,
                new Ability("Crimson Pursuit", 900, CrimsonAbilities::pursuit),
                new Ability("Crimson Cataclysm", 1100, CrimsonAbilities::cataclysm));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        if (serverTick % 40 != 0) return;
        pulse(p, StatusEffects.STRENGTH, 1, 120);
        pulse(p, StatusEffects.RESISTANCE, 1, 120);
    }
}
