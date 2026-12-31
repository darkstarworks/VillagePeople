# VillagePeople

A clean-room, standalone, client-side Minecraft mod adding articulated 3D mob models, `13` 3D villager profession gear sets, biome outfit variants (including `ice_caves`), emissive eye/lantern layers, and procedural Java animations. It doesn't need EMF, ETF, Fresh Animations or GeckoLib; on Fabric it only needs Fabric API.

## Requirements

- Minecraft 1.21.1, 1.21.11, 26.1 or 26.4.1. The same jar works on all of them.
- **Fabric:** Fabric Loader 0.20.1 or newer and [Fabric API](https://modrinth.com/mod/fabric-api). Mod Menu is optional.
- **NeoForge:** no other mods.

## Licensing

- **Code** (`*.java`, `*.gradle.kts`, `*.py`, build/config files): **MIT License**: see [`LICENSE-CODE`](LICENSE-CODE).
- **Art & Visual Assets** (`*.png`, `*.bbmodel`, `assets/villagepeople/models/mob/*.json`, `icon.png`): **All Rights Reserved**: see [`LICENSE-ASSETS`](LICENSE-ASSETS).

All source code, Blockbench geometry, textures, and procedural animation math in this repository are authored 100% from scratch.

## Client Configuration & Commands

<img width="1280" height="720" alt="config_tab_friendly" src="https://github.com/user-attachments/assets/efd803be-7adf-4693-95c9-98fe1206296b" />
<img width="1280" height="720" alt="config_tab_raiders" src="https://github.com/user-attachments/assets/4d385d5c-75ff-4286-b482-6ec03228757a" />
<img width="1280" height="720" alt="config_tab_features" src="https://github.com/user-attachments/assets/9930e6c4-95a6-42b2-acfb-c282fd19a542" />


- Config file: `config/villagepeople-client.json` (generated on first launch).
- Pure-vanilla in-game config GUI (zero external library dependencies):
  - **NeoForge:** Click **Mods → VillagePeople → Config**, or run `/villagepeople config`.
  - **Fabric:** Click **Mods → VillagePeople → Configure** (when optional Mod Menu is installed), or run `/villagepeople config`.
- Client-side commands (work on any multiplayer server):
  - `/villagepeople config`: opens the vanilla settings screen.
  - `/villagepeople reload`: reloads config and refreshes mob models & textures.
  - `/villagepeople status`: reports loaded mob model count and reload generation.
