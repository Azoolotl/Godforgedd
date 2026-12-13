package dev.azoolotl.godforged.ability;

import dev.azoolotl.godforged.data.GemData;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.entity.Targeting;
import dev.azoolotl.godforged.util.Compat;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.UUID;

/** VITALIS gem: Genesis Pulse (G), Last Bastion (H). Auto-resurrection lives in ModEvents. */
public final class VitalisAbilities {
    private VitalisAbilities() {}

    // ===================================================================== GENESIS PULSE

    public static boolean genesis(ServerPlayerEntity p) {
        ServerWorld w = Compat.world(p);
        p.heal(12f);
        for (StatusEffectInstance inst : new ArrayList<>(p.getStatusEffects())) {
            if (inst.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) {
                p.removeStatusEffect(inst.getEffectType()); // cleanse negatives
            }
        }
        GemData d = ModData.of(p);
        for (ServerPlayerEntity o : w.getPlayers()) {
            boolean ally = o == p || d.trusted.contains(o.getUuid());
            if (ally && o.getEntityPos().squaredDistanceTo(p.getEntityPos()) <= 144 && o.isAlive()) {
                o.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 200, 1, false, true, true));
                if (o != p) { // allies get their own blessing beam so it is clear who was covered
                    Fx.pillar(w, ParticleTypes.HAPPY_VILLAGER, o.getEntityPos(), 3, 0.5);
                    Fx.burst(w, ParticleTypes.END_ROD, o.getEntityPos().add(0, 1, 0), 14, 0.5, 0.05);
                }
            }
        }
        for (LivingEntity e : Targeting.nearby(p, p.getEntityPos(), 8)) {
            if (e.getType().isIn(EntityTypeTags.UNDEAD)) {
                Combat.magic(p, e, 14f);
                Fx.burst(w, ParticleTypes.FLAME, e.getEntityPos().add(0, e.getHeight() * 0.5, 0), 14, 0.4, 0.05); // holy fire
                Fx.burst(w, ParticleTypes.END_ROD, e.getEntityPos().add(0, e.getHeight() * 0.5, 0), 8, 0.4, 0.1);
            }
        }
        Vec3d base = p.getEntityPos();
        Wave.spawn(w, base.add(0, 0.3, 0), ParticleTypes.HAPPY_VILLAGER, 12, 10, 0);
        Wave.spawn(w, base.add(0, 0.3, 0), ParticleTypes.END_ROD, 8, 8, 2);
        Fx.pillar(w, ParticleTypes.END_ROD, base, 7, 0.45);                       // beam of life
        Fx.sphere(w, ParticleTypes.HAPPY_VILLAGER, base.add(0, 1, 0), 0.8, 40);
        Fx.burst(w, ParticleTypes.HEART, base.add(0, 1.6, 0), 10, 0.6, 0.0);
        Compat.sound(w, base, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.3f, 1.2f);
        Compat.sound(w, base, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0f, 1.5f);
        CameraFx.owner(p, 0.0f, 10, 0.05f);
        return true;
    }

    // ===================================================================== LAST BASTION

    public static boolean bastion(ServerPlayerEntity p) {
        Scheduler.add(p.getUuid(), new Bastion(p.getUuid()), false);
        return true;
    }

    private static final class Bastion extends PlayerTask {
        private static final int DURATION = 160; // 8 seconds
        private boolean finished;

        Bastion(UUID id) {
            super(id);
        }

        @Override
        protected boolean step(ServerPlayerEntity p, int t) {
            ServerWorld w = Compat.world(p);
            if (t == 0) {
                Flags.of(id).bastion = true; // damage -> healing handled in ModEvents (guarded vs recursion)
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, DURATION, 1, false, true, true));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, DURATION, 2, false, true, true));
                Compat.sound(w, p.getEntityPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.5f, 0.8f);
                Wave.spawn(w, p.getEntityPos().add(0, 0.2, 0), ParticleTypes.END_ROD, 5, 6, 0);
                Fx.sphere(w, ParticleTypes.END_ROD, p.getEntityPos().add(0, 1, 0), 1.6, 50); // shield dome forms
            }
            // living shield: a ring of light orbiting at chest height, tilting as it turns
            Vec3d c = p.getEntityPos().add(0, 1.0, 0);
            Fx.helix(w, ParticleTypes.END_ROD, c, new Vec3d(Math.sin(t * 0.05), 1, Math.cos(t * 0.05)), 1.3, t, 4);
            if (t % 10 == 0) Wave.spawn(w, p.getEntityPos().add(0, 0.2, 0), ParticleTypes.HAPPY_VILLAGER, 2.2, 5, 0);
            if (t >= DURATION) {
                finished = true;
                return true;
            }
            return false;
        }

        @Override
        protected void cleanup(ServerPlayerEntity p) {
            Flags.of(id).bastion = false;
            if (p != null && finished && p.isAlive()) {
                ServerWorld w = Compat.world(p);
                p.heal(10f); // restore health at the end
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 1, false, true, true));
                Wave.spawn(w, p.getEntityPos().add(0, 0.3, 0), ParticleTypes.HAPPY_VILLAGER, 6, 7, 0);
                Fx.burst(w, ParticleTypes.END_ROD, p.getEntityPos().add(0, 1, 0), 30, 0.6, 0.15);
                Compat.sound(w, p.getEntityPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.2f, 1.4f);
            }
        }
    }
}
