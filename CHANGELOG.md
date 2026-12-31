# Changelog

All notable changes to VillagePeople are documented in this file.
The format follows [Common Changelog](https://common-changelog.org/) (with an Unreleased section) and [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.0.0] - 2026-12-31

*First full release, with fixes for armor, textures and animations.*

### Changed
- Take off a villager's biome hat when their job already gives them one.
- Hide hats and clothes of zombie villagers under the helmet or chestplate they wear.
- Explain every setting in plain words.

### Fixed
- Keep armor on zombie villagers in place while they walk, attack and ride, including on babies.
- Fill in the missing colors on the backs of hats, scarves, coats and backpacks.
- Give cats two separate eyes instead of one white bar across the face.
- Let allays hold their item in their hands instead of in front of them.
- Keep the open mouth of a biting ravager out of the ground.
- Keep feet from sticking out of minecarts.
- Stop the glowing wrists of evokers and illusioners from flickering while they cast a spell.
- Keep the cleric's collar from cutting through the back of the head.

## [0.3.0] - 2026-12-30

*One download for Fabric and NeoForge on every supported Minecraft version.*

### Changed
- Ship one jar for Fabric and NeoForge on Minecraft 1.21.1, 1.21.11, 26.1 and 26.4.1.
- Keep a settings file the mod can't read as `villagepeople-client.json.broken` before making a new one.
- Warn in the log when your settings can't be saved.

### Added
- Show villagers and wandering traders in their trading pose while you trade with them.

### Fixed
- Show the axe swing of attacking vindicators on Minecraft 1.21.11 and newer.
- Keep the settings open after typing `/villagepeople config`.
- Stop vex and allay wings from flickering when they change speed.
- Let allays raise their arms smoothly when you hand them an item.
- Let baby cats and cats with the royal voice react to their own sounds on Minecraft 26.1 and newer.
- Let copper golems react when they pick up an item.
- Turn the heads of mobs that ride other mobs the right way on Minecraft 1.21.1.
- Stop the Fabric 1.21.1 jar from loading on newer versions it doesn't support.

## [0.2.0] - 2026-12-29

*Adds twelve more mobs, and faces that react to what happens around them.*

### Changed
- Give villagers, baby villagers and wandering traders calmer, more natural eyes.
- Split the settings into three tabs: Village & Allies, Raiders, and Visuals & Effects.

### Added
- Add new models for witches, pillagers, vindicators, evokers, illusioners, ravagers and vexes.
- Add new models for snow golems, allays, cats and llamas, including kittens and baby llamas.
- Add new models for copper golems in all four oxidation stages, on Minecraft 1.21.11 and newer.
- Show cat collars and llama carpets in the dye color you picked.
- Dress raiders and witches for the biome they are in, such as snow and ice caves.
- Let mobs react with their face to sounds, hearts, angry clouds and raids, on any server.
- Give villagers small habits that fit their job, and let baby villagers hop.
- Add settings to turn off sound reactions, glowing ravager eyes, and the glow of vexes and allays.
- Open the settings from Mod Menu on Fabric.

### Fixed
- Put the poppy in the iron golem's hand.
- Show the cracks on damaged iron golems correctly on Minecraft 26.4.
- Turn raised arms outward for evokers, illusioners, vindicators and vexes.
- Keep the legs of mobs in a minecart inside the cart.
- Move armor and worn heads along with the mob on Minecraft 1.21.1.

## [0.1.0] - 2026-12-27

*First release.*

### Added
- Add new models and animations for villagers, zombie villagers, wandering traders, trader llamas and iron golems.
- Show each villager's job with its own outfit, and their trading level with a badge.
- Dress villagers for their biome, including ice caves.
- Turn any mob on or off in the settings, or with `/villagepeople config`.
- Load changed models and textures from resource packs with F3+T.
- Support Fabric and NeoForge on Minecraft 1.21.1, 1.21.11, 26.1 and 26.4.1.
