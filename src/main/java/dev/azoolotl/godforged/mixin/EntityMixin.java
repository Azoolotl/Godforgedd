package dev.azoolotl.godforged.mixin;

import dev.azoolotl.godforged.entity.Summons;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.mob.WardenEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Last line of defence against burrowing: a Dominion-owned Warden that finishes its dig animation
 * would be removed with {@code discard()}. We veto that and stand it back up. Our own removals use
 * RemovalReason.KILLED, so they are never blocked. Only Dominion-owned Wardens are affected.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "remove", at = @At("HEAD"), cancellable = true, require = 0)
    private void godforged$noBurrow(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (reason == Entity.RemovalReason.DISCARDED
                && self instanceof WardenEntity warden
                && warden.isInPose(EntityPose.DIGGING)
                && Summons.ownerOf(warden) != null) {
            warden.setPose(EntityPose.STANDING);
            ci.cancel();
        }
    }
}
