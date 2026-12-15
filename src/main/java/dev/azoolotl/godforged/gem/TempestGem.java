package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.TempestAbilities;
import net.minecraft.server.network.ServerPlayerEntity;

/** TEMPEST: storms and lightning. The passive (20 % lightning on critical hits) lives in TempestAbilities#onAttack. */
public final class TempestGem extends Gem {
    public TempestGem() {
        super("tempest", 0x2FD8FF,
                new Ability("Thunderclap", 900, TempestAbilities::thunderclap),
                new Ability("Heaven's Wrath", 1800, TempestAbilities::wrath));
    }

    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        // event driven (see ModEvents / TempestAbilities#onAttack): nothing to refresh per second
    }
}
