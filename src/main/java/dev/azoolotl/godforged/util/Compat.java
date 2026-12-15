package dev.azoolotl.godforged.util;

import dev.azoolotl.godforged.effect.Vfx;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;

/**
 * Every Minecraft API call that has changed names between 1.21.x releases lives here, so a
 * mapping difference is a one-line fix instead of a project-wide search.
 */
public final class Compat {
    private Compat() {}

    public static ServerWorld world(Entity e) {
        return (ServerWorld) e.getEntityWorld();
    }

    public static MinecraftServer server(Entity e) {
        return world(e).getServer();
    }

    /** Permission check for admin commands (op level 2). */
    public static boolean isAdmin(ServerCommandSource source) {
        return source.hasPermissionLevel(2);
    }

    public static void teleport(Entity e, double x, double y, double z) {
        if (e instanceof ServerPlayerEntity p) {
            p.networkHandler.requestTeleport(x, y, z, p.getYaw(), p.getPitch());
        } else {
            e.requestTeleport(x, y, z);
        }
    }

    public static void teleportFacing(ServerPlayerEntity p, double x, double y, double z, float yaw, float pitch) {
        p.networkHandler.requestTeleport(x, y, z, yaw, pitch);
    }

    public static void resetFall(Entity e) {
        e.fallDistance = 0;
    }

    /** Applies a velocity server-side and makes sure clients (and the player itself) receive it. */
    public static void launch(Entity e, Vec3d v) {
        e.setVelocity(v);
        e.velocityModified = true;
        resetFall(e);
        if (e instanceof ServerPlayerEntity p) {
            p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
        }
    }

    public static boolean damage(ServerPlayerEntity owner, LivingEntity target, float amount, boolean magic) {
        ServerWorld w = world(target);
        DamageSource src = magic
                ? w.getDamageSources().indirectMagic(owner, owner)
                : w.getDamageSources().playerAttack(owner);
        target.timeUntilRegen = 0;
        return target.damage(w, src, amount);
    }

    public static void particles(ServerWorld w, ParticleEffect p, Vec3d at, int count,
                                 double dx, double dy, double dz, double speed) {
        Vfx.burst(w, p, at, count, dx, dy, dz, speed); // one compact packet; client expands it per quality setting
    }

    public static void sound(ServerWorld w, Vec3d at, SoundEvent s, float volume, float pitch) {
        w.playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, volume, pitch);
    }

    public static void sound(ServerWorld w, Vec3d at, RegistryEntry<SoundEvent> s, float volume, float pitch) {
        w.playSound(null, at.x, at.y, at.z, s.value(), SoundCategory.PLAYERS, volume, pitch);
    }

    /** Visual + sound only lightning: no damage, no fire. */
    public static void lightning(ServerWorld w, Vec3d at) {
        LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, w);
        bolt.setPosition(at);
        bolt.setCosmetic(true);
        w.spawnEntity(bolt);
    }

    public static void ignite(Entity e, int seconds) {
        e.setOnFireFor(seconds);
    }

    public static void setBase(LivingEntity e, RegistryEntry<EntityAttribute> attribute, double value) {
        EntityAttributeInstance inst = e.getAttributeInstance(attribute);
        if (inst != null) inst.setBaseValue(value);
    }

    // ---- brain helpers (Piglin Brute / Warden are brain-driven, not goal-driven) ----

    public static LivingEntity attackTarget(MobEntity m) {
        return m.getBrain().getOptionalRegisteredMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
    }

    public static void setAttackTarget(MobEntity m, LivingEntity t) {
        m.getBrain().remember(MemoryModuleType.ATTACK_TARGET, t);
    }

    public static void clearAttackTarget(MobEntity m) {
        m.getBrain().forget(MemoryModuleType.ATTACK_TARGET);
        m.setTarget(null);
    }
}
