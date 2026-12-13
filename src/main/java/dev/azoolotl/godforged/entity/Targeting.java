package dev.azoolotl.godforged.entity;

import dev.azoolotl.godforged.data.GemData;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.util.Compat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Single source of truth for "who may this ability affect". */
public final class Targeting {
    private Targeting() {}

    /** Owner, trusted allies and summons belonging to either are protected. */
    public static boolean isProtected(ServerPlayerEntity owner, Entity e) {
        if (e == owner || e.getUuid().equals(owner.getUuid())) return true;
        GemData d = ModData.of(owner);
        if (e instanceof PlayerEntity pe && d.trusted.contains(pe.getUuid())) return true;
        UUID so = Summons.ownerOf(e);
        return so != null && (so.equals(owner.getUuid()) || d.trusted.contains(so));
    }

    public static boolean valid(ServerPlayerEntity owner, Entity e) {
        if (!(e instanceof LivingEntity le)) return false;
        if (!le.isAlive() || le.isRemoved()) return false;
        if (le instanceof ArmorStandEntity) return false;
        if (le instanceof PlayerEntity pl && (pl.isSpectator() || pl.isCreative())) return false;
        return !isProtected(owner, le);
    }

    public static List<LivingEntity> nearby(ServerPlayerEntity owner, Vec3d center, double radius) {
        Box box = Box.of(center, radius * 2, radius * 2, radius * 2);
        List<LivingEntity> list = new ArrayList<>(Compat.world(owner).getEntitiesByClass(LivingEntity.class, box,
                e -> valid(owner, e) && e.getEntityPos().add(0, e.getHeight() * 0.5, 0).squaredDistanceTo(center) <= radius * radius));
        list.sort(Comparator.comparingDouble(e -> e.getEntityPos().squaredDistanceTo(center)));
        return list;
    }

    public static LivingEntity nearest(ServerPlayerEntity owner, Vec3d center, double radius) {
        List<LivingEntity> l = nearby(owner, center, radius);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Best valid target near the crosshair, falling back to the nearest one within 12 blocks. */
    public static LivingEntity aimed(ServerPlayerEntity p, double range) {
        Vec3d eye = p.getEyePos();
        Vec3d look = p.getRotationVector();
        LivingEntity best = null;
        double bestScore = -10;
        for (LivingEntity e : nearby(p, p.getEntityPos(), range)) {
            Vec3d to = e.getEyePos().subtract(eye);
            double d = to.length();
            if (d < 0.01) continue;
            double dot = to.multiply(1.0 / d).dotProduct(look);
            double score = dot - (d / range) * 0.25;
            if (dot > 0.6 && score > bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best != null ? best : nearest(p, p.getEntityPos(), Math.min(range, 12));
    }

    /** Point the player is looking at (block hit) or {@code dist} blocks ahead. */
    public static Vec3d focus(ServerPlayerEntity p, double dist) {
        Vec3d eye = p.getEyePos();
        Vec3d end = eye.add(p.getRotationVector().multiply(dist));
        HitResult h = Compat.world(p).raycast(new RaycastContext(eye, end,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        return h.getType() == HitResult.Type.MISS ? end : h.getPos();
    }
}
