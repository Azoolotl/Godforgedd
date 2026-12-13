package dev.azoolotl.godforged.mixin;

import dev.azoolotl.godforged.entity.Summons;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.PiglinBruteBrain;
import net.minecraft.entity.mob.PiglinBruteEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Vanilla Piglin Brutes attack the nearest visible player. For Dominion-owned brutes we drop that
 * choice when it is the owner or a trusted ally, so the brute truly ignores them (no fake swings).
 */
@Mixin(PiglinBruteBrain.class)
public abstract class PiglinBruteBrainMixin {
    @Inject(method = "getTarget", at = @At("RETURN"), cancellable = true, require = 0)
    private static void godforged$filterTarget(PiglinBruteEntity brute,
                                               CallbackInfoReturnable<Optional<? extends LivingEntity>> cir) {
        Optional<? extends LivingEntity> result = cir.getReturnValue();
        if (result != null && result.isPresent() && Summons.protects(brute, result.get())) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
