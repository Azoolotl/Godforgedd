package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.CataclysmAbilities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

public final class CataclysmGem extends Gem {
    public CataclysmGem() {
        super("cataclysm", 0xFF7A1A,
                new Ability("Orbital Strike Cannon", 1200, CataclysmAbilities::orbital),
                new Ability("Stab Shot", 1800, CataclysmAbilities::stabShot));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        if (serverTick % 40 != 0) return;
        pulse(p, StatusEffects.STRENGTH, 1, 120);
        pulse(p, StatusEffects.RESISTANCE, 0, 120);
    }
}
