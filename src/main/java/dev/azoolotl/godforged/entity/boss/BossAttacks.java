package dev.azoolotl.godforged.entity.boss;

import dev.azoolotl.godforged.effect.CameraFx;
import dev.azoolotl.godforged.effect.Fx;
import dev.azoolotl.godforged.effect.Wave;
import dev.azoolotl.godforged.util.Compat;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Forgemaster's thirteen attacks. Every attack has a telegraph (a ground marker, a closing ring, a beam or a
 * charge-up), a hit-test that matches what was shown, and an exit window. Damage numbers are base values that
 * are scaled by Config.bossDamage and the player count through ForgemasterEntity#d.
 */
public final class BossAttacks {
    private BossAttacks() {}

    public static List<BossAttack> create() {
        return List.of(new Basic(), new Pulse(), new Orbs(), new Seal(), new Protection(), new Fracture(), new Echoes(),
                new Collapse(), new Core(), new Sixfold(), new Reforging(), new Judgment(), new Final());
    }

    // ------------------------------------------------------------------ shared helpers

    private static final ParticleEffect[] GEM_FX = {ParticleTypes.WAX_ON, ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME,
            ParticleTypes.HAPPY_VILLAGER, ParticleTypes.WITCH, ParticleTypes.LAVA};

    private static double hd(Entity e, Vec3d p) {
        return Math.hypot(e.getX() - p.x, e.getZ() - p.z);
    }

    private static Vec3d ground(ForgemasterEntity b, double x, double z) {
        Vec3d c = b.center();
        double dx = x - c.x, dz = z - c.z;
        double h = Math.hypot(dx, dz), max = b.radius() - 3.0;
        if (h > max) {
            dx *= max / h;
            dz *= max / h;
        }
        return new Vec3d(c.x + dx, b.floorY(), c.z + dz);
    }

    private static void knock(Entity e, Vec3d from, double h, double v) {
        double dx = e.getX() - from.x, dz = e.getZ() - from.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-3) {
            dx = 1;
            dz = 0;
            len = 1;
        }
        Compat.launch(e, new Vec3d(dx / len * h, v, dz / len * h));
    }

    private static double nearest(ForgemasterEntity b) {
        double best = 1e9;
        for (ServerPlayerEntity p : b.players()) best = Math.min(best, p.distanceTo(b));
        return best;
    }

    private static Vec3d floorOrigin(ForgemasterEntity b) {
        return new Vec3d(b.getX(), b.floorY() + 0.15, b.getZ());
    }

    // ================================================================== PHASE I

    /** Close-range swing with a drawn crescent as the telegraph. */
    private static final class Basic extends BossAttack {
        private Vec3d aim = new Vec3d(0, 0, 1);

        Basic() {
            super(BASIC, "Forge Strike", 1, 3, 8, 30, 14);
        }

        @Override
        public int weight(ForgemasterEntity b) {
            return nearest(b) <= 6.5 ? 10 : 0;
        }

        @Override
        public void begin(ForgemasterEntity b) {
            ServerPlayerEntity t = b.target();
            Vec3d d = t == null ? new Vec3d(0, 0, 1) : new Vec3d(t.getX() - b.getX(), 0, t.getZ() - b.getZ());
            aim = d.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 1) : d.normalize();
            b.faceTarget();
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            Vec3d core = b.corePos();
            if (t == 3) Fx.slash(w, ParticleTypes.WAX_ON, core.add(aim.multiply(2.2)).add(0, -0.4, 0), aim, 4.6, 16); // where the swing will land
            if (t == 12) {
                for (ServerPlayerEntity p : b.players()) {
                    Vec3d to = new Vec3d(p.getX() - b.getX(), 0, p.getZ() - b.getZ());
                    double dist = to.length();
                    if (dist > 5.2 || Math.abs(p.getY() - b.getY()) > 4 || (dist > 0.01 && to.normalize().dotProduct(aim) < 0.2)) continue;
                    b.hurt(p, b.d(12), false);
                    knock(p, b.getPos(), 1.5, 0.5);
                }
                Fx.slash(w, ParticleTypes.END_ROD, core.add(aim.multiply(2.4)), aim, 4.6, 20);
                Fx.burst(w, ParticleTypes.CRIT, core.add(aim.multiply(3)), 24, 0.8, 0.2);
                Compat.sound(w, b.getPos(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.6f, 0.6f);
                Compat.sound(w, b.getPos(), SoundEvents.ITEM_MACE_SMASH_GROUND, 1.0f, 0.8f);
            }
            return t >= 20;
        }
    }

    /** Expanding ring: the ring that is drawn is exactly the ring that hurts. Jump over it. */
    private static final class Pulse extends BossAttack {
        private Vec3d origin = Vec3d.ZERO;
        private final Set<UUID> hit = new HashSet<>();

        Pulse() {
            super(PULSE, "Forge Pulse", 1, 3, 5, 200, 22);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            origin = floorOrigin(b);
            hit.clear();
            b.say("Forge Pulse - jump the wave!");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t < 30) {
                if (t % 3 == 0) {
                    Fx.ring(w, ParticleTypes.WAX_ON, origin, 18, 60);                        // the edge it will reach
                    Fx.ring(w, ParticleTypes.END_ROD, origin, 1 + 17.0 * t / 30.0, 24);      // charging
                }
                if (t % 10 == 0) CameraFx.shake(w, b.getPos(), 40, 0.15f + 0.01f * t, 8, 0f);
            } else if (t == 30) {
                Wave.spawn(w, origin, ParticleTypes.END_ROD, 18, 20, 0);
                Wave.spawn(w, origin, ParticleTypes.WAX_ON, 18, 20, 1);
                Compat.sound(w, b.getPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, 2.0f, 0.5f);
                Compat.sound(w, b.getPos(), SoundEvents.BLOCK_ANVIL_LAND, 2.0f, 0.5f);
                CameraFx.shake(w, b.getPos(), 40, 0.8f, 10, -0.03f);
            }
            if (t >= 30 && t < 50) {
                double r = 18.0 * (t - 29) / 20.0;
                for (ServerPlayerEntity p : b.players()) {
                    if (hit.contains(p.getUuid())) continue;
                    double h = hd(p, origin);
                    if (Math.abs(h - r) <= 1.4 && p.getY() - b.floorY() < 1.5 && p.getY() > b.floorY() - 1) {
                        hit.add(p.getUuid());
                        b.hurt(p, b.d(10), false);
                        knock(p, origin, 1.6, 0.5);
                    }
                }
            }
            return t >= 52;
        }
    }

    /** Homing orbs with a distinct colour and impact per gem. */
    private static final class Orbs extends BossAttack {
        private static final class Orb {
            Vec3d pos, vel = Vec3d.ZERO;
            UUID target;
            int life = 110, style;
            boolean dead;
        }

        private final List<Orb> orbs = new ArrayList<>();

        Orbs() {
            super(ORBS, "Prismatic Orbs", 1, 3, 4, 240, 22);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            orbs.clear();
            int n = Math.min(8, 4 + Math.max(0, b.players().size() - 1));
            for (int i = 0; i < n; i++) {
                Orb o = new Orb();
                o.style = i % 6;
                o.pos = b.corePos();
                o.target = b.players().isEmpty() ? null : b.players().get(i % b.players().size()).getUuid();
                orbs.add(o);
            }
            b.say("Prismatic Orbs!");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            int n = orbs.size();
            if (t < 24) { // orbs materialize and orbit the core
                for (int i = 0; i < n; i++) {
                    Orb o = orbs.get(i);
                    double a = t * 0.22 + i * 2 * Math.PI / n;
                    double r = 1.2 + 2.0 * t / 24.0;
                    o.pos = b.corePos().add(Math.cos(a) * r, Math.sin(a * 0.7) * 0.8, Math.sin(a) * r);
                    Compat.particles(w, GEM_FX[o.style], o.pos, 2, 0.08, 0.08, 0.08, 0.01);
                    Compat.particles(w, ParticleTypes.END_ROD, o.pos, 1, 0.02, 0.02, 0.02, 0);
                }
                if (t == 12) Compat.sound(w, b.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 2.0f, 0.7f);
                return false;
            }
            if (t == 24) Compat.sound(w, b.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 2.0f, 0.6f);
            double speed = b.getPhase() == 1 ? 0.45 : b.getPhase() == 2 ? 0.55 : 0.65;
            int alive = 0;
            for (int i = 0; i < n; i++) {
                Orb o = orbs.get(i);
                if (o.dead) continue;
                ServerPlayerEntity tp = null;
                for (ServerPlayerEntity p : b.players()) if (p.getUuid().equals(o.target)) tp = p;
                if (tp == null && !b.players().isEmpty()) { // the target died or left: pick another
                    tp = b.players().get(i % b.players().size());
                    o.target = tp.getUuid();
                }
                if (tp == null || --o.life <= 0) {
                    o.dead = true;
                    Fx.burst(w, GEM_FX[o.style], o.pos, 10, 0.3, 0.05);
                    continue;
                }
                alive++;
                Vec3d aim = tp.getPos().add(0, 1.0, 0);
                o.vel = o.vel.lerp(aim.subtract(o.pos).normalize().multiply(speed), 0.10);
                o.pos = o.pos.add(o.vel);
                Compat.particles(w, GEM_FX[o.style], o.pos, 3, 0.1, 0.1, 0.1, 0.01);
                Compat.particles(w, ParticleTypes.END_ROD, o.pos, 1, 0.02, 0.02, 0.02, 0);
                if (o.pos.distanceTo(aim) < 1.3) {
                    o.dead = true;
                    b.hurt(tp, b.d(8), true);
                    knock(tp, o.pos, 0.9, 0.35);
                    Fx.burst(w, GEM_FX[o.style], o.pos, 24, 0.5, 0.15);
                    Fx.burst(w, ParticleTypes.EXPLOSION, o.pos, 1, 0, 0);
                    Wave.spawn(w, o.pos, GEM_FX[o.style], 2.5, 4, 0);
                    Compat.sound(w, o.pos, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1.2f, 0.7f + 0.15f * o.style);
                }
            }
            return alive == 0 || t >= 170;
        }

        @Override
        public void end(ForgemasterEntity b) {
            orbs.clear();
        }
    }

    /** Marked circles of heavy, floaty movement that disappear on their own. */
    private static final class Seal extends BossAttack {
        Seal() {
            super(SEAL, "Gravity Seal", 1, 2, 3, 360, 20);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            b.say("Gravity Seal - leave the marked ground!");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            if (t == 6) {
                ThreadLocalRandom r = ThreadLocalRandom.current();
                int count = 0;
                for (ServerPlayerEntity p : b.players()) {
                    if (count++ >= 4) break;
                    b.addZone(ForgemasterEntity.Zone.GRAVITY, ground(b, p.getX() + r.nextDouble(-2, 2), p.getZ() + r.nextDouble(-2, 2)), 4.2, 30, 120, 0, 0);
                }
                Compat.sound(b.world(), b.getPos(), SoundEvents.BLOCK_END_PORTAL_SPAWN, 1.6f, 0.7f);
            }
            return t >= 24;
        }
    }

    /** A damage-reduction barrier that lasts 6 seconds and then needs a long cooldown. */
    private static final class Protection extends BossAttack {
        Protection() {
            super(PROTECTION, "Ancient Protection", 1, 2, 2, 700, 20);
        }

        @Override
        public int weight(ForgemasterEntity b) {
            return b.healthFraction() > 0.95f ? 0 : 3;
        }

        @Override
        public void begin(ForgemasterEntity b) {
            b.protect(120);
            b.say("Ancient Protection - the barrier fades in 6 seconds.");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t == 1) {
                Compat.sound(w, b.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 2.0f, 1.2f);
                Fx.implosion(w, ParticleTypes.END_ROD, b.corePos(), 4, 40, 8);
                Wave.spawn(w, floorOrigin(b), ParticleTypes.WAX_ON, 6, 8, 0);
            }
            return t >= 24;
        }
    }

    // ================================================================== PHASE II

    /** Unstable zones that distort the arena; every zone warns with a closing ring first. */
    private static final class Fracture extends BossAttack {
        Fracture() {
            super(FRACTURE, "Reality Fracture", 2, 3, 4, 320, 24);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            b.say("Reality Fracture - stay out of the unstable ground!");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            if (t == 6) {
                ThreadLocalRandom r = ThreadLocalRandom.current();
                int n = 0;
                for (ServerPlayerEntity p : b.players()) {
                    if (n++ >= 5) break;
                    b.addZone(ForgemasterEntity.Zone.FRACTURE, ground(b, p.getX(), p.getZ()), 3.8, 40, 100, 0, 0);
                }
                for (int i = 0; i < 2; i++) {
                    double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * (b.radius() - 8);
                    b.addZone(ForgemasterEntity.Zone.FRACTURE, ground(b, b.center().x + Math.cos(a) * d, b.center().z + Math.sin(a) * d), 3.8, 40, 100, 0, 0);
                }
                Compat.sound(b.world(), b.getPos(), SoundEvents.ENTITY_ENDERMAN_STARE, 1.6f, 0.5f);
                CameraFx.shake(b.world(), b.getPos(), 40, 0.4f, 8, 0f);
            }
            return t >= 28;
        }
    }

    /** Weaker, original echoes of the six gems (not the player abilities). One kind per cast, never twice in a row. */
    private static final class Echoes extends BossAttack {
        private int kind, lastKind = -1;
        private Vec3d well = Vec3d.ZERO, beamDir = new Vec3d(0, 0, 1);
        private boolean beamHit;

        Echoes() {
            super(ECHOES, "Gem Echoes", 2, 3, 5, 150, 24);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            do kind = r.nextInt(6); while (kind == lastKind);
            lastKind = kind;
            beamHit = false;
            ServerPlayerEntity t = b.target();
            if (t != null) {
                well = ground(b, t.getX(), t.getZ());
                Vec3d d = new Vec3d(t.getX() - b.getX(), 0, t.getZ() - b.getZ());
                beamDir = d.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 1) : d.normalize();
            }
            b.faceTarget();
            b.say(new String[]{"Echo of Crimson - fire from below!", "Echo of Azure Void - a gravity well!", "Echo of Vitalis - it mends itself!",
                    "Echo of Dominion - minions!", "Echo of Cataclysm - falling blasts!", "Echo of the Godforged - divine beam!"}[kind]);
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            ThreadLocalRandom r = ThreadLocalRandom.current();
            switch (kind) {
                case 0 -> { // CRIMSON: fire erupts under each player after a warning
                    if (t == 8) {
                        int n = 0;
                        for (ServerPlayerEntity p : b.players()) if (n++ < 4) b.addZone(ForgemasterEntity.Zone.BLAST, ground(b, p.getX(), p.getZ()), 3.2, 30, 1, 10f, 1);
                        Compat.sound(w, b.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 2.0f, 0.5f);
                    }
                    return t >= 14;
                }
                case 1 -> { // AZURE VOID: gravity well that pulls, then bursts
                    if (t < 30 && t % 3 == 0) {
                        Fx.ring(w, ParticleTypes.SOUL_FIRE_FLAME, well.add(0, 0.2, 0), 1 + 8.0 * (1 - t / 30.0), 24);
                        Fx.implosion(w, ParticleTypes.PORTAL, well.add(0, 1, 0), 8, 18, 8);
                    }
                    if (t >= 30 && t < 70) {
                        for (ServerPlayerEntity p : b.players()) {
                            double h = hd(p, well);
                            if (h > 10 || h < 0.5) continue;
                            Vec3d dir = new Vec3d(well.x - p.getX(), 0, well.z - p.getZ()).normalize();
                            Compat.launch(p, p.getVelocity().add(dir.multiply(0.09)));
                        }
                        if (t % 4 == 0) Fx.ring(w, ParticleTypes.REVERSE_PORTAL, well.add(0, 0.2, 0), 9, 36);
                    }
                    if (t == 70) {
                        for (ServerPlayerEntity p : b.players()) {
                            if (hd(p, well) <= 6) {
                                b.hurt(p, b.d(8), true);
                                knock(p, well, 1.6, 0.9);
                            }
                        }
                        Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, well.add(0, 1, 0), 1, 0, 0);
                        Wave.spawn(w, well.add(0, 0.2, 0), ParticleTypes.SOUL_FIRE_FLAME, 8, 7, 0);
                        Compat.sound(w, well, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.6f, 0.6f);
                        CameraFx.shake(w, well, 36, 0.7f, 8, 0f);
                    }
                    return t >= 72;
                }
                case 2 -> { // VITALIS: heals itself a little (3 times per fight at most) and braces
                    if (t < 20 && t % 4 == 0) {
                        Fx.pillar(w, ParticleTypes.HAPPY_VILLAGER, b.getPos(), 6, 0.6);
                        Fx.ring(w, ParticleTypes.HAPPY_VILLAGER, floorOrigin(b), 4 + t * 0.2, 20);
                    }
                    if (t == 20) {
                        if (b.vitalisHeals < 3) {
                            b.vitalisHeals++;
                            b.heal(b.getMaxHealth() * 0.015f);
                            Fx.burst(w, ParticleTypes.HEART, b.corePos(), 14, 1.0, 0.05);
                        }
                        b.protect(60);
                        Compat.sound(w, b.getPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, 2.0f, 0.6f);
                    }
                    return t >= 30;
                }
                case 3 -> { // DOMINION: a few short-lived vexes that share the boss's target
                    if (t == 0) {
                        int alive = 0;
                        for (UUID u : new ArrayList<>(b.encounter().minions)) {
                            Entity e = w.getEntity(u);
                            if (e != null && e.isAlive()) alive++;
                            else b.encounter().minions.remove(u);
                        }
                        for (int i = 0; i < 3 && alive < 6; i++, alive++) {
                            VexEntity vex = new VexEntity(EntityType.VEX, w);
                            double a = r.nextDouble() * Math.PI * 2;
                            vex.setPosition(b.getX() + Math.cos(a) * 3, b.getY() + 2, b.getZ() + Math.sin(a) * 3);
                            vex.setOwner(b);
                            vex.setLifeTicks(300);
                            vex.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                            w.spawnEntity(vex);
                            b.encounter().minions.add(vex.getUuid());
                            Fx.burst(w, ParticleTypes.WITCH, vex.getPos(), 20, 0.5, 0.1);
                        }
                        if (b.target() != null) b.setTarget(b.target());
                        Compat.sound(w, b.getPos(), SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 2.0f, 0.7f);
                    }
                    return t >= 20;
                }
                case 4 -> { // CATACLYSM: five warned blasts around the players
                    if (t < 30 && t % 6 == 0 && !b.players().isEmpty()) {
                        ServerPlayerEntity p = b.players().get(r.nextInt(b.players().size()));
                        b.addZone(ForgemasterEntity.Zone.BLAST, ground(b, p.getX() + r.nextDouble(-4, 4), p.getZ() + r.nextDouble(-4, 4)), 4.0, 30, 1, 14f, 5);
                        Compat.sound(w, b.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.4f, 0.5f);
                    }
                    return t >= 36;
                }
                default -> { // GODFORGED: a long, thin beam; the lane is drawn before it fires
                    Vec3d core = b.corePos();
                    double len = b.radius() + 4;
                    if (t < 34 && t % 3 == 0) {
                        Fx.line(w, ParticleTypes.WAX_ON, core, core.add(beamDir.multiply(len)), 1.0);
                        Vec3d side = new Vec3d(-beamDir.z, 0, beamDir.x).multiply(1.8);
                        Fx.line(w, ParticleTypes.END_ROD, core.add(side), core.add(beamDir.multiply(len)).add(side), 1.6);
                        Fx.line(w, ParticleTypes.END_ROD, core.subtract(side), core.add(beamDir.multiply(len)).subtract(side), 1.6);
                    }
                    if (t == 34) Compat.sound(w, b.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 3.0f, 1.6f);
                    if (t >= 34 && t < 42) {
                        Fx.line(w, ParticleTypes.END_ROD, core, core.add(beamDir.multiply(len)), 0.45);
                        Fx.line(w, ParticleTypes.FLAME, core, core.add(beamDir.multiply(len)), 1.0);
                        if (!beamHit) {
                            beamHit = true;
                            for (ServerPlayerEntity p : b.players()) {
                                Vec3d v = new Vec3d(p.getX() - b.getX(), 0, p.getZ() - b.getZ());
                                double proj = v.dotProduct(beamDir);
                                if (proj < 0 || proj > len) continue;
                                Vec3d lateral = v.subtract(beamDir.multiply(proj));
                                if (lateral.length() <= 1.8 && Math.abs(p.getY() - b.getY()) < 5) {
                                    b.hurt(p, b.d(16), true);
                                    knock(p, p.getPos().subtract(lateral.normalize().multiply(0.5)), 1.8, 0.6);
                                }
                            }
                            CameraFx.shake(w, b.getPos(), 40, 0.8f, 8, 0f);
                        }
                    }
                    return t >= 44;
                }
            }
        }
    }

    /** Pulls everything toward the centre, then releases a jumpable shockwave. Leaves the core exposed. */
    private static final class Collapse extends BossAttack {
        private Vec3d origin = Vec3d.ZERO;
        private final Set<UUID> hit = new HashSet<>();
        private boolean completed;

        Collapse() {
            super(COLLAPSE, "Celestial Collapse", 2, 3, 3, 560, 24);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            origin = floorOrigin(b);
            hit.clear();
            completed = false;
            b.say("Celestial Collapse - resist the pull, then jump the wave!");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t < 50) {
                for (ServerPlayerEntity p : b.players()) {
                    double h = hd(p, origin);
                    if (h > 22 || h < 1.0) continue;
                    Vec3d dir = new Vec3d(origin.x - p.getX(), 0, origin.z - p.getZ()).normalize();
                    Compat.launch(p, p.getVelocity().add(dir.multiply(0.03 + 0.05 * t / 50.0)));
                }
                if (t % 3 == 0) {
                    Fx.implosion(w, ParticleTypes.PORTAL, b.corePos(), 12, 34, 10);
                    Fx.ring(w, ParticleTypes.REVERSE_PORTAL, origin, 2 + 18.0 * (1 - t / 50.0), 40);
                }
                if (t % 8 == 0) CameraFx.shake(w, b.getPos(), 40, 0.15f + 0.4f * t / 50f, 10, 0f);
            } else if (t == 50) {
                Wave.spawn(w, origin, ParticleTypes.END_ROD, 20, 12, 0);
                Wave.spawn(w, origin, ParticleTypes.WITCH, 20, 12, 1);
                Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, b.corePos(), 1, 0, 0);
                Compat.sound(w, b.getPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, 3.0f, 0.5f);
                CameraFx.shake(w, b.getPos(), 48, 1.2f, 12, -0.05f);
            }
            if (t >= 50 && t < 62) {
                double r = 20.0 * (t - 49) / 12.0;
                for (ServerPlayerEntity p : b.players()) {
                    if (hit.contains(p.getUuid())) continue;
                    if (Math.abs(hd(p, origin) - r) <= 1.9 && p.getY() - b.floorY() < 1.7) {
                        hit.add(p.getUuid());
                        b.hurt(p, b.d(18), true);
                        knock(p, origin, 2.2, 0.8);
                    }
                }
            }
            if (t >= 64) {
                completed = true;
                return true;
            }
            return false;
        }

        @Override
        public void end(ForgemasterEntity b) {
            if (completed) b.expose(80, false); // reward for surviving it
        }
    }

    /** The boss periodically exposes its core; damage is increased while the glow lasts. */
    private static final class Core extends BossAttack {
        Core() {
            super(CORE, "Unstable Core", 2, 2, 2, 900, 10);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            b.expose(100, false);
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t % 4 == 0) {
                Fx.pillar(w, ParticleTypes.END_ROD, b.corePos(), 7, 0.7);
                Fx.ring(w, ParticleTypes.WITCH, b.corePos(), 1.5 + (t % 20) * 0.1, 16);
            }
            return t >= 100;
        }
    }

    // ================================================================== PHASE III

    /** Six zones, one per gem, each with its own colour and effect, detonating in sequence. Safe: the middle and the gaps. */
    private static final class Sixfold extends BossAttack {
        Sixfold() {
            super(SIXFOLD, "Sixfold Cataclysm", 3, 3, 4, 500, 24);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            b.say("Sixfold Cataclysm - stand between the pillars or in the centre!");
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            if (t == 2) {
                Vec3d c = b.center();
                for (int k = 0; k < 6; k++) {
                    double a = Math.toRadians(30 + 60 * k);
                    b.addZone(ForgemasterEntity.Zone.BLAST, new Vec3d(c.x + Math.cos(a) * (b.radius() - 8), b.floorY(), c.z + Math.sin(a) * (b.radius() - 8)),
                            5.5, 60 + 8 * k, 1, 16f, k + 1);
                }
                Compat.sound(b.world(), b.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 3.0f, 0.6f);
                CameraFx.shake(b.world(), b.getPos(), 48, 0.5f, 10, 0f);
            }
            return t >= 2 + 60 + 8 * 6 + 12;
        }
    }

    /** Temporarily raises walls in two sectors (placed only into free air, removed again after 8 s). */
    private static final class Reforging extends BossAttack {
        private final int[] sectors = new int[2];

        Reforging() {
            super(REFORGING, "World Reforging", 3, 3, 3, 700, 20);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            sectors[0] = r.nextInt(6);
            do sectors[1] = r.nextInt(6); while (sectors[1] == sectors[0]);
            b.say("World Reforging - the floor will rise in the marked sectors!");
        }

        private Vec3d arc(ForgemasterEntity b, int sector, double deg, double radius) {
            double a = Math.toRadians(sector * 60 + deg);
            return new Vec3d(b.center().x + Math.cos(a) * radius, b.floorY() + 0.2, b.center().z + Math.sin(a) * radius);
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t < 50 && t % 4 == 0) { // marks: the exact arcs where walls will stand
                for (int s : sectors) {
                    for (double deg = -26; deg < 26; deg += 8) {
                        Fx.line(w, ParticleTypes.FLAME, arc(b, s, deg, 12), arc(b, s, deg + 8, 12), 1.0);
                        Fx.line(w, ParticleTypes.SOUL_FIRE_FLAME, arc(b, s, deg, 13), arc(b, s, deg + 8, 13), 1.0);
                    }
                }
            }
            if (t == 50) {
                int placed = 0;
                for (int s : sectors) {
                    for (double deg = -26; deg <= 26; deg += 2) {
                        for (int rr = 12; rr <= 13; rr++) {
                            Vec3d p = arc(b, s, deg, rr);
                            for (int h = 0; h < 5; h++) {
                                if (b.encounter().arena.placeTemp(w, BlockPos.ofFloored(p.x, b.floorY() + h, p.z), Blocks.AMETHYST_BLOCK.getDefaultState())) placed++;
                            }
                        }
                    }
                }
                b.scheduleTempRemoval(160);
                Compat.sound(w, b.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 3.0f, 0.5f);
                Compat.sound(w, b.getPos(), SoundEvents.BLOCK_ANVIL_PLACE, 2.0f, 0.6f);
                CameraFx.shake(w, b.getPos(), 48, 0.8f, 10, 0f);
            }
            return t >= 52;
        }
    }

    /** Marks every player, then four rounds of warned bursts at wherever they are standing: keep moving. */
    private static final class Judgment extends BossAttack {
        private final List<UUID> marked = new ArrayList<>();

        Judgment() {
            super(JUDGMENT, "Primordial Judgment", 3, 3, 4, 420, 24);
        }

        @Override
        public void begin(ForgemasterEntity b) {
            marked.clear();
            for (ServerPlayerEntity p : b.players()) if (marked.size() < 5) marked.add(p.getUuid());
            b.say("Primordial Judgment - you are marked. Keep moving!");
        }

        private ServerPlayerEntity find(ForgemasterEntity b, UUID u) {
            for (ServerPlayerEntity p : b.players()) if (p.getUuid().equals(u)) return p;
            return null;
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t < 20 && t % 4 == 0) {
                for (UUID u : marked) {
                    ServerPlayerEntity p = find(b, u);
                    if (p == null) continue;
                    Vec3d g = ground(b, p.getX(), p.getZ());
                    Fx.ring(w, ParticleTypes.WAX_ON, g.add(0, 0.15, 0), 1.6, 12);
                    Fx.pillar(w, ParticleTypes.END_ROD, g, 7, 1.0);
                }
                if (t == 0) Compat.sound(w, b.getPos(), SoundEvents.BLOCK_BELL_RESONATE, 2.0f, 0.6f);
            }
            for (int k = 0; k < 4; k++) {
                if (t == 20 + 18 * k) {
                    for (UUID u : marked) {
                        ServerPlayerEntity p = find(b, u);
                        if (p != null) b.addZone(ForgemasterEntity.Zone.BLAST, ground(b, p.getX(), p.getZ()), 3.6, 12, 1, 14f, 6);
                    }
                    Compat.sound(w, b.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.4f, 0.5f);
                }
            }
            return t >= 20 + 18 * 3 + 16;
        }
    }

    /** One-time finale below 15 %: take cover at a pillar or take huge damage, then the boss is exhausted. */
    private static final class Final extends BossAttack {
        Final() {
            super(FINAL, "Final Revelation", 3, 3, 100, 1_000_000, 170);
        }

        @Override
        public int weight(ForgemasterEntity b) {
            return b.healthFraction() <= 0.15f && !b.finalDone ? 100 : 0;
        }

        @Override
        public void begin(ForgemasterEntity b) {
            b.finalDone = true;
            b.protect(116);
            b.say("FINAL REVELATION - take cover beside a pillar!");
        }

        private Vec3d pillar(ForgemasterEntity b, int k) {
            int[] o = Arena.pillarOffset(b.radius(), k);
            return new Vec3d(b.center().x + o[0], b.floorY() + 0.15, b.center().z + o[1]);
        }

        @Override
        public boolean tick(ForgemasterEntity b, int t) {
            ServerWorld w = b.world();
            if (t < 110) {
                if (t % 4 == 0) {
                    for (int k = 0; k < 6; k++) { // the six shelters
                        Fx.ring(w, ParticleTypes.WAX_ON, pillar(b, k), 3.7, 24);
                        Fx.pillar(w, ParticleTypes.END_ROD, pillar(b, k), 4, 1.0);
                    }
                    Fx.implosion(w, ParticleTypes.END_ROD, b.corePos(), 12, 30, 12);
                    Fx.implosion(w, ParticleTypes.WAX_ON, b.corePos(), 9, 22, 10);
                }
                if (t % 10 == 0) CameraFx.shake(w, b.getPos(), 64, 0.2f + 0.6f * t / 110f, 12, 0f);
                if (t == 0) Compat.sound(w, b.getPos(), SoundEvents.ENTITY_WITHER_SPAWN, 3.0f, 0.5f);
                if (t == 60) Compat.sound(w, b.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 3.0f, 0.5f);
            } else if (t == 110) {
                for (ServerPlayerEntity p : b.players()) {
                    boolean safe = false;
                    for (int k = 0; k < 6 && !safe; k++) safe = hd(p, pillar(b, k)) <= 3.7;
                    if (safe) continue;
                    b.hurt(p, b.d(60), true);
                    knock(p, b.getPos(), 3.0, 1.2);
                }
                Vec3d o = floorOrigin(b);
                Wave.spawn(w, o, ParticleTypes.END_ROD, b.radius(), 18, 0);
                Wave.spawn(w, o, ParticleTypes.WAX_ON, b.radius(), 18, 2);
                Wave.spawn(w, o, ParticleTypes.WITCH, b.radius() * 0.8, 16, 4);
                Fx.burst(w, ParticleTypes.EXPLOSION_EMITTER, b.corePos(), 1, 0, 0);
                Fx.sphere(w, ParticleTypes.END_ROD, b.corePos(), 4.0, 140);
                Compat.sound(w, b.getPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, 3.0f, 0.4f);
                Compat.sound(w, b.getPos(), SoundEvents.ENTITY_DRAGON_FIREBALL_EXPLODE, 3.0f, 0.5f);
                CameraFx.shake(w, b.getPos(), 80, 2.2f, 20, -0.08f);
                b.expose(160, true); // exhausted: double damage for 8 seconds
            }
            return t >= 116;
        }
    }
}
