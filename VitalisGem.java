package dev.azoolotl.godforged.gem;

import dev.azoolotl.godforged.ability.VitalisAbilities;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

public final class VitalisGem extends Gem {
    public VitalisGem() {
        super("vitalis", 0x19B85A,
                new Ability("Genesis Pulse", 800, VitalisAbilities::genesis),
                new Ability("Last Bastion", 1800, VitalisAbilities::bastion));
    }

    /**
     * Health Boost III is permanent while an owned Vitalis gem is carried (infinite duration, applied
     * once). Only Absorption is replenished, every 15 seconds. Regeneration keeps its short 7 s pulse.
     */
    @Override
    public void passive(ServerPlayerEntity p, long serverTick) {
        ensureHealthBoost(p);
        if (serverTick % 140 == 0) pulse(p, StatusEffects.REGENERATION, 1, 40);
        if (serverTick % 300 == 0) pulse(p, StatusEffects.ABSORPTION, 1, 320); // Absorption II, refilled every 15 s
    }

    public static void ensureHealthBoost(ServerPlayerEntity p) {
        StatusEffectInstance cur = p.getStatusEffect(StatusEffects.HEALTH_BOOST);
        if (cur == null || !cur.isInfinite() || cur.getAmplifier() != 2) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.HEALTH_BOOST, StatusEffectInstance.INFINITE, 2, true, false, true));
            pulse(p, StatusEffects.ABSORPTION, 1, 320); // start with a full shield
        }
    }

    /** Removes only OUR permanent boost (infinite, amplifier 2) once the gem is gone. */
    public static void removeHealthBoost(ServerPlayerEntity p) {
        StatusEffectInstance cur = p.getStatusEffect(StatusEffects.HEALTH_BOOST);
        if (cur != null && cur.isInfinite() && cur.getAmplifier() == 2) p.removeStatusEffect(StatusEffects.HEALTH_BOOST);
    }
}
