package dev.azoolotl.godforged.mixin;

import dev.azoolotl.godforged.entity.Summons;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.HostileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hostile mobs are deleted on Peaceful difficulty. Dominion summons are exempt so they never vanish. */
@Mixin(HostileEntity.class)
public abstract class HostileEntityMixin {
    @Inject(method = "isDisallowedInPeaceful", at = @At("HEAD"), cancellable = true, require = 0)
    private void godforged$summonsSurvivePeaceful(CallbackInfoReturnable<Boolean> cir) {
        if (Summons.ownerOf((Entity) (Object) this) != null) cir.setReturnValue(false);
    }
}
