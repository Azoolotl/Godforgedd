package dev.azoolotl.godforged.mixin;

import dev.azoolotl.godforged.ability.TimeSlow;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chronos: skips selected ticks of entities inside a Temporal Prison (see TimeSlow). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void godforged$timeDilation(CallbackInfo ci) {
        if (TimeSlow.shouldSkip((LivingEntity) (Object) this)) ci.cancel();
    }
}
