package dev.azoolotl.godforged.gem;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;

public abstract class Gem {
    public final String id;
    public final int color;
    private final Ability a1;
    private final Ability a2;

    protected Gem(String id, int color, Ability a1, Ability a2) {
        this.id = id;
        this.color = color;
        this.a1 = a1;
        this.a2 = a2;
    }

    public Ability ability(int slot) {
        return slot == 1 ? a1 : a2;
    }

    public String displayName() {
        StringBuilder sb = new StringBuilder();
        for (String part : id.split("_")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    /** Called for every online owner carrying this gem, once per second. {@code serverTick} is monotonic. */
    public abstract void passive(ServerPlayerEntity p, long serverTick);

    /** Quiet, hidden-particle effect refresh used by passives. */
    protected static void pulse(ServerPlayerEntity p, RegistryEntry<StatusEffect> effect, int amplifier, int duration) {
        p.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier, true, false, true));
    }
}
