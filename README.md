# GODFORGED

Six divine gems with devastating, server-authoritative abilities for competitive Fabric SMP servers.
Minecraft Java **1.21.11** · Fabric Loader 0.20.1+ · Fabric API 0.141.4+1.21.11 · Java 21 · Yarn mappings · mod ID `godforged`.

## Verification status (read this first)

| Level | Status |
|---|---|
| Source written for every gem, ability, command, mixin, packet, asset | Yes |
| Static checks (brace balance, import scan) | Passed |
| **Compiled with Gradle / Loom** | **NO - not yet.** The authoring sandbox had no Gradle, javac or network |
| Automated tests | None exist |
| Dedicated-server tested | NO |
| In-game multiplayer tested | NO |

No ability is claimed to work in-game. The first `gradle build` may surface a few compile errors from
1.21.11 Yarn name differences; see "If the build fails" below. The remapped JAR is produced by the build, not shipped here.

## Building the JAR

Option A - GitHub (no local setup): push this folder to a repo. `.github/workflows/build.yml` builds it
and uploads `godforged-jar` (the remapped JAR, `build/libs/godforged-1.1.0.jar`) as a workflow artifact.

Option B - local: install JDK 21 and Gradle 9.2+, then
```
gradle wrapper --gradle-version 9.2.0   # once, generates ./gradlew
./gradlew build
```
Output: `build/libs/godforged-1.1.0.jar` (use this one, not `-sources`). Put it in `mods/` together with Fabric API. Needed on
**both server and clients** (keybinds, item models and cooldown sync are client-side).

Check <https://fabricmc.net/develop> if Gradle can't resolve `yarn_mappings`, `loader_version` or `loom_version`
in `gradle.properties`.

## Controls

* **G** - ability 1, **H** - ability 2 (rebindable under Controls > GODFORGED).
* The gem in your main hand, then off hand, then first gem in your inventory decides which abilities fire.
* Passives apply while an owned gem is anywhere in your inventory.
* The client only sends "key N pressed". The server checks ownership, cooldown, packet spam and whether another ability is running.

## Commands

| Command | Permission | Effect |
|---|---|---|
| `/godforged give <gem> <player>` | op 2 | grant ownership + item |
| `/godforged remove <gem> <player>` | op 2 | remove ownership, item, cooldowns (and Dominion summons) |
| `/godforged list` | op 2 | gems, abilities, cooldowns |
| `/godforged inspect <player>` | op 2 | owned gems, cooldowns, trusted count, summons |
| `/godforged reset <player>` | op 2 | clear cooldowns, cancel active abilities, remove summons |
| `/godforged summons remove <player>` | op 2 | remove Dominion summons |
| `/godforged reload` | op 2 | reload `config/godforged.json` |
| `/godforged trust add\|remove\|list [player]` | everyone | your protected allies (friendly-fire immunity + summon/meteor exclusion) |

Gem ids: `godforged`, `crimson`, `azure_void`, `vitalis`, `dominion`, `cataclysm`. Gems are admin-granted only; they are
bound to their owner (other players cannot use them), never drop on death, and are re-issued on respawn.

## Gems

| Gem | Passive | G | H |
|---|---|---|---|
| GODFORGED | Strength II, Speed II, Resistance II; fire / wither / fall immunity | **Divine Ascension** (60 s): 7 s camera-directed **elytra-style flight** with golden feathered wings, 30 b/s, carves blocks ahead (never block entities/bedrock), unhittable. Captures up to 12 entities (14 dmg), **dragged targets take 6 dmg every second** until it ends, released with knockback (10 dmg) | **Heaven's Punishment** (35 s): lifts up to 5 enemies, 6 punches of **15 dmg** (+ stun + knockback), returns them over their origin ~5 blocks up, final slam (20 dmg) |
| CRIMSON | Strength II, Resistance II | **Crimson Pursuit** (45 s, 7 s long, **elytra flight + flame wings**): fly up -> auto-track a nearby entity -> rush down with a firework whoosh -> strike and launch it -> fly up as it flies -> repeat. Hit damage ramps **20 -> 25 -> 30 and stays 30**. Every dive after the first has a 30 % chance to be dodged | **Crimson Cataclysm** (55 s): charge, dive, 9-block shockwave (20-34 dmg), burning, strong knockback |
| AZURE VOID | Speed III only | **Event Horizon** (50 s): rift pulls enemies for 4 s, blindness + brief stun, 22 dmg collapse, outward launch | **Celestial Annihilation** (80 s): up to 8 homing meteors (max 3 per target, 40 block search), 6-block blast, 4.5-block crater, 34 dmg |
| VITALIS | **Health Boost III is permanent** while carried; Regeneration II pulses every 7 s; **Absorption II is replenished every 15 s** | **Genesis Pulse** (40 s): heal 12, cleanse debuffs, Resistance II for you + trusted allies, 14 dmg to nearby undead | **Last Bastion** (90 s, 8 s): Resistance II, Absorption III, heal 50 % of damage taken, heal 10 + Regen at end. **Auto-resurrection** once per 5 min, 5 s invulnerable |
| DOMINION | Strength I, Resistance I | **Piglin Legion** (60 s): up to 5 persistent Diamond-Axe Piglin Brutes, Speed II | **Warden** (150 s): one persistent Warden, **nerfed: 300 HP (vanilla 500), 18 melee dmg (30), slower**, no burrowing |
| CATACLYSM | Strength II, Resistance I | **Orbital Strike Cannon** (**60 s**): **4 rings** (20 @ r17, 16 @ r13, 12 @ r9, 8 @ r5) + 1 centre = 57 TNT on one plane. All drop **at the same moment** and **explode on the same tick**, ~35 dmg each (vanilla TNT ~29) | **Stab Shot** (**90 s**): 96-block ray, shorter wind-up, explosion **70 dmg at the centre (45 at the edge)**, deep shaft, knockback after the crater exists |

Cooldowns the brief did not specify (Azure Void both, Vitalis G, Dominion G) are my choices; Cataclysm was shortened (90 s -> 60 s, 140 s -> 90 s) and the Warden lengthened (120 s -> 150 s). Edit them in `gem/*Gem.java`.

## Config (`config/godforged.json`)

`maxPiglins`, `ascensionBreaksBlocks`, `cratersBreakBlocks`, `blockBreakCapPerAction`, `blockBreakCapPerTick`, `damageScale`, `reissueGemsOnRespawn`.

## Visual & audio system

* **One packet per effect.** The server sends a compact effect packet (ring, wave, helix, implosion, slash, debris, aura, ...) to players within `vfxRange`; each **client** expands it into particles using its **own** quality setting and a hard per-tick particle budget. No server entities or per-particle packets.
* Each gem has its own particle palette; every activation plays an energy-implosion + flash + ground ring, swings the arm (gem "use" animation) and layers a resonance sound. A subtle aura orbits a player holding a gem, and a chime plays when a carried gem's ability comes off cooldown.
* Big hits add expanding shockwaves, block debris, cosmetic (harmless) lightning, burning and a short **camera shake / FOV punch** whose strength falls off with distance. Camera effects never change your real aim or take control.
* Elytra flight pose for **Divine Ascension** and **Crimson Pursuit** (a visual-only pose applied on the clients; the server never sets the real gliding flag, see 1.1.1 in the changelog) with feathered wings of particles.

Client settings (saved to `config/godforged-client.json`):

| Command | Effect |
|---|---|
| `/gfx quality low\|medium\|high` | particle amount (35 % / 70 % / 100 %) and per-tick budget |
| `/gfx camera on\|off` | screen shake + FOV effects |
| `/gfx shake <0-2>` | shake strength |
| `/gfx aura on\|off` | idle gem aura |
| `/gfx status` | show current settings |

Server config additions: `vfxRange` (default 80), `cameraEffects` (server-wide switch), `orbitalBlockCap`.

## Design notes and deliberate deviations

* **Cataclysm TNT** are real `TntEntity` rings, but when they land they are replaced by a controlled blast, not vanilla TNT. That lets the owner and allies be protected and block entities / bedrock be preserved.
* **Meteors / Event Horizon / Pursuit** are server-side tasks with particles, not custom entities.
* **Ascension** sets the player's server-side `allowFlying` flag for 7 s (never synced to the client) so vanilla does not kick for "flying". If your server still kicks, set `allow-flight=true`.
* **Dominion AI**: Piglin Brutes and Wardens are brain-driven. Protection is layered: mixins veto protected targets at the source, a 5-tick controller strips/reassigns targets and keeps Wardens from digging (`DIG_COOLDOWN`), and the damage filter makes harm impossible regardless. Ownership is a persistent entity tag, so it survives restarts.
* **Persistence**: owned gems, cooldowns (absolute game time), trusted allies and the resurrection timer use a Fabric data attachment (copied on death).
* **Cleanup**: tasks are cancelled on death, disconnect, dimension change and server stop (gravity restored, held targets freed, stray TNT removed).
* Summoned mobs may still drop their diamond axe on death.
* **Dominion spawn fix**: I could not reproduce the missing brutes without a running game, so I hardened every likely cause: free-space search around the owner (several radii/heights), spawn verification with a warning in the server log if the world refuses the mob, a mixin so Dominion summons are not deleted on Peaceful difficulty, and an action-bar message that says how many spawned. If it still fails, the log line starting `Dominion:` says why.
* **Orbital Strike**: damage stacks from every TNT in range, so a target in the middle will almost certainly die. Block removal uses a cheaper no-neighbour-update mode and the `orbitalBlockCap` limit to avoid a lag spike.
* **Elytra pose** is sent as a small S2C packet (`GlidePayload`) and applied client-side by `ClientGlide`. It follows the player's own look direction and expires by itself after 1.5 s if the "off" packet is lost.
* **No Glowing effect** is applied by any ability. Summons saved by 1.1.0 lose their old infinite Glowing automatically.
* Mixins `CameraMixin`/`GameRendererMixin` (client) use `require = 0`: if a target is renamed the shake/FOV simply does not apply.

## If the build fails

All version-sensitive calls are isolated in `util/Compat.java`, so most fixes are one line:

* `getEntityWorld()` -> `getWorld()` (older Yarn) in `Compat.world`
* `hasPermissionLevel(2)` -> the 1.21.11 permission check in `Compat.isAdmin`
* `requestTeleport`, `velocityModified`, `timeUntilRegen`, `fallDistance`, `Brain.getOptionalRegisteredMemory`
* `KeyBinding.Category.create(...)` in `client/GodForgedClient`, `addParticleClient` in `client/ClientCompat`, `startGliding/stopGliding` in `ClientCompat.setGliding`
* Mixins use `require = 0`, so a renamed target skips that mixin instead of crashing (the tick controller + damage filter still protect owners).

Send me the Gradle error output and I'll patch it.
