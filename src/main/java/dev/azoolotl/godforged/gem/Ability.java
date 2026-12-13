package dev.azoolotl.godforged.gem;

import net.minecraft.server.network.ServerPlayerEntity;

/** One active ability. {@code exec} returns false if it could not start (no cooldown is charged then). */
public record Ability(String name, int cooldownTicks, Exec exec) {
    @FunctionalInterface
    public interface Exec {
        boolean run(ServerPlayerEntity player);
    }
}
