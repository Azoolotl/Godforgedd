package dev.azoolotl.godforged.effect;

import dev.azoolotl.godforged.gem.Gem;
import dev.azoolotl.godforged.util.Compat;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.Map;

/** Per-gem visual identity (palette) plus the shared activation flourish and idle aura. */
public final class GemFx {
    public record Palette(ParticleEffect main, ParticleEffect accent, ParticleEffect spark, float pitch) {}

    private static final Map<String, Palette> PALETTES = Map.of(
            "godforged", new Palette(ParticleTypes.END_ROD, ParticleTypes.FLAME, ParticleTypes.GLOW, 1.25f),
            "crimson", new Palette(ParticleTypes.CRIMSON_SPORE, ParticleTypes.FLAME, ParticleTypes.CRIT, 0.8f),
            "azure_void", new Palette(ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.REVERSE_PORTAL, ParticleTypes.END_ROD, 1.0f),
            "vitalis", new Palette(ParticleTypes.HAPPY_VILLAGER, ParticleTypes.END_ROD, ParticleTypes.HEART, 1.5f),
            "dominion", new Palette(ParticleTypes.WITCH, ParticleTypes.SOUL, ParticleTypes.ENCHANT, 0.7f),
            "cataclysm", new Palette(ParticleTypes.FLAME, ParticleTypes.LAVA, ParticleTypes.ELECTRIC_SPARK, 0.6f),
            "tempest", new Palette(ParticleTypes.ELECTRIC_SPARK, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.END_ROD, 1.4f),
            "chronos", new Palette(ParticleTypes.WAX_ON, ParticleTypes.END_ROD, ParticleTypes.ENCHANT, 1.1f));

    private GemFx() {}

    public static Palette palette(String gemId) {
        return PALETTES.getOrDefault(gemId, PALETTES.get("godforged"));
    }

    /**
     * Activation flourish: energy converges on the caster, flash of sparks, a small ground ring,
     * the arm swings (gem "use" animation) and a layered resonance sound. Called by the AbilityManager
     * the moment an ability actually starts, so visuals and gameplay are in sync.
     */
    public static void activation(ServerPlayerEntity p, Gem gem, int slot) {
        ServerWorld w = Compat.world(p);
        Palette pal = palette(gem.id);
        Vec3d chest = p.getPos().add(0, 1.1, 0);
        Fx.implosion(w, pal.main(), chest, 2.6, 30, 8);          // energy build-up converging
        Fx.burst(w, pal.spark(), chest, 14, 0.45, 0.12);           // activation flash
        Wave.spawn(w, p.getPos().add(0, 0.15, 0), pal.accent(), 2.8, 6, 0);
        p.swingHand(Hand.MAIN_HAND, true);
        float pitch = pal.pitch() * (slot == 1 ? 1.0f : 0.8f);
        Compat.sound(w, p.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0f, pitch);
        Compat.sound(w, p.getPos(), SoundEvents.ENTITY_ILLUSIONER_PREPARE_MIRROR, 0.45f, pitch + 0.2f);
        CameraFx.owner(p, 0.18f, 5, slot == 1 ? 0.04f : -0.04f);
    }

    /** Subtle idle aura around a player holding this gem; the client animates it for {@code ticks}. */
    public static void idleAura(ServerPlayerEntity p, Gem gem) {
        Vfx.aura(Compat.world(p), p.getId(), p.getPos(), palette(gem.id).main(), 50, 0.8);
    }
}
