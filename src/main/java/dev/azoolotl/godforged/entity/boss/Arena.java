package dev.azoolotl.godforged.entity.boss;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * The Origin Forge: a floating platform with a central summoning dais, radial energy channels, a golden rim
 * and six crystal pillars. It is only ever placed into AIR (or replaceable blocks), every block it places is
 * remembered, and cleanup only removes blocks that are still exactly what the arena placed. Building, phase
 * changes and cleanup are spread over many ticks so they never cause a lag spike.
 */
public final class Arena {
    public static final int PILLAR_HEIGHT = 13;
    private static final Block[] PILLAR_BASE = {Blocks.YELLOW_CONCRETE, Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE,
            Blocks.LIME_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.ORANGE_CONCRETE};
    private static final Block[] PILLAR_GLASS = {Blocks.YELLOW_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS,
            Blocks.LIME_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS};
    /** Every block type the arena can ever contain (used by crash recovery). */
    public static final Set<Block> ARENA_BLOCKS = new HashSet<>();

    static {
        Collections.addAll(ARENA_BLOCKS, Blocks.GOLD_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.SMOOTH_QUARTZ,
                Blocks.CRYING_OBSIDIAN, Blocks.PURPUR_BLOCK, Blocks.SEA_LANTERN, Blocks.POLISHED_BLACKSTONE, Blocks.WHITE_CONCRETE);
        Collections.addAll(ARENA_BLOCKS, PILLAR_BASE);
        Collections.addAll(ARENA_BLOCKS, PILLAR_GLASS);
    }

    private record Op(BlockPos pos, BlockState state, BlockState expect) {}

    public final BlockPos center; // standing level of the floor (the floor blocks are at y-1)
    public final int radius;
    private final Map<Long, BlockState> placed = new HashMap<>();
    private final ArrayDeque<Op> queue = new ArrayDeque<>();
    private final Map<Long, BlockState> temps = new HashMap<>();

    public Arena(BlockPos center, int radius) {
        this.center = center;
        this.radius = radius;
    }

    public Vec3d top() {
        return new Vec3d(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
    }

    /** Position of pillar {@code k} (0..5), in block coordinates around the centre. */
    public static int[] pillarOffset(int radius, int k) {
        double a = Math.toRadians(30 + 60 * k);
        double r = radius - 5;
        return new int[]{(int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r)};
    }

    // ------------------------------------------------------------------ shape

    static BlockState floorBlock(int dx, int dz, int radius, int phase) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > radius) return null;
        if (d <= 2.5) return Blocks.GOLD_BLOCK.getDefaultState();
        if (d <= 5.5) return (d >= 3.4 && d <= 4.4 ? Blocks.GOLD_BLOCK : Blocks.CHISELED_QUARTZ_BLOCK).getDefaultState();
        if (d >= radius - 1.2) {
            return ((phase >= 3 && ((dx + dz) & 3) == 0) ? Blocks.SEA_LANTERN : Blocks.GOLD_BLOCK).getDefaultState();
        }
        double ang = Math.toDegrees(Math.atan2(dz, dx));
        double rel = ((ang - 30) % 60 + 60) % 60;
        double off = Math.min(rel, 60 - rel);
        if (d * Math.sin(Math.toRadians(off)) <= 0.75 && d < radius - 4) { // energy channels toward the six pillars
            return (phase >= 3 ? Blocks.GOLD_BLOCK : Blocks.CRYING_OBSIDIAN).getDefaultState();
        }
        if (Math.floorMod(dx, 6) == 0 && Math.floorMod(dz, 6) == 0) return Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState(); // runes
        int h = ((dx * 73856093) ^ (dz * 19349663)) & 15;
        return switch (phase) {
            case 1 -> (h < 10 ? Blocks.QUARTZ_BLOCK : Blocks.SMOOTH_QUARTZ).getDefaultState();
            case 2 -> (h < 2 ? Blocks.CRYING_OBSIDIAN : h < 5 ? Blocks.PURPUR_BLOCK : Blocks.SMOOTH_QUARTZ).getDefaultState(); // armour of the world cracks
            default -> (h == 0 ? Blocks.SEA_LANTERN : h < 5 ? Blocks.GOLD_BLOCK : Blocks.WHITE_CONCRETE).getDefaultState();   // the celestial forge
        };
    }

    /** Emits every floor block (top layer y-1, under layer y-2) for a phase. */
    static void floor(BlockPos c, int radius, int phase, BiConsumer<BlockPos, BlockState> out) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockState top = floorBlock(dx, dz, radius, phase);
                if (top == null) continue;
                out.accept(new BlockPos(c.getX() + dx, c.getY() - 1, c.getZ() + dz), top);
                if (Math.sqrt(dx * dx + dz * dz) <= radius - 2) {
                    out.accept(new BlockPos(c.getX() + dx, c.getY() - 2, c.getZ() + dz), Blocks.POLISHED_BLACKSTONE.getDefaultState());
                }
            }
        }
    }

    static void pillars(BlockPos c, int radius, BiConsumer<BlockPos, BlockState> out) {
        for (int k = 0; k < 6; k++) {
            int[] o = pillarOffset(radius, k);
            int px = c.getX() + o[0], pz = c.getZ() + o[1];
            for (int h = 0; h <= PILLAR_HEIGHT; h++) {
                int y = c.getY() + h;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean plus = dx == 0 || dz == 0;
                        BlockState st;
                        if (h <= 3) st = PILLAR_BASE[k].getDefaultState();
                        else if (h <= 10 && plus) st = PILLAR_GLASS[k].getDefaultState();
                        else if (h <= 12 && dx == 0 && dz == 0) st = PILLAR_GLASS[k].getDefaultState();
                        else if (h == 13 && dx == 0 && dz == 0) st = Blocks.SEA_LANTERN.getDefaultState();
                        else continue;
                        out.accept(new BlockPos(px + dx, y, pz + dz), st);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ build / evolve / clear (queued)

    public void beginBuild(int phase) {
        floor(center, radius, phase, (pos, st) -> queue.add(new Op(pos, st, null)));
        pillars(center, radius, (pos, st) -> queue.add(new Op(pos, st, null)));
    }

    /** Re-skins the floor for a new phase (only blocks that are still exactly what we placed). */
    public void evolve(int phase) {
        floor(center, radius, phase, (pos, st) -> {
            BlockState old = placed.get(pos.asLong());
            if (old != null && old != st) queue.add(new Op(pos, st, old));
        });
    }

    public void beginClear() {
        queue.clear();
        for (Map.Entry<Long, BlockState> e : placed.entrySet()) {
            queue.add(new Op(BlockPos.fromLong(e.getKey()), Blocks.AIR.getDefaultState(), e.getValue()));
        }
    }

    public int pending() {
        return queue.size();
    }

    /** Processes up to {@code budget} queued operations. @return true when the queue is empty. */
    public boolean tickQueue(ServerWorld w, int budget) {
        while (budget-- > 0 && !queue.isEmpty()) {
            Op op = queue.pollFirst();
            if (!w.isInBuildLimit(op.pos())) continue;
            BlockState cur = w.getBlockState(op.pos());
            boolean isClear = op.state().isAir();
            if (op.expect() == null) {
                if (!(cur.isAir() || cur.isReplaceable())) continue; // never overwrite someone's block
            } else if (cur != op.expect()) {
                if (isClear) placed.remove(op.pos().asLong()); // someone changed it: leave it alone and forget it
                continue;
            }
            w.setBlockState(op.pos(), op.state(), Block.NOTIFY_LISTENERS);
            if (isClear) placed.remove(op.pos().asLong());
            else placed.put(op.pos().asLong(), op.state());
        }
        return queue.isEmpty();
    }

    // ------------------------------------------------------------------ temporary structures (World Reforging)

    /** Places a temporary block if the cell is free of blocks AND entities. */
    public boolean placeTemp(ServerWorld w, BlockPos pos, BlockState st) {
        if (!w.isInBuildLimit(pos)) return false;
        BlockState cur = w.getBlockState(pos);
        if (!(cur.isAir() || cur.isReplaceable())) return false;
        Box box = new Box(pos);
        if (!w.getEntitiesByClass(LivingEntity.class, box, e -> true).isEmpty()) return false;
        w.setBlockState(pos, st, Block.NOTIFY_ALL);
        temps.put(pos.asLong(), st);
        return true;
    }

    public void removeTemps(ServerWorld w) {
        for (Map.Entry<Long, BlockState> e : temps.entrySet()) {
            BlockPos pos = BlockPos.fromLong(e.getKey());
            if (w.getBlockState(pos) == e.getValue()) w.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        }
        temps.clear();
    }

    // ------------------------------------------------------------------ crash recovery

    /** Removes arena blocks inside the footprint (used on startup if a previous session ended mid-fight). */
    public static int clearFootprint(ServerWorld w, BlockPos c, int radius) {
        int[] removed = {0};
        BiConsumer<BlockPos, BlockState> sweep = (pos, st) -> {
            if (!w.isInBuildLimit(pos)) return;
            BlockState cur = w.getBlockState(pos);
            if (ARENA_BLOCKS.contains(cur.getBlock())) {
                w.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                removed[0]++;
            }
        };
        floor(c, radius, 1, sweep);
        floor(c, radius, 2, sweep);
        floor(c, radius, 3, sweep);
        pillars(c, radius, sweep);
        return removed[0];
    }
}
