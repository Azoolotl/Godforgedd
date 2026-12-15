package dev.azoolotl.godforged.event;

import dev.azoolotl.godforged.ability.Flags;
import dev.azoolotl.godforged.ability.ChronosAbilities;
import dev.azoolotl.godforged.ability.Scheduler;
import dev.azoolotl.godforged.ability.TempestAbilities;
import dev.azoolotl.godforged.ability.TimeSlow;
import dev.azoolotl.godforged.data.GemData;
import dev.azoolotl.godforged.data.ModData;
import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.entity.boss.Encounter;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.GemFx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.entity.Summons;
import dev.azoolotl.godforged.gem.Gem;
import dev.azoolotl.godforged.gem.Gems;
import dev.azoolotl.godforged.gem.VitalisGem;
import dev.azoolotl.godforged.network.ServerNetworking;
import dev.azoolotl.godforged.util.Compat;
import dev.azoolotl.godforged.util.Msg;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;

import java.util.List;

/** Every event hook in one place; each is registered exactly once from GodForged#onInitialize. */
public final class ModEvents {
    private static final int RESURRECT_COOLDOWN_TICKS = 6000; // 5 minutes
    private static final int RESURRECT_INVULN_TICKS = 100;    // 5 seconds

    private ModEvents() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ModEvents::tick);
        // Tempest passive: critical hits have a 20 % chance to call lightning (server side only)
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity sp && entity instanceof LivingEntity target) TempestAbilities.onAttack(sp, target);
            return ActionResult.PASS;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(ModEvents::allowDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(ModEvents::afterDamage);
        ServerLivingEntityEvents.ALLOW_DEATH.register(ModEvents::allowDeath);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity p) Scheduler.cancelFor(Compat.server(p), p.getUuid());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            Gems.reissue(newPlayer);
            ServerNetworking.syncAll(newPlayer);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerNetworking.syncAll(handler.player);
            Encounter.onJoin(handler.player); // a player who logged out inside an arena that no longer exists is brought home
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Scheduler.cancelFor(server, handler.player.getUuid()); // restores gravity, releases captured targets, ...
            Flags.clear(handler.player.getUuid());
            ChronosAbilities.forget(handler.player.getUuid());
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> Summons.track(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> Summons.untrack(entity));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
                Scheduler.cancelFor(destination.getServer(), player.getUuid()));
        ServerLifecycleEvents.SERVER_STARTED.register(Encounter::recover);   // sweeps an arena left by a crash
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Encounter.shutdown(server);                                      // return players, remove the arena
            Scheduler.cancelAll(server);
        });
    }

    // ------------------------------------------------------------------ tick + passives

    private static void tick(MinecraftServer server) {
        Flags.tick++;
        Scheduler.tick(server);
        Summons.tick(server);
        Encounter.tick(server);
        if (Flags.tick % 4 == 0) ChronosAbilities.record(server);
        if (Flags.tick % 40 == 0) TimeSlow.cleanup();
        if (Flags.tick % 20 == 0) passives(server);
    }

    private static void passives(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            GemData d = ModData.of(p);
            boolean hasVitalis = d.owned.contains("vitalis") && Gems.carries(p, "vitalis");
            if (!hasVitalis) VitalisGem.removeHealthBoost(p); // permanent boost ends when the gem does
            if (d.owned.isEmpty()) continue;
            for (Gem g : Gems.ALL.values()) {
                if (d.owned.contains(g.id) && Gems.carries(p, g.id)) g.passive(p, Flags.tick);
            }
            if (Flags.tick % 40 == 0) { // subtle idle aura around whoever is holding a gem
                Gem held = Gems.of(p.getMainHandStack());
                if (held != null && d.owned.contains(held.id)) GemFx.idleAura(p, held);
            }
        }
    }

    // ------------------------------------------------------------------ damage filter

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        // Dominion summons never hurt their owner / trusted allies / sibling summons
        if (source.getAttacker() != null && Summons.protects(source.getAttacker(), entity)) return false;
        if (source.getSource() != null && Summons.protects(source.getSource(), entity)) return false;

        if (entity instanceof ServerPlayerEntity p) {
            if (Flags.untouchable(p.getUuid())) return false; // Ascension / Pursuit / Cataclysm / resurrection
            if (source.isOf(DamageTypes.FALL) && Flags.noFall(p.getUuid())) return false;
            if (isGodforgedImmune(source) && Gems.carries(p, "godforged") && ModData.of(p).owned.contains("godforged")) {
                return false; // GODFORGED passive: fire, wither and fall immunity
            }
        }
        return true;
    }

    private static boolean isGodforgedImmune(DamageSource s) {
        return s.isOf(DamageTypes.FALL) || s.isOf(DamageTypes.IN_FIRE) || s.isOf(DamageTypes.ON_FIRE)
                || s.isOf(DamageTypes.LAVA) || s.isOf(DamageTypes.HOT_FLOOR) || s.isOf(DamageTypes.WITHER);
    }

    /** Last Bastion: heal a share of every hit. heal() fires no damage event, and a guard flag blocks re-entry. */
    private static void afterDamage(LivingEntity entity, DamageSource source, float baseDamage, float damageTaken, boolean blocked) {
        if (damageTaken <= 0 || !(entity instanceof ServerPlayerEntity p)) return;
        Flags.F f = Flags.of(p.getUuid());
        if (!f.bastion || f.healing) return;
        f.healing = true;
        try {
            p.heal(damageTaken * 0.5f);
        } finally {
            f.healing = false;
        }
    }

    // ------------------------------------------------------------------ death handling

    private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        GemData d = ModData.of(p);
        boolean unrevivable = source.isOf(DamageTypes.GENERIC_KILL) || source.isOf(DamageTypes.OUT_OF_WORLD);
        long now = Compat.server(p).getOverworld().getTime();

        if (!unrevivable && d.owned.contains("vitalis") && Gems.carries(p, "vitalis") && d.resurrectReadyAt <= now) {
            resurrect(p, d, now);
            return false; // death cancelled; fires at most once per recharge cycle
        }
        // Gems are bound to their owner: they never drop, and are re-issued on respawn.
        Gems.stripAll(p);
        return true;
    }

    private static void resurrect(ServerPlayerEntity p, GemData d, long now) {
        d.resurrectReadyAt = now + RESURRECT_COOLDOWN_TICKS;
        ServerNetworking.syncCooldown(p, "vitalis:res", d.resurrectReadyAt);
        p.clearStatusEffects(); // cleanses wither / poison that would instantly kill again
        VitalisGem.ensureHealthBoost(p); // permanent boost back before health is computed
        p.setFireTicks(0);
        p.setHealth(Math.max(10.0f, p.getMaxHealth() * 0.6f));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 2, false, true, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 2, false, true, true));
        Flags.F f = Flags.of(p.getUuid());
        f.untouchableUntil = Flags.tick + RESURRECT_INVULN_TICKS; // ~5 s of invulnerability
        f.noFallUntil = Flags.tick + RESURRECT_INVULN_TICKS + 40;
        Compat.resetFall(p);
        var w = Compat.world(p);
        Fx.burst(w, ParticleTypes.TOTEM_OF_UNDYING, p.getPos().add(0, 1, 0), 60, 0.6, 0.5);
        Fx.pillar(w, ParticleTypes.END_ROD, p.getPos(), 8, 0.4);
        Wave.spawn(w, p.getPos().add(0, 0.3, 0), ParticleTypes.HAPPY_VILLAGER, 9, 9, 0);
        Wave.spawn(w, p.getPos().add(0, 0.3, 0), ParticleTypes.END_ROD, 6, 7, 2);
        CameraFx.shake(w, p.getPos(), 24, 0.6f, 8, 0.05f);
        Compat.sound(w, p.getPos(), SoundEvents.ITEM_TOTEM_USE, 1.5f, 1.0f);
        Msg.chat(p, "Vitalis pulls you back from death. Recharging for 5 minutes.");
    }
}
