# VillagePeople

A clean-room, standalone, client-side Minecraft mod adding articulated 3D mob models, `13` 3D villager profession gear sets, biome outfit variants (including `ice_caves`), emissive eye/lantern layers, and procedural Java animations: with zero external mod dependencies (no EMF, ETF, Fresh Animations, or GeckoLib).

## Licensing

- **Code** (`*.java`, `*.gradle.kts`, `*.py`, build/config files): **MIT License**: see [`LICENSE-CODE`](LICENSE-CODE).
- **Art & Visual Assets** (`*.png`, `*.bbmodel`, `assets/villagepeople/models/mob/*.json`, `icon.png`): **All Rights Reserved**: see [`LICENSE-ASSETS`](LICENSE-ASSETS).

All source code, Blockbench geometry, textures, and procedural animation math in this repository are authored 100% from scratch.

## Client Configuration & Commands

- Config file: `config/villagepeople-client.json` (generated on first launch).
- Pure-vanilla in-game config GUI (zero external library dependencies):
  - **NeoForge:** Click **Mods → VillagePeople → Config**, or run `/villagepeople config`.
  - **Fabric:** Click **Mods → VillagePeople → Configure** (when optional Mod Menu is installed), or run `/villagepeople config`.
- Client-side commands (work on any multiplayer server):
  - `/villagepeople config`: opens the vanilla settings screen.
  - `/villagepeople reload`: reloads config and refreshes mob models & textures.
  - `/villagepeople status`: reports loaded mob model count and reload generation.
