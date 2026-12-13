package dev.azoolotl.godforged.mixin;

import dev.azoolotl.godforged.entity.Summons;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.WardenEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Warden's anger manager and sensors only consider entities that pass isValidTarget. Rejecting
 * the owner / trusted allies here means a Dominion Warden never even builds anger against them.
 * Wardens that are not Dominion summons are untouched (Summons.protects returns false for them).
 */
@Mixin(WardenEntity.class)
public abstract class WardenEntityMixin {
    @Inject(method = "isValidTarget", at = @At("HEAD"), cancellable = true, require = 0)
    private void godforged$protectOwner(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (target != null && Summons.protects((Entity) (Object) this, target)) {
            cir.setReturnValue(false);
        }
    }
}
