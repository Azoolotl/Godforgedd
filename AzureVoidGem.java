package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.AzureVoidAbilities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

public final class AzureVoidGem extends Gem {
    public AzureVoidGem() {
        super("azure_void", 0x2F86F0,
                new Ability("Event Horizon", 1000, AzureVoidAbilities::horizon),
                new Ability("Celestial Annihilation", 1600, AzureVoidAbilities::annihilation));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        if (serverTick % 40 != 0) return;
        pulse(p, StatusEffects.SPEED, 2, 120); // Speed III only - no other passives
    }
}
