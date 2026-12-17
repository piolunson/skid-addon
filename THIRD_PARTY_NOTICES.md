# Third-party notices

This project combines code from these upstream projects. All original copyrights belong to their authors.

## Genyo Addon 2.2.2

- Source: https://github.com/wuritz/genyo-addon (tag/version `2.2.2`, commit `f8ebdcc`)
- Authors: wuritz, Barnika18, Awakeyv
- License: **YOLO License, Version 1 (July 10, 2015)** — full text: https://github.com/wuritz/genyo-addon/blob/master/LICENSE
- Used in: `skid/src/main/java/com/skid/**`, `skid/src/main/resources/assets/skid/**`, `skid/src/main/resources/skid.mixins.json`, `skid/src/main/resources/skid.accesswidener`
- Changes: package/class/mod-id/asset namespace renamed `genyo` → `skid`; build updated to the current baritone-fabric snapshot property name; website/repo links changed.

## Vector Addon

- Source: https://github.com/cally72jhb/vector-addon (commit `7c216df`, version 0.4.0, MC 1.21.1 / Meteor 0.5.8)
- Author: cally72jhb
- License: **GNU General Public License v3.0**
- Used in: `skid/src/main/java/com/skid/vector/**`, `skid/src/main/resources/vector-addon.mixins.json`, access widener entries in `skid.accesswidener`
- Changes: ported to Minecraft 1.21.11 and current Meteor Client (details in README "Port notes"); package `cally72jhb.addon` → `com.skid.vector`; missing modules and commands registered in `VectorAddon`; three module ids prefixed with `vector-` to avoid collisions.

## Meteor Rejects

- Source: https://github.com/AntiCope/meteor-rejects (tag `latest-1.21.11`, commit `6a56030`, version 0.3)
- Authors: Cloudburst, StormyBytes; maintained by AntiCope
- License: **GNU General Public License v3.0**
- Used in: `rejects/**`
- Changes: container id lookup `meteor-rejects` → `skid`; repo/website metadata; own `fabric.mod.json`, manifest and access widener are replaced by the merged ones at packaging time.

## Book Dupe Addon

- Source: https://github.com/supakeks/meteor-book-dupe-addon (commit `2ac3d90`, version 0.1.2, MC 1.16.5)
- Author: supakeks (original Book Dupe code credit: Gaider10)
- License: **GNU General Public License v3.0**
- Used in: `skid/src/main/java/com/skid/vector/commands/commands/BookDupeCommand.java`
- Changes: ported from the 1.16.5 Meteor command API to the current Meteor command API; uses `BookUpdateC2SPacket(int slot, List<String> pages, Optional<String> title)`; registered in `VectorAddon`.

## Christmas Gift

- Source: https://gitlab.com/victor3423/christmas-gift (version 1.0.2, MC 1.21.11)
- Authors: crabs3, victor
- License: **CC0 1.0 Universal**
- Used in: `christmas-gift/**`
- Changes: integrated as a third Loom sub-build; modules moved to the Skid categories; separate title-screen credit removed; metadata replaced by the merged addon at packaging time.

## Bundled libraries (included as nested jars or classes)

- **Baritone** (`com.github.rfresh2:baritone-fabric` / `meteordevelopment:baritone`) — LGPL-3.0
- **Discord IPC** (`com.ferra13671:discord-ipc`) — see upstream
- **Jackson Databind** (`com.fasterxml.jackson.core:jackson-databind 2.18.6`) — Apache-2.0
- **SnakeYAML** (`org.yaml:snakeyaml 2.2`) — Apache-2.0
- **SeedcrackerX API** (`com.github.19MisterX98.SeedcrackerX:seedcrackerx-api 2.10.1`) — GPL-3.0
- **Cubiomes** (`dev.duti.acheong:cubiomes 1.22.3`) — MIT
- **seedfinding libraries** (`com.seedfinding:mc_*`) — MIT
- **Fabric API `fabric-registry-sync-v0`** — Apache-2.0

## License of this combined project

GPL-3.0 (see `LICENSE`). The Genyo portion remains under the YOLO License v1 as published by its authors.
