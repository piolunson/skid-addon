# #1 skid by piolunson

<img src="skid/src/main/resources/assets/skid/skid-full.png" alt="#1 skid by piolunson" width="420"/>

An all-in-one **Meteor Client** addon for **Minecraft 1.21.11** (Fabric). It merges five open-source projects into one jar:

| Source | What was merged |
|---|---|
| [Genyo Addon 2.2.2](https://github.com/wuritz/genyo-addon) | Every module, HUD element, command, config system, sound, asset and mixin (renamed from `genyo` to `skid`). |
| [Vector Addon](https://github.com/cally72jhb/vector-addon) | Every module and command, ported from Minecraft 1.21.1 / Meteor 0.5.8 to Minecraft 1.21.11 / current Meteor. |
| [Meteor Rejects](https://github.com/AntiCope/meteor-rejects) `latest-1.21.11` | Every module, command, HUD element, GUI theme, mixin and dependency. |
| [Book Dupe Addon](https://github.com/supakeks/meteor-book-dupe-addon) | The `/dupe` command, ported to the current Meteor command API. |
| [Christmas Gift](https://gitlab.com/victor3423/christmas-gift) | `TridentFly`, `Disabler` and `MaceKill` modules for Minecraft 1.21.11. |

Total: **~148 modules**, plus commands, HUD elements and a GUI theme.

> AntiCope does not have a repository named "anticope". The main AntiCope addon **meteor-rejects** was used for that link.

## Installation

1. Install **Fabric** for Minecraft **1.21.11** with **Fabric API** and **Meteor Client**.
2. Download `skid-addon-1.0.0.jar` from [Releases](../../releases).
3. Put it in your `.minecraft/mods` folder.
4. Start the game. The addon appears as **#1 skid by piolunson** (mod id `skid`).

**Requires Java 21.**

## Building from source

Requirements: JDK 21 and Python 3.

```bash
./gradlew mergedJar
```

The final jar is written to `build/libs/skid-addon-1.0.0.jar`.

### How the build works

The addon combines code that uses two different Minecraft mappings, so the repository has three independent Fabric Loom builds:

- `skid/` — yarn mappings. Contains Skid (renamed Genyo), the ported Vector Addon and Book Dupe.
- `rejects/` — Mojang mappings. Contains Meteor Rejects unchanged (except the mod id lookup and metadata).
- `christmas-gift/` — Mojang mappings. Contains Christmas Gift (`TridentFly`, `Disabler`, `MaceKill`), with modules placed in Skid categories.

All are normal included builds in a Gradle composite build. `scripts/merge_jars.py` then merges the remapped jars (classes, assets, mixins, access widener, nested libraries and `fabric.mod.json`) into one addon jar.

You can also build only one side:

```bash
./gradlew -p skid build       # or: cd skid && ./gradlew build
./gradlew -p rejects build    # or: cd rejects && ./gradlew build
./gradlew -p christmas-gift build
```

## Modules

### Skid (ex-Genyo) — 59 modules

Combat: `auto-anchor`, `auto-crawl-trap`, `skid-auto-web`, `base-place`, `friend-protector`, `skid-auto-armor`, `skid-auto-crystal`, `skid-auto-totem`, `skid-auto-trap`, `skid-auto-xp`, `skid-criticals`, `skid-replenish`, `KFC Spawn Kill`, `mine-esp`

Misc: `auto-brainrot`, `auto-ominous`, `skid-auto-rename`, `auto-sigma`, `combat-brainrot`, `einstein`, `fast-latency`, `skid-auto-ez`, `skid-discord`, `skid-goodbye`, `skid-main-menu`, `skid-nuker`, `skid-skin-blink`, `skid-swing`, `skid-timer`, `skid-welcome`, `no-packet-kick`, `packet-debug`

Movement: `anti-ladder`, `blinker`, `skid-no-slow`, `skid-phase`, `skid-velocity`, `tsunoda-blinker`

Visual: `skid-capes`, `skid-logout-points`, `skid-logout-spots`, `skid-nametags`, `skid-no-mine-animation`, `christmas-gift`, `GyattESP`, `no-swing`, `parkinsons`, `PenisESP`

World: `fast-place`, `skid-auto-mine`, `skid-auto-mine-v2`, `skid-auto-penis`, `skid-auto-portal`, `skid-auto-tool`, `skid-auto-windmill`, `skid-ghost-blocks`, `skid-scaffold`, `skid-self-trap`, `skid-speedmine`, `skid-surround`, `skid-surround-v2`

Also: 8 HUD elements, `Enemies` / `Skid` config tabs, commands (`enemies`, `export`, `discord`), custom sounds, capes/logout rendering.

### Christmas Gift — 3 modules

Combat: `mace-kill`

Movement: `trident-fly`, `disabler`

### Vector (ported) — 31 modules

Combat: `packet-hole-fill`, `surround-plus`

Misc: `anti-screen`, `auto-pearl-throw`, `no-collision`, `no-world-border`, `packet-place`, `ping-spoof`, `placeholders`

Movement: `edge-jump`, `entity-fly`, `entity-phase`, `fly`, `no-fall-plus`, `packet-digits`, `vector-packet-fly`, `packet-fly-old`, `rubberband-fly`, `spoof-flight`, `smart-sprint`, `tick-shift`

Player: `auto-ragequit`, `auto-steal`, `inventory-scroll`, `item-frame-placer`, `item-release`, `vector-no-swing`, `portal-god-mode`

Render: `hole-renderer`, `vector-skeleton-esp`, `strafe-direction`, `tracers-plus`

Commands: `dupe` (Book Dupe), `center`, `desync`, `item`, `player-head`, `teleport`, `trash`, `uuid`

### Meteor Rejects — 58 modules

`aim-assist`, `anti-bot`, `anti-crash`, `anti-spawnpoint`, `anti-vanish`, `arrow-damage`, `auto-bed-trap`, `auto-craft`, `auto-drop`, `auto-enchant`, `auto-extinguish`, `auto-farm`, `auto-grind`, `auto-login`, `auto-pot`, `auto-rename`, `auto-soup`, `auto-tnt`, `auto-wither`, `block-in`, `boat-glitch`, `boat-phase`, `boost`, `bungeeCord-spoof`, `chat-bot`, `chest-aura`, `chorus-exploit`, `color-signs`, `confuse`, `coord-logger`, `custom-packets`, `debug-renders`, `extra-elytra`, `fullflight`, `gamemode-notifier`, `ghost-mode`, `glide`, `interaction-menu`, `item-generator`, `jetpack`, `knockback-plus`, `lavacast`, `lawnbot`, `moss-bot`, `new-chunks`, `no-jump-delay`, `obsidian-farm`, `ore-sim`, `packet-fly`, `painter`, `rendering`, `robo-walk`, `shield-bypass`, `silent-disconnect`, `skeleton-esp`, `sound-locator`, `tree-aura`, `vehicle-one-hit`

Plus commands (`center`, `clear`, `fill`, `ghost`, `give`, `heads`, `kick`, `locate`, `panic`, `reconnect`, `server`, `saveskin`, `seed`, `setblock`, `setvelocity`, `teleport`, `terrain-export`), the `Radar` HUD and the rounded GUI theme.

## Discord presence

`skid-discord` comes with the Skid Discord application ID already set. The app is made in the [Discord Developer Portal](https://discord.com/developers/applications) and has the Skid logo uploaded as a Rich Presence asset with key `skid`. You can change the `application-id` setting if you use your own app.

## Port notes

- **Vector Addon** was written for Minecraft 1.21.1 and Meteor 0.5.8. Changes made for 1.21.11:
  - Moved to the current Meteor `commands.Command` API and command registration.
  - Packet constructors now pass the new `horizontalCollision` flag; `VehicleMoveC2SPacket` uses its new record form.
  - `PlayerPositionLookS2CPacket` (now a record with `EntityPosition`) accessors replaced with record accessors. The "ignore rotation" paths for `packet-fly` / `rubberband-fly` now just confirm and apply the teleport.
  - `PlayerInventory.selectedSlot` / `main` replaced with `getSelectedSlot()` / `setSelectedSlot()` / `getMainStacks()`.
  - Input fields moved to `PlayerInput` (`forward()`, `jump()`, `sneak()`, ...).
  - Old GL/Tessellator rendering in `skeleton-esp` rewritten to Meteor's `Renderer3D` (`event.renderer.line`). `skeleton-esp` is now a clean stick-figure renderer following body yaw, head pitch, sneaking, swimming and gliding.
  - `PlayerHeadCommand` now uses `ProfileComponent.ofDynamic(name)`; `BookDupeCommand` uses the new `BookUpdateC2SPacket(slot, pages, title)` record.
  - Sneak packets for `SurroundPlus` / `PacketHoleFill` are now done with `player.setSneaking(...)` (the old packet modes no longer exist).
  - Duplicate module ids were prefixed: `vector-packet-fly`, `vector-skeleton-esp`, `vector-no-swing`, `skid-auto-rename`, `skid-auto-web`.
- **Genyo** was renamed globally: package `com.genyo` → `com.skid`, classes `Genyo*` → `Skid*`, mod id `genyo` → `skid`, assets namespace `genyo` → `skid`.
- **Meteor Rejects** source is unchanged apart from the mod container lookup (`skid`), repo metadata and removing its nested `.github` folder. It is still compiled with Mojang mappings as its own build.

## Credits

- **wuritz, Barnika18, Awakeyv** — Genyo Addon
- **cally72jhb** — Vector Addon
- **Cloudburst, StormyBytes, AntiCope** — Meteor Rejects
- **supakeks** (and Gaider10 for the original Book Dupe) — Book Dupe Addon
- **crabs3, victor** — Christmas Gift
- **MeteorDevelopment** — Meteor Client

Packed and ported by **piolunson**. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for licenses.

## License

GPL-3.0 (see [LICENSE](LICENSE)), except the Genyo portion which was published under the YOLO License version 1. Both are reproduced in the notices file.
