# VillagePeople

A clean-room, standalone, client-side Minecraft mod adding articulated 3D mob models, 13 3D villager profession gear sets, biome outfit variants (including `ice_caves`), emissive eye/lantern layers, and procedural Java animations — with zero external mod dependencies (no EMF, ETF, Fresh Animations, or GeckoLib).

## Licensing

- **Code** (`*.java`, `*.gradle.kts`, `*.py`, build/config files): **MIT License** — see [`LICENSE-CODE`](LICENSE-CODE).
- **Art & Visual Assets** (`*.png`, `*.bbmodel`, `assets/villagepeople/models/mob/*.json`, `icon.png`): **All Rights Reserved** — see [`LICENSE-ASSETS`](LICENSE-ASSETS).

All source code, Blockbench geometry, textures, and procedural animation math in this repository are authored 100% from scratch.

## Features

- **Client-side only**: Works on any vanilla or modded multiplayer server.
- **Shader & Renderer Compatible**: Renders purely via vanilla `ModelPart`, `RenderTypes` (`entityCutout`, `entityTranslucentCull`, `eyes`), and `SubmitNodeCollector`, maintaining full compatibility with Sodium, Iris shaders, Minecraft 26.4 Vulkan, and non-conflicting vanilla/modded render layers (`HumanoidArmorLayer`, `CustomHeadLayer` incl. Raid Captain Ominous Banners, `WingsLayer`/`ElytraLayer`, and third-party overlays).
- **Hot-Reloadable Data-Driven Mob Models (`F3+T`)**: All **57** models load from `assets/villagepeople/models/mob/**/*.json` via a client `SimplePreparableReloadListener` and can be edited or overridden by resource packs live in-game — see [`docs/RESOURCE_PACKS.md`](docs/RESOURCE_PACKS.md).
- **Direct `EntityRenderState` Extraction & Clean-Room Procedural Animations**:
  - Per-entity desynchronized blinking & hurt wincing
  - Smooth socket-clamped eye tracking & subtle resting personality
  - Sound- and interaction-driven facial expressions & physical reactions (client-side listener for villager/trader/cat/llama/copper-golem/raider sounds and synced vanilla entity events — driving happy eye squints, curious cocked eyebrows, annoyed furrows, talking nose wiggles, focused work nods, startled raid glances, llama spit recoil & ear-pin, and pillager crossbow fire kickback)
  - Ambient character quirks: profession-specific idle gestures (Librarian reading glance, Cleric devotion nod, Blacksmith forge inspection, Farmer field survey, Cartographer monocle tilt, Nitwit carefree sway), playful Baby Villager idle hops, and Evoker/Illusioner spellcasting cloak surge
  - Closed sleeping eyes & calm breathing
  - Strictly clamped baby eyebrows (preventing forehead/hat clipping)
  - Seated boat & minecart leg folding
  - Swimming flutter-kicks & buoyant bob
  - Breathing & speed-scaled forward walk lean
  - Optional emissive `RenderTypes.eyes` layers (Iron Golem eyes, Copper Golem eyes & lightning-rod spark, Zombie Villager eyes, Ravager eyes, Vex normal/charging eyes, Allay eyes/wings/core, Ice Caves Lynx Cat eyes, Cleric/Evoker/Illusioner arcane runes, Witch potion vials, Snow Golem carved pumpkin glow, Wandering Trader & Trader Llama lanterns, `ice_caves` frost crystals)
- **Mob Roster (v1 + v2 + v3 + v4 — 17 Mob Types)**:
  1. **Adult & Baby Villagers** — articulated face/body + all **13 3D profession gear sets** (`armorer`, `butcher`, `cartographer`, `cleric`, `farmer`, `fisherman`, `fletcher`, `leatherworker`, `librarian`, `mason`, `shepherd`, `toolsmith`, `weaponsmith`), **Nitwit 3D green slouch coat**, **5-tier 3D profession level badges** (Stone → Iron → Gold → glowing Emerald → glowing Diamond), profession idle quirks, Baby Villager playful hops, and 3D biome outfits across all 8 biomes (`plains`, `desert`, `jungle`, `savanna`, `snow`, `swamp`, `taiga`, `ice_caves`).
  2. **Adult & Baby Zombie Villagers** — shambling outstretched arm rig, curing shudder, optional emissive eyes, plus matching biome accents, 13 profession 3D gear sets + Nitwit coat, 5-tier level badges, held items, and full vanilla armor/head layer support.
  3. **Wandering Traders, Trader Llamas & Regular Llamas** — sculpted open hood, flowing cloak, stitched backpack with bedroll & swinging emissive lantern; adult & baby Trader Llamas with sculpted saddlebags/panniers + animated woven neck collar & halter across 8 biomes; adult & baby **Regular Llamas** with dynamic 16-color dyeable 3D woven wool carpets, sculpted oak-and-iron caravan storage chests, and spit-recoil + aggressive ear-pin animations.
  4. **Village Cats (Adult & Baby)** — sculpted feline rigs across all **11 vanilla breeds** (`tabby`, `black`, `red`, `siamese`, `british_shorthair`, `calico`, `persian`, `ragdoll`, `white` with heterochromia, `jellie`, `all_black`) plus a frosted `ice_caves` Snow Lynx variant with emissive ice-blue eyes, articulated independent ears & 2-segment tail, stalking crouch, proud sitting, curled sleeping harmonized with vanilla lie-down, and modular 16-color dyeable 3D leather collars with untinted swinging golden village bells.
  5. **Iron Golems** — 3D forged shoulder pauldrons, collar guard, riveted breastplate detail, stepped moss vine reliefs, biome-weathered finishes (including frosted `ice_caves` with cyan eyes), branching crackiness overlays, offered poppy positioning, animated face, and optional emissive eyes.
  6. **Copper Golems *(Minecraft 1.21.11+)*** — hammered riveted copper clockwork rig across all **4 oxidation stages** (`unaffected`, `exposed`, `weathered`, `oxidized`) with oxidation-responsive walk pacing, spinning lightning-rod antenna (carrying placed flowers/blocks), rotating back windup gear, chest-sorting & item-cradling poses, and glowing patina eyes.
  7. **Snow Golems** — sculpted snowballs with coal buttons, fluttering knitted scarf, forked twig arms, removable 3D carved glowing Jack-o'-Lantern (`hasPumpkin`), adorable animated carrot-nosed sheared snowman face, and frosted `ice_caves` variant.
  8. **Allays** — glowing azure spirit rig with emissive leading-edge twin-tier wings, pulsing heart core, joyful dancing sway, celebratory 360° spin, centered dual-arm item cradling, and compact clamped facial expressions.
  9. **Witches** — crooked animated peaked hat with golden buckle, wart-tipped twitching nose, trailing cauldron cape, glowing emissive hip potion vials, and biome outfits (`swamp`, `snow`, `ice_caves`).
  10. **Pillagers, Vindicators, Evokers & Illusioners** — dual-mode Illager rigs switching smoothly between calm crossed sleeves and open combat/casting arms (crossbow aiming/charging + shot recoil, bow aiming, axe chopping, Evoker & Illusioner spellcasting with glowing arcane cuffs & billowing cloak surge, bolt/arrow quivers, midnight Illusioner sorcerer hood with mirror-clone support, biome raid patrol outfits for `snow`, `ice_caves`, and `desert`, and preserved Raid Captain Ominous Banners).
  11. **Ravagers** — heavy armored war-beast rig with forged iron saddle & greaves, 2-segment curved horns, neck-lunging chomp attack, wide-jaw roar recoil, shield-stunned head droop & dizzy sway, glowing eyes, and frosted `ice_caves` variant.
  12. **Vexes** — agile flying spirit rig with swept feathered wings, normal steel-blue & crimson charging textures/emissives, combat lunge posture, animated stern face, and scaled wrist-attached weapons.

## Project Layout

```text
VillagePeople/
├── art_src/models/                      # Editable Blockbench .bbmodel sources (NOT shipped in .jar)
├── tools/
│   ├── bbmodel_export.py                # Blockbench .bbmodel -> assets/villagepeople/models/mob/*.json
│   ├── generate_starter_assets.py       # Reproducible clean-room starter .bbmodel & texture generator
│   └── preview_models.py                # Offline 3D software preview renderer for exported models & textures
├── src/main/
│   ├── java/com/darkstarworks/villagepeople/
│   │   ├── animation/                   # Clean-room procedural math & mob animators
│   │   ├── config/                      # Client JSON config (config/villagepeople-client.json)
│   │   ├── mixin/                       # Surgical LivingEntityRenderState & LivingEntityRenderer mixins
│   │   ├── model/                       # JSON mob model parser, vanilla ModelPart baker & F3+T reloader
│   │   ├── platform/                    # Stonecutter-gated Fabric & NeoForge client entrypoints
│   │   ├── render/                      # SubmitNodeCollector multi-pass render dispatcher
│   │   └── state/                       # Direct live entity -> EntityRenderState extractor
│   └── resources/
│       ├── assets/villagepeople/
│       │   ├── models/mob/              # Shipped JSON mob models (exported from art_src/models/)
│       │   └── textures/entity/         # Shipped entity & emissive textures
│       ├── fabric.mod.json
│       ├── META-INF/neoforge.mods.toml
│       └── villagepeople.mixins.json
├── versions/                            # Stonecutter target properties (26.4.1, 26.1, 1.21.11, 1.21.1 × Fabric & NeoForge)
├── build.fabric.gradle.kts
├── build.fabric-remap.gradle.kts
├── build.neoforge.gradle.kts
├── settings.gradle.kts
└── stonecutter.gradle.kts
```

## Build Matrix & Building

Built with **Stonecutter `0.10.1`** and the included **Gradle `9.9.4`** wrapper across **8 targets** (**Java 25** for `26.x`, **Java 21** for `1.21.x`):

| Target | Loader | Minecraft | Java | Toolchain |
|---|---|---|---|---|
| `26.4.1-fabric` *(VCS)* | Fabric `0.20.1` | `26.4.1` | 25 | `net.fabricmc.fabric-loom` `1.19.7` (unobfuscated) |
| `26.4.1-neoforge` | NeoForge `26.4.1.5-beta` | `26.4.1` | 25 | `net.neoforged.moddev` `2.0.151` |
| `26.1-fabric` | Fabric `0.20.1` | `26.1` | 25 | `net.fabricmc.fabric-loom` `1.19.7` (unobfuscated) |
| `26.1-neoforge` | NeoForge `26.1.0.19-beta` | `26.1` | 25 | `net.neoforged.moddev` `2.0.151` |
| `1.21.11-fabric` | Fabric `0.20.1` | `1.21.11` | 21 | `net.fabricmc.fabric-loom-remap` `1.19.7` + Mojang mappings |
| `1.21.11-neoforge` | NeoForge `21.11.48` | `1.21.11` | 21 | `net.neoforged.moddev` `2.0.151` |
| `1.21.1-fabric` | Fabric `0.20.1` | `1.21.1` | 21 | `net.fabricmc.fabric-loom-remap` `1.19.7` + Mojang mappings |
| `1.21.1-neoforge` | NeoForge `21.1.269` | `1.21.1` | 21 | `net.neoforged.moddev` `2.0.151` |

```bash
# Build, test, and collect all 8 release jars into build/libs/
./gradlew collectJars

# Build and test all 8 targets
./gradlew chiseledBuild

# Run unit tests across all 8 targets (plus Python Blockbench exporter tests)
./gradlew chiseledTest
python3 tools/test_exporter.py

# Launch development clients (examples)
./gradlew :26.4.1-fabric:runClient
./gradlew :26.4.1-neoforge:runClient
./gradlew :1.21.1-fabric:runClient
./gradlew :1.21.1-neoforge:runClient

# Run automated live in-game visual inspection showcase (captures 13 screenshots on 26.4.1 Fabric)
./gradlew :26.4.1-fabric:runClientInspect
```

Release jars are collected into `build/libs/villagepeople-<version>+<target>.jar` (and individually under `versions/<target>/build/libs/`).

## Blockbench Asset Workflow

1. Open any `.bbmodel` under `art_src/models/` in Blockbench (`modded_entity` format).
2. Keep standard animation bone names (`root`, `upper_body`, `body`, `head`, `nose`, `left_eyelid`, `right_eyelid`, `left_pupil`, `right_pupil`, `left_eyebrow`, `right_eyebrow`, `arms` / `right_arm` / `left_arm`, `right_leg`, `left_leg`, `cloak`, `backpack`, `lantern`, `saddlebags`, `left_bag`, `right_bag`, `emissive_*`).
3. Export updated `.bbmodel` files into runtime JSON (or run `--watch` while editing in Blockbench):
   ```bash
   python3 tools/bbmodel_export.py art_src/models -o src/main/resources/assets/villagepeople/models/mob
   # Auto-export on save:
   python3 tools/bbmodel_export.py --watch
   ```
4. Press `F3+T` (or run `/villagepeople reload`) in-game to hot-reload models and textures immediately. See [`docs/RESOURCE_PACKS.md`](docs/RESOURCE_PACKS.md) for the complete model/bone/texture reference.

## Client Configuration & Commands

- Config file: `config/villagepeople-client.json` (generated automatically on first launch).
- Pure-vanilla in-game config GUI (zero external library dependencies):
  - **NeoForge:** Click **Mods → VillagePeople → Config**, or run `/villagepeople config`.
  - **Fabric:** Click **Mods → VillagePeople → Configure** (when optional Mod Menu is installed), or run `/villagepeople config`.
- Client-side commands (work on any multiplayer server):
  - `/villagepeople config` — opens the vanilla settings screen.
  - `/villagepeople reload` — reloads config and refreshes mob models & textures.
  - `/villagepeople status` — reports loaded mob model count and reload generation.
