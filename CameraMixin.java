package dev.azoolotl.godforged.mixin.client;

import dev.azoolotl.godforged.client.CameraShake;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the cosmetic screen shake to the rendered camera only (never to the player's real aim). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void godforged$shake(CallbackInfo ci) {
        float[] off = CameraShake.offset();
        if (off != null) setRotation(getYaw() + off[0], getPitch() + off[1]);
    }
}
