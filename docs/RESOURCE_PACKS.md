# VillagePeople Resource-Pack Author Guide

**VillagePeople** loads every 3D mob model and entity texture through Minecraft's standard client resource pipeline (`SimplePreparableReloadListener`), so resource-pack authors can restyle, replace, or extend any model or texture **live in-game with `F3+T`** (or `/villagepeople reload`) — with zero external dependencies (no EMF, ETF, OptiFine, or GeckoLib required).

---

## 1. Resource Pack Directory Layout

Place overrides under the `villagepeople` namespace inside your resource pack:

```text
MyVillagePack/
├── pack.mcmeta
└── assets/
    └── villagepeople/
        ├── models/
        │   └── mob/
        │       ├── villager/
        │       │   ├── adult.json
        │       │   ├── baby.json
        │       │   ├── level_badge.json
        │       │   ├── biome/<biome>.json
        │       │   └── profession/<profession>.json
        │       ├── zombie_villager/{adult,baby}.json
        │       ├── wandering_trader/{default,ice_caves}.json
        │       ├── trader_llama/{adult,baby,gear_adult,gear_baby,gear_ice_caves}.json
        │       ├── llama/{carpet_adult,carpet_baby,chest_adult}.json
        │       ├── cat/{adult,baby,collar_adult,collar_baby,bell_adult,bell_baby}.json
        │       ├── iron_golem/default.json
        │       ├── copper_golem/default.json
        │       ├── snow_golem/default.json
        │       ├── witch/default.json
        │       ├── pillager/default.json
        │       ├── vindicator/default.json
        │       ├── evoker/default.json
        │       ├── illusioner/default.json
        │       ├── ravager/default.json
        │       ├── vex/default.json
        │       └── allay/default.json
        └── textures/
            └── entity/
                └── <mob>/...
```

> **Licensing Reminder:** VillagePeople's source code is MIT-licensed (`LICENSE-CODE`), while bundled textures and models are All Rights Reserved (`LICENSE-ASSETS`). Resource packs should supply original artwork when overriding models or textures.

---

## 2. Blockbench Authoring & Export Workflow

VillagePeople ships a clean Python exporter (`tools/bbmodel_export.py`) that converts standard Blockbench **Modded Entity (`.bbmodel`)** projects into VillagePeople's runtime JSON format (`format_version: 1`):

1. Create or open a **Modded Entity** project in Blockbench (box UV, standard Minecraft Y-up coordinates where `y = 0` is ground level and `-Z` faces forward).
2. Group cubes into named bones matching the required animation bones listed in Section 4.
3. Convert `.bbmodel` files into JSON:
   ```bash
   # One-shot export:
   python3 tools/bbmodel_export.py path/to/my_models -o MyVillagePack/assets/villagepeople/models/mob

   # Live auto-export whenever you press Ctrl+S in Blockbench:
   python3 tools/bbmodel_export.py --watch path/to/my_models -o MyVillagePack/assets/villagepeople/models/mob
   ```
4. Press **`F3+T`** (or run `/villagepeople reload`) in Minecraft to reload models and textures immediately. Run `/villagepeople status` to verify the loaded model count and reload generation.

### Runtime JSON Format (`format_version: 1`)

```json
{
  "format_version": 1,
  "name": "iron_golem_default",
  "texture_width": 128,
  "texture_height": 128,
  "bones": [
    {
      "name": "root",
      "pivot": [0.0, 24.0, 0.0],
      "children": [
        {
          "name": "emissive_eyes",
          "pivot": [0.0, -36.4, -6.12],
          "emissive": true,
          "cubes": [
            { "origin": [1.2, -0.5, -0.12], "size": [1.6, 1.0, 0.19], "uv": [48, 0] }
          ]
        }
      ]
    }
  ]
}
```

- Coordinates in runtime JSON follow Minecraft's `ModelPart` convention (Y-down, `root` pivot at `[0, 24, 0]`). `tools/bbmodel_export.py` performs this conversion automatically, including promoting per-cube rotations to child bones cleanly.

---

## 3. Emissive Layers & Dynamic Dye Tinting

### Emissive Bones (`RenderTypes.eyes`)
Any bone whose name starts with `emissive_` **or** has `"emissive": true` is automatically split into a dedicated full-bright `RenderTypes.eyes` pass (`collector.order(2)` on Minecraft `1.21.11+` / Vulkan for deterministic depth ordering):
- In the solid pass, emissive bones have `skipDraw = true` (their transforms still propagate to children).
- In the emissive pass, only emissive bones draw using the matching `*_emissive.png` texture.
- **Keep solid pixels transparent (`alpha = 0`) in `*_emissive.png`** and only paint glowing pixels there.
- If a rig includes `emissive_eyes`, `FaceAnimationHelper` automatically scales and hides `emissive_eyes` in sync with blinking and sleeping eyelids.

### Dynamic `DyeColor` Tinting
The following modular attachment models are tinted dynamically at render time using all 16 Minecraft `DyeColor`s:
- `cat/collar_adult` (`textures/entity/cat/collar.png`) and `cat/collar_baby` (`textures/entity/cat/collar_baby.png`)
- `llama/carpet_adult` (`textures/entity/llama/carpet_adult.png`) and `llama/carpet_baby` (`textures/entity/llama/carpet_baby.png`)

Author these textures in **bright neutral white / light gray** with high-contrast shading so every dye color from White to Black multiplies richly. (`cat/bell_adult` and `cat/bell_baby` render in a separate untinted pass so the golden village bell always gleams gold regardless of collar dye!)

---

## 4. Required Animation Bone Names

All animators safely tolerate missing optional bones (`null`-safe), so you only need the bones your custom design uses.

### Shared Facial Animation Bones (`FaceAnimationHelper`)
Attach these as children of `head`:
- `left_eyelid`, `right_eyelid` — pivot at the **top edge** of the eye socket; stretched downward via `yScale` for blinks, hurt wincing, warm happy squints, and closed sleeping eyes (hidden when `closeAmount <= 0.02`).
- `left_pupil`, `right_pupil` — offset along `x`/`y` for socket-clamped eye tracking and startled saccades (hidden when eyes close).
- `left_eyebrow`, `right_eyebrow` — vertical `y` and roll `zRot` for moods and sound/event reactions (`CURIOUS` cocks one brow higher than the other; babies and Allays are strictly clamped to prevent forehead/hat clipping).
- `emissive_eyes` *(optional)* — full-bright eyes that close automatically with eyelids.

### Per-Mob Rig Bone Reference

| Mob Family | Model Key(s) | Core Animated Bones | Secondary / Attachment Bones |
|---|---|---|---|
| **Villager** (Adult & Baby) | `villager/adult`, `villager/baby`, `villager/biome/*`, `villager/profession/*`, `villager/level_badge` | `root`, `upper_body`, `body`, `head`, `nose`, `arms`, `right_leg`, `left_leg` | `hat`, `cloak`, `backpack`, `lantern`, `pouch`, `apron`, `emissive_*` |
| **Zombie Villager** (Adult & Baby) | `zombie_villager/adult`, `zombie_villager/baby` (shares `villager/biome/*`, `villager/profession/*`, `villager/level_badge`) | `root`, `upper_body`, `body`, `head`, `nose`, `right_arm`, `left_arm`, `right_leg`, `left_leg` | `hat`, `cloak`, `pouch`, `apron`, `emissive_eyes` |
| **Wandering Trader** | `wandering_trader/default`, `wandering_trader/ice_caves` | `root`, `upper_body`, `body`, `head`, `nose`, `arms`, `right_leg`, `left_leg` | `cloak`, `backpack`, `lantern`, `emissive_lantern` |
| **Trader Llama & Regular Llama** | `trader_llama/adult`, `trader_llama/baby`, `trader_llama/gear_*`, `llama/carpet_*`, `llama/chest_adult` | `root`, `body`, `neck`, `head`, `ear_left`, `ear_right`, `tail`, `right_front_leg`, `left_front_leg`, `right_hind_leg`, `left_hind_leg` | `saddlebags`, `right_bag`, `left_bag`, `lantern`, `emissive_lantern` |
| **Village Cat** (Adult & Baby) | `cat/adult`, `cat/baby`, `cat/collar_*`, `cat/bell_*` | `root`, `body`, `head`, `ear_left`, `ear_right`, `tail_base`, `tail_tip`, `right_front_leg`, `left_front_leg`, `right_hind_leg`, `left_hind_leg` | `collar`, `bell`, `emissive_eyes` |
| **Iron Golem** | `iron_golem/default` | `root`, `upper_body`, `body`, `head`, `nose`, `right_arm`, `left_arm`, `right_leg`, `left_leg` | `emissive_eyes` |
| **Copper Golem** *(1.21.11+)* | `copper_golem/default` | `root`, `body`, `head`, `nose`, `antenna`, `gear_back`, `right_arm`, `left_arm`, `right_leg`, `left_leg` | `emissive_eyes`, `emissive_antenna` |
| **Snow Golem** | `snow_golem/default` | `root`, `lower_body`, `upper_body`, `head`, `nose`, `pumpkin_head`, `right_arm`, `left_arm` | `scarf_tail`, `emissive_pumpkin` |
| **Witch** | `witch/default` | `root`, `upper_body`, `body`, `head`, `nose`, `hat`, `arms`, `right_leg`, `left_leg` | `cloak`, `pouch`, `emissive_potions` |
| **Pillager / Vindicator / Evoker / Illusioner** | `pillager/default`, `vindicator/default`, `evoker/default`, `illusioner/default` | `root`, `upper_body`, `body`, `head`, `nose`, `arms` *(calm)*, `right_arm` & `left_arm` *(combat/casting)*, `right_leg`, `left_leg` | `cloak`, `backpack`, `pouch`, `emissive_runes`, `emissive_cuff_r`, `emissive_cuff_l` |
| **Ravager** | `ravager/default` | `root`, `body`, `neck`, `head`, `mouth`, `right_front_leg`, `left_front_leg`, `right_hind_leg`, `left_hind_leg` | `emissive_eyes` |
| **Vex & Allay** | `vex/default`, `allay/default` | `root`, `body`, `head`, `right_arm`, `left_arm`, `right_wing`, `left_wing` | `emissive_eyes`, `emissive_wing_r`, `emissive_wing_l`, `emissive_core` |

---

## 5. Texture Resolution & Biome Fallback Chains

VillagePeople resolves textures from most-specific to fallback and skips any missing optional texture gracefully:

- **Villagers & Zombie Villagers:**
  - Base coat: `villager/biome/<biome>[_baby].png` → `villager/villager_[baby|base].png` (same under `zombie_villager/`)
  - Biome 3D gear: `villager/biome/<biome>[_baby]_gear.png` (+ optional `*_gear_emissive.png`)
  - Profession 3D gear: `villager/profession/<profession>.png` (+ optional `*_emissive.png`, plus `nitwit.png`)
  - Level badges: `villager/level/level_{1_stone,2_iron,3_gold,4_emerald,5_diamond}.png` (+ `*_emissive.png` for levels 4–5)
  - Biomes supported: `plains`, `desert`, `jungle`, `savanna`, `snow`, `swamp`, `taiga`, and `ice_caves` (matched automatically when the entity's biome path contains `ice_caves`).
- **Biome Raid Patrols (Pillager, Vindicator, Evoker, Witch):**
  - `<mob>/biome/<biome>.png` → `<mob>/default.png` (bundled: `snow`, `ice_caves`, `desert` for Pillager/Vindicator/Evoker; `snow`, `ice_caves`, `swamp` for Witch)
  - Emissives (Evoker & Witch): `<mob>/biome/<biome>_emissive.png` → `<mob>/default_emissive.png`
- **Copper Golem (`1.21.11+`):**
  - `copper_golem/<stage>.png` + `copper_golem/<stage>_emissive.png` where `<stage>` is `unaffected`, `exposed`, `weathered`, or `oxidized`.
- **Village Cat:**
  - In `ice_caves` (when Biome Variants enabled): `cat/biome/ice_caves[_baby].png` + `cat/biome/ice_caves[_baby]_emissive.png`
  - Otherwise: `cat/<variant>[_baby].png` for all 11 vanilla breeds (`tabby`, `black`, `red`, `siamese`, `british_shorthair`, `calico`, `persian`, `ragdoll`, `white`, `jellie`, `all_black`) → fallback `cat/tabby[_baby].png`.
- **Iron Golem:**
  - Base: `iron_golem/biome/<biome>.png` → `iron_golem/iron_golem.png`
  - Crackiness: `iron_golem/crackiness_{low,medium,high}.png` (submitted on `collector.order(1)` for clean Vulkan layering)
  - Emissive eyes: `iron_golem/biome/<biome>_emissive.png` → `iron_golem/iron_golem_emissive.png`
- **Snow Golem & Ravager:**
  - `ice_caves` biome variant: `<mob>/biome/ice_caves.png` + `<mob>/biome/ice_caves_emissive.png` → `<mob>/default.png` + `<mob>/default_emissive.png`.
- **Wandering Trader & Trader/Regular Llamas:**
  - Trader: `wandering_trader/<biome>.png` → `wandering_trader/default.png` (`wandering_trader/ice_caves.json` model overrides `default.json` automatically when present).
  - Llama coats: `trader_llama/biome/ice_caves[_baby].png` → `trader_llama/coat_{creamy,white,brown,gray}[_baby].png`.
  - Trader Llama gear: `trader_llama/gear[_baby]_<biome>.png` → `trader_llama/gear[_baby]_default.png`.
  - Regular Llama accessories: `llama/carpet_{adult,baby}.png` (dye-tinted) + `llama/chest_adult.png`.
