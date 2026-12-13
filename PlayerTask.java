package dev.azoolotl.godforged.ability;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.UUID;

/** A scheduled task bound to an online, living owner. Handles disconnect/death/cleanup uniformly. */
public abstract class PlayerTask implements Scheduler.Task {
    protected final UUID id;
    private int age;
    private boolean cleaned;

    protected PlayerTask(UUID id) {
        this.id = id;
    }

    @Override
    public final boolean tick(MinecraftServer s) {
        ServerPlayerEntity p = s.getPlayerManager().getPlayer(id);
        if (p == null || !p.isAlive() || p.isSpectator()) {
            doCleanup(p);
            return true;
        }
        boolean done = step(p, age++);
        if (done) doCleanup(p);
        return done;
    }

    @Override
    public void cancel(MinecraftServer s) {
        doCleanup(s.getPlayerManager().getPlayer(id));
    }

    private void doCleanup(ServerPlayerEntity p) {
        if (cleaned) return;
        cleaned = true;
        cleanup(p);
    }

    /** @return true when finished. */
    protected abstract boolean step(ServerPlayerEntity p, int t);

    /** Called exactly once. {@code p} may be null if the owner is offline. */
    protected void cleanup(ServerPlayerEntity p) {}
}
