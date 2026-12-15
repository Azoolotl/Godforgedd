# Changelog

## 1.2.0
* **New gem TEMPEST**: Thunderclap (15 s of armour-piercing cyan lightning on nearby entities), Heaven's Wrath (mark, then 5 heavy armour-piercing strikes with 15 s of debuffs), passive 20 % lightning on critical hits. Cyan jagged bolts, electric-blue rings, storm clouds, thunder.
* **New gem CHRONOS**: Temporal Prison (enemies in an area get 1 of every 3 ticks, so everything they do is slower), Rewind (return to your position of about 4 s ago and restore part of the recently lost health), passive Resistance II.
* **New boss: The First Forgemaster** with the Origin Forge arena, three phases, 13 attacks, transitions, boss bar, multiplayer scaling, per-player rewards, crash-safe arena cleanup, `/godforged boss ...` commands, a procedural model with three phase textures, and the Forgemaster's Core crafting item (8 recipes; gems crafted this way are attuned by right-click).
* **Dominion fixed**: brutes now actually fight and defend the owner (the brute brain was discarding the attack targets we assigned; they are now driven through ANGRY_AT) and cannot be removed by the despawn / Peaceful check.
* **Crimson Pursuit**: smoothed motion (ease-out climb, backward wind-up, ease-in dive), lock-on line, sword-draw slash arcs and a second crescent on impact.
* **Cataclysm**: both abilities play the item-break (rod snap) sound; Orbital Strike TNT keep exact circular rings while falling, land on real terrain, and blow 0.5 s after each one touches the ground.
* Config additions for the boss; new textures for Tempest, Chronos and the Forgemaster's Core.

## 1.1.1
* **Crash fix ("Ticking player" / `IllegalArgumentException: Bound must be positive`)**: 1.1.0 forced `LivingEntity.canGlide()` to return true (`LivingEntityMixin`) and set the real gliding flag so the elytra pose would show during Divine Ascension / Crimson Pursuit. Vanilla's glide tick then runs its elytra-wear step, which picks a random slot from the list of equipped gliders; with no elytra that list is empty, so `random.nextInt(0)` threw about one second into the flight. Removed `LivingEntityMixin`, the `gliding` flag and `Compat.setGliding`. The pose is now visual-only: `GlidePayload` -> `ClientGlide` sets a client-local flag. The server never glides the player.
* Removed every Glowing status effect from all abilities (Ascension captives, Heaven's Punishment targets, Event Horizon victims, Dominion summons). Existing summons lose their saved infinite Glowing on their next tick.

## 1.1.0
* Godforged: Divine Ascension uses the elytra flight pose with feathered wings; dragged entities take 6 damage per second; Heaven's Punishment strikes deal 15 (final slam 20).
* Crimson: Crimson Pursuit rebuilt (rise, auto-track, strike, relaunch, firework dive, dodge chance, elytra flight with flame wings); damage ramps 20 / 25 / 30 and stays at 30.
* Dominion: Piglin Brute spawning hardened (placement search, spawn verification and logging, Peaceful-difficulty exemption); Warden nerfed (300 HP, 18 damage, slower, 150 s cooldown); summons glow.
* Cataclysm: Orbital Strike Cannon has a fourth ring (57 TNT), all TNT fall together and detonate on the same tick for ~35 damage each; Stab Shot damage raised to 70 (centre) / 45 (edge); cooldowns reduced to 60 s and 90 s; wind-ups shortened.
* Vitalis: Health Boost III is now permanent while the gem is carried; Absorption II refills every 15 s (was 7 s); resurrection effects upgraded.
* New visual framework: compact server effect packets expanded client-side, low/medium/high quality, per-tick particle budget, shockwaves, implosions, slashes, debris, auras, cosmetic lightning, camera shake and FOV effects with `/gfx` settings, layered activation sounds, cooldown-ready chime.
* Redrawn gem textures with a distinct motif per gem (winged halo gem, horned demon eye, galaxy orb, heart emerald, crowned amethyst, lava obsidian).

## 1.0.0
* Initial release: six gems (GODFORGED, CRIMSON, AZURE VOID, VITALIS, DOMINION, CATACLYSM) with passives and two abilities each.
* Server-authoritative ability pipeline: ownership, cooldowns (persisted + synced), packet-spam guard, exclusive-ability lock.
* Shared targeting / friendly-fire system with `/godforged trust`.
* Dominion summons with persistent ownership, target filtering mixins and anti-burrow protection.
* Vitalis auto-resurrection (once per 5-minute recharge).
* Admin commands: give, remove, list, inspect, reset, summons remove, reload.
* JSON config, six hand-built 16x16 item textures, G / H keybinds.
* Status: source complete; not yet compiled or play-tested (see README).
