package dev.azoolotl.godforged.util;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Safe terrain removal. Never touches bedrock/unbreakable blocks, block entities (chests,
 * furnaces, spawners, ...) or fluid blocks, and only edits loaded chunks.
 */
public final class Terrain {
    private Terrain() {}

    public static boolean canBreak(ServerWorld w, BlockPos pos, BlockState s) {
        if (s.isAir()) return false;
        if (!w.isInBuildLimit(pos)) return false;
        if (!w.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        if (s.isOf(Blocks.BEDROCK)) return false;
        if (s.hasBlockEntity()) return false;
        if (s.getBlock() instanceof FluidBlock) return false;
        return s.getHardness(w, pos) >= 0.0f;
    }

    public static boolean remove(ServerWorld w, BlockPos pos) {
        return remove(w, pos, Block.NOTIFY_ALL);
    }

    public static boolean remove(ServerWorld w, BlockPos pos, int flags) {
        BlockState s = w.getBlockState(pos);
        if (!canBreak(w, pos, s)) return false;
        w.setBlockState(pos, Blocks.AIR.getDefaultState(), flags);
        return true;
    }

    /** Cheaper sphere (no neighbour updates) for dozens of simultaneous explosions. */
    public static int carveSphereQuiet(ServerWorld w, Vec3d c, double r, int cap) {
        int R = (int) Math.ceil(r);
        int removed = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = -R; dx <= R; dx++)
            for (int dy = -R; dy <= R; dy++)
                for (int dz = -R; dz <= R; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    if (removed >= cap) return removed;
                    m.set(c.x + dx, c.y + dy, c.z + dz);
                    if (remove(w, m, Block.NOTIFY_LISTENERS)) removed++;
                }
        return removed;
    }

    public static int carveSphere(ServerWorld w, Vec3d c, double r, int cap) {
        int R = (int) Math.ceil(r);
        int removed = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = -R; dx <= R; dx++)
            for (int dy = -R; dy <= R; dy++)
                for (int dz = -R; dz <= R; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    if (removed >= cap) return removed;
                    m.set(c.x + dx, c.y + dy, c.z + dz);
                    if (remove(w, m)) removed++;
                }
        return removed;
    }

    public static int carveBox(ServerWorld w, Vec3d c, double half, int cap) {
        int H = (int) Math.ceil(half);
        int removed = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = -H; dx <= H; dx++)
            for (int dy = -H; dy <= H; dy++)
                for (int dz = -H; dz <= H; dz++) {
                    if (removed >= cap) return removed;
                    m.set(c.x + dx, c.y + dy, c.z + dz);
                    if (remove(w, m)) removed++;
                }
        return removed;
    }

    /** Horizontal disk at a fixed Y. */
    public static int carveDisk(ServerWorld w, double cx, int y, double cz, double r, int cap) {
        int R = (int) Math.ceil(r);
        int removed = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                if (removed >= cap) return removed;
                m.set(cx + dx, y, cz + dz);
                if (remove(w, m)) removed++;
            }
        return removed;
    }
}
