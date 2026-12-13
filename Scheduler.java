package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.GodForged;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Runs multi-tick ability sequences. Every task belongs to an owner so it can be cancelled when
 * that player dies, disconnects, changes dimension or the server stops.
 */
public final class Scheduler {
    public interface Task {
        /** @return true when the task is finished. */
        boolean tick(MinecraftServer server);

        /** Called when the task is aborted. Must be idempotent. */
        default void cancel(MinecraftServer server) {}
    }

    private static final class Entry {
        final UUID owner;
        final Task task;
        final boolean exclusive;
        boolean dead;

        Entry(UUID owner, Task task, boolean exclusive) {
            this.owner = owner;
            this.task = task;
            this.exclusive = exclusive;
        }
    }

    private static final List<Entry> ACTIVE = new ArrayList<>();
    private static final List<Entry> PENDING = new ArrayList<>();

    private Scheduler() {}

    /** @param exclusive if true the owner cannot start another ability while it runs. */
    public static void add(UUID owner, Task task, boolean exclusive) {
        PENDING.add(new Entry(owner, task, exclusive));
    }

    public static boolean busy(UUID owner) {
        for (Entry e : ACTIVE) if (!e.dead && e.exclusive && e.owner.equals(owner)) return true;
        for (Entry e : PENDING) if (!e.dead && e.exclusive && e.owner.equals(owner)) return true;
        return false;
    }

    public static void tick(MinecraftServer server) {
        if (!PENDING.isEmpty()) {
            ACTIVE.addAll(PENDING);
            PENDING.clear();
        }
        Iterator<Entry> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            if (e.dead) {
                it.remove();
                continue;
            }
            boolean done;
            try {
                done = e.task.tick(server);
            } catch (Throwable t) {
                GodForged.LOG.error("Ability task failed and was aborted", t);
                try {
                    e.task.cancel(server);
                } catch (Throwable ignored) {
                }
                done = true;
            }
            if (done) it.remove();
        }
    }

    /** Marks (never structurally modifies) so it is safe to call from inside a task tick. */
    public static void cancelFor(MinecraftServer server, UUID owner) {
        cancelMatching(server, owner);
    }

    public static void cancelAll(MinecraftServer server) {
        cancelMatching(server, null);
    }

    private static void cancelMatching(MinecraftServer server, UUID owner) {
        for (List<Entry> list : List.of(ACTIVE, PENDING)) {
            for (Entry e : list) {
                if (e.dead || (owner != null && !e.owner.equals(owner))) continue;
                e.dead = true;
                try {
                    e.task.cancel(server);
                } catch (Throwable t) {
                    GodForged.LOG.error("Error while cancelling ability task", t);
                }
            }
        }
    }
}
