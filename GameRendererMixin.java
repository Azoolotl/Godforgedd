package dev.azoolotl.godforged.mixin.client;

import dev.azoolotl.godforged.client.CameraShake;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Short FOV emphasis (speed rush / impact punch). Disabled together with camera effects. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void godforged$fov(CallbackInfoReturnable<Float> cir) {
        float k = CameraShake.fovScale();
        if (k != 1f) cir.setReturnValue(cir.getReturnValue() * k);
    }
}
