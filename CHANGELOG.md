# Changelog

All notable changes to **VillagePeople** are documented in this file.

## [0.2.0] - 2026-12-29

### Added
- **v2 Village & Raid Mobs:** Clean-room 3D models, shaded pixel-art textures, emissive layers, and procedural animations for **Witches**, **Pillagers**, **Vindicators**, **Evokers**, and **Snow Golems** (including carved glowing Jack-o'-Lantern, sheared carrot-nosed snowman face, and `ice_caves` frost variant).
- **v3 Raid & Companion Mobs:** Clean-room 3D models, textures, emissive passes, and procedural animations for **Ravagers** (curved 2-segment horns, armored saddle/greaves, neck-lunging bite, roaring jaw, stun droop, `ice_caves` variant), **Vexes** (swept twin-tier feathered wings, steel-blue & crimson charging states), **Allays** (luminous wings/core, dancing sway, celebratory 360° spin, dual-arm item cradling), and **Illusioners** (midnight sorcerer hood, arrow quiver, bow aiming, spellcasting cuffs, mirror-clone support).
- **v4 Village Roster (17 Total Mob Families):**
  - **Copper Golems (`1.21.11+`):** Sculpted hammered-copper clockwork rig across all 4 oxidation stages (`unaffected`, `exposed`, `weathered`, `oxidized`) with oxidation-responsive walk speed, spinning lightning-rod antenna (carrying placed flowers/blocks), rotating back windup gear, chest-sorting poses, and glowing patina eyes.
  - **Village Cats (Adult & Baby):** Sculpted feline rigs across all 11 vanilla breeds plus a frosted `ice_caves` Snow Lynx variant (with emissive ice-blue eyes), articulated ears & 2-segment tail, stalking crouch, proud sitting, curled sleeping, and modular 16-color dyeable 3D leather collars with untinted swinging golden village bells.
  - **Regular Llamas (Adult & Baby):** Sculpted llama rigs with dynamic 16-color dyeable 3D woven wool carpets, oak-and-iron caravan storage chests, and spit-recoil + aggressive ear-pin animations.
- **Biome Raid Patrols & Ambient Character Quirks:** Added cold `snow`, `ice_caves`, `desert`, and `swamp` biome outfits (+ matching emissive runes/vials) for Pillagers, Vindicators, Evokers, and Witches; added profession-specific villager idle quirks (Librarian, Cleric, Blacksmiths, Farmer, Cartographer, Nitwit), playful Baby Villager idle hops, Llama spit-recoil & ear-pin, Pillager crossbow firing recoil (`item.crossbow.shoot`), and dramatic Evoker/Illusioner spellcasting cloak surge.
- **Client-Side Sound & Entity-Event Facial Reactions:** Added `ClientReactionTracker` and `ClientPacketListenerMixin` listening to vanilla villager/trader/cat/llama/copper-golem/raid sounds and synced entity events (`12` hearts, `13` angry clouds, `14` happy sparkles, `42` raid sweat) to drive happy half-lidded eye squints, curious asymmetric cocked eyebrows + head tilt, annoyed V-furrows, talking nose wiggles, focused workstation nods, and startled raid glances on any multiplayer server.
- **3-Tab Pure-Vanilla Config GUI & Power Toggles:** Upgraded `VillagePeopleConfigScreen` to *Village & Allies* (10 toggles), *Raiders* (7 toggles), and *Visuals & Effects* (10 toggles, including independent toggles for *Sound Reactions*, *Ravager Emissives*, and *Spirit Glow*) with zero external library dependencies.
- **Resource-Pack Author Guide:** Added [`docs/RESOURCE_PACKS.md`](docs/RESOURCE_PACKS.md) documenting all 57 model paths, required animation bone names, emissive & dynamic dye conventions, biome texture fallback chains, and live `F3+T` Blockbench hot-reloading.
- **Optional Fabric Mod Menu Integration:** Added compile-only `ModMenuApi` entrypoint on Fabric so Mod Menu users get a direct **Mods → VillagePeople → Configure** button while keeping zero external runtime dependencies.
- **Automated In-Game Visual Inspector (`:26.4.1-fabric:runClientInspect`):** Dev-only Fabric Client GameTest harness that launches live Minecraft 26.4.1 Vulkan and captures a 13-shot gallery covering all 14 mob families, live gameplay states, nighttime emissives, sound/event reactions, and all 3 config tabs.
- **Release Automation:** Added tag-triggered GitHub Release workflow (`.github/workflows/release.yml`) building, testing, auditing, and attaching all 8 multi-version jars.

### Changed & Fixed
- **Relaxed Villager, Baby Villager & Wandering Trader Eyes:** Reworked `face_villager` and `face_baby` from `2×2` stark-white sclera to natural `2×1` warm sockets with upper-lid creases, full-height shaded irises, grounded expressive eyebrows, and re-centered Librarian spectacles, Cartographer monocle, and Weaponsmith eyepatch.
- **Iron Golem Poppy & Vulkan Crackiness Fixes:** Centered the offered poppy inside the Iron Golem's outstretched fist (`right_arm` local coords) and ordered crackiness (`collector.order(1)`) and emissives (`collector.order(2)`) deterministically on Vulkan.
- **Raised Combat/Casting Arm Roll & Seated Minecart Legs:** Fixed inverted Z-roll on raised arms for casting Evokers/Illusioners, attacking Vindicators, and charging Vexes, and tucked seated minecart legs inside the cart walls.
- **NeoForge 26.4+ Manifest:** Switched `neoforge.mods.toml` to `iconFile` on Minecraft `>=26.4` (keeping `logoFile` on `<=26.1` / `1.21.x`) for zero startup warnings.
- **1.21.1 Legacy Layer Parity:** Synced vanilla `this.model.setupAnim(...)` before non-conflicting layers (`HumanoidArmorLayer`, `CustomHeadLayer`) on `1.21.1`.

## [0.1.0] - 2026-12-27

### Added
- Initial 100% clean-room, zero-dependency, client-side multi-version scaffold across **8 Stonecutter targets** (`26.4.1`, `26.1`, `1.21.11`, `1.21.1` × Fabric & NeoForge).
- **v1 Mobs:** Adult & Baby Villagers (all 13 3D profession gear sets, Nitwit slouch coat, 5-tier 3D rank badges, 8 biome outfits incl. `ice_caves`), Adult & Baby Zombie Villagers, Wandering Traders, Adult & Baby Trader Llamas, and Iron Golems.
- Hot-reloadable JSON mob model loader (`F3+T`), Blockbench `.bbmodel` exporter (`tools/bbmodel_export.py`), software 3D preview renderer, pure-vanilla config GUI, `/villagepeople config|reload|status`, and non-conflicting vanilla/modded `RenderLayer` preservation.
