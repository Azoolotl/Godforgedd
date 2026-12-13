package dev.azoolotl.godforged.effect;

import dev.azoolotl.godforged.data.Config;
import dev.azoolotl.godforged.network.CameraFxPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Short, cosmetic camera emphasis. Intensity falls off with distance. Clients can disable it. */
public final class CameraFx {
    private CameraFx() {}

    public static void shake(ServerWorld w, Vec3d at, double radius, float intensity, int ticks, float fov) {
        if (!Config.cameraEffects) return;
        for (ServerPlayerEntity p : PlayerLookup.around(w, at, radius)) {
            float scale = (float) (1.0 - p.getEntityPos().distanceTo(at) / radius);
            if (scale <= 0.05f) continue;
            ServerPlayNetworking.send(p, new CameraFxPayload(intensity * scale, fov * scale, ticks));
        }
    }

    /** Only the caster feels this (activation kick, flight FOV). */
    public static void owner(ServerPlayerEntity p, float intensity, int ticks, float fov) {
        if (!Config.cameraEffects) return;
        ServerPlayNetworking.send(p, new CameraFxPayload(intensity, fov, ticks));
    }
}
