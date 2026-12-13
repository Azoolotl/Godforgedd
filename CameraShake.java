package dev.azoolotl.godforged.client;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Cosmetic camera shake + FOV emphasis. It only offsets the rendered camera for a few ticks; it never
 * changes the player's real aim, input or movement, so control is never taken away.
 */
public final class CameraShake {
    private static float amplitude;
    private static float fov;
    private static int left;
    private static int total = 1;

    private CameraShake() {}

    public static void add(float shake, float fovKick, int ticks) {
        if (!ClientSettings.cameraEffects) return;
        ticks = Math.max(1, Math.min(40, ticks)); // hard limit: effects stay short
        if (shake > amplitude * ((float) left / total)) amplitude = Math.min(shake, 3f);
        fov = Math.abs(fovKick) > Math.abs(fov) ? fovKick : fov;
        left = Math.max(left, ticks);
        total = Math.max(total, ticks);
    }

    public static void tick() {
        if (left > 0) left--;
        if (left == 0) {
            amplitude = 0;
            fov = 0;
            total = 1;
        }
    }

    /** {yawOffset, pitchOffset} in degrees, or null when idle/disabled. Called every frame. */
    public static float[] offset() {
        if (!ClientSettings.cameraEffects || left <= 0 || amplitude <= 0) return null;
        float a = amplitude * ClientSettings.shakeIntensity * ((float) left / total);
        if (a <= 0.001f) return null;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return new float[]{(float) (r.nextDouble(-1, 1) * a * 1.6), (float) (r.nextDouble(-1, 1) * a * 1.2)};
    }

    /** Multiplier for the field of view (1 = unchanged). */
    public static float fovScale() {
        if (!ClientSettings.cameraEffects || left <= 0 || fov == 0) return 1f;
        float k = fov * ((float) left / total) * ClientSettings.shakeIntensity;
        return Math.max(0.75f, Math.min(1.25f, 1f + k));
    }
}
