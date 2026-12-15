package dev.azoolotl.godforged.mixin;

import dev.azoolotl.godforged.entity.Summons;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's despawn check also deletes hostile mobs on Peaceful difficulty. Dominion summons are persistent
 * and owned, so for them this check is skipped entirely; every other mob is untouched.
 */
@Mixin(MobEntity.class)
public abstract class MobEntityMixin {
    @Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true, require = 0)
    private void godforged$keepSummons(CallbackInfo ci) {
        if (Summons.ownerOf((Entity) (Object) this) != null) ci.cancel();
    }
}
