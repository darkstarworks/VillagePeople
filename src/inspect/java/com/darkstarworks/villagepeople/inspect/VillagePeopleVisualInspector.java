package com.darkstarworks.villagepeople.inspect;

import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.config.VillagePeopleConfigScreen;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.TraderLlama;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.CatVariant;
import net.minecraft.world.entity.animal.feline.CatVariants;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.CopperGolemState;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.illager.Illusioner;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Dev-only Fabric Client GameTest harness that launches a real Minecraft 26.4.1 client,
 * spawns every VillagePeople mob family, variant, and gameplay state on a clean showcase
 * stage, and captures high-resolution native framebuffer screenshots for visual inspection.
 */
public final class VillagePeopleVisualInspector implements FabricClientGameTest {
    private static final int SHOT_W = 1280;
    private static final int SHOT_H = 720;
    private final List<Entity> spawned = new ArrayList<>();
    private int groundY = -60;
    private Path outputDir;

    @Override
    public void runTest(ClientGameTestContext context) {
        String outProp = System.getProperty("villagepeople.inspect.output", "screenshots");
        this.outputDir = Path.of(outProp);

        VillagePeople.LOGGER.info(
                "[VisualInspector] Starting in-game inspection. Loaded models={}, generation={}, out={}",
                MobModelRegistry.modelCount(), MobModelRegistry.generation(), this.outputDir
        );

        if (MobModelRegistry.modelCount() < 57) {
            throw new IllegalStateException("Expected at least 57 loaded mob models, found " + MobModelRegistry.modelCount());
        }

        context.getInput().resizeWindow(SHOT_W, SHOT_H);
        context.runOnClient(mc -> {
            mc.options.fov().set(60);
            mc.options.renderDistance().set(4);
            mc.options.gamma().set(1.0);
        });

        try (TestSingleplayerContext sp = context.worldBuilder()
                .setUseConsistentSettings(true)
                .adjustSettings(state -> {
                    state.setName("VillagePeople_Showcase");
                    state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    state.setDifficulty(Difficulty.NORMAL);
                    state.setAllowCommands(true);
                    state.setGenerateStructures(false);
                    for (WorldCreationUiState.WorldTypeEntry entry : state.getNormalPresetList()) {
                        if (entry.preset() != null && entry.preset().is(WorldPresets.FLAT)) {
                            state.setWorldType(entry);
                            break;
                        }
                    }
                })
                .create()) {

            sp.getConnection().waitForChunksDownload();
            context.waitTicks(25);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                this.groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
                VillagePeople.LOGGER.info("[VisualInspector] Showcase groundY={}", this.groundY);
            });

            // Build clean daytime quartz showcase floor & freeze noon sun + clear weather
            sp.getServer().runCommand("time set 6000");
            sp.getServer().runCommand("weather clear 999999");
            buildStage(sp, Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.CONCRETE.lightGray().defaultBlockState());

            // Hide HUD for clean showcase renders
            context.getInput().pressKey(InputConstants.KEY_F1);
            context.waitTicks(3);

            // 1. Adult Villagers: Base + First 7 Professions (Levels 1-5)
            clearSpawned(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                spawnVillager(level, -5.6, 0.0, -18.0F, VillagerType.PLAINS, VillagerProfession.NONE, 1, false);
                spawnVillager(level, -4.0, 0.0, -14.0F, VillagerType.PLAINS, VillagerProfession.ARMORER, 1, false);
                spawnVillager(level, -2.4, 0.0, -10.0F, VillagerType.PLAINS, VillagerProfession.BUTCHER, 2, false);
                spawnVillager(level, -0.8, 0.0, -5.0F, VillagerType.PLAINS, VillagerProfession.CARTOGRAPHER, 3, false);
                spawnVillager(level, 0.8, 0.0, 5.0F, VillagerType.PLAINS, VillagerProfession.CLERIC, 4, false);
                spawnVillager(level, 2.4, 0.0, 10.0F, VillagerType.PLAINS, VillagerProfession.FARMER, 5, false);
                spawnVillager(level, 4.0, 0.0, 14.0F, VillagerType.PLAINS, VillagerProfession.FISHERMAN, 3, false);
                spawnVillager(level, 5.6, 0.0, 18.0F, VillagerType.PLAINS, VillagerProfession.FLETCHER, 4, false);
            });
            snap(context, sp, "01_villagers_professions_a", 0.0, groundY + 1.5, 7.6, 180.0F, 4.0F);

            // 2. Adult Villagers: Remaining 6 Professions + Nitwit + 3 Baby Villagers in front
            clearSpawned(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                spawnVillager(level, -4.8, -0.4, -16.0F, VillagerType.PLAINS, VillagerProfession.LEATHERWORKER, 2, false);
                spawnVillager(level, -3.2, -0.4, -10.0F, VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 5, false);
                spawnVillager(level, -1.6, -0.4, -5.0F, VillagerType.PLAINS, VillagerProfession.MASON, 3, false);
                spawnVillager(level, 0.0, -0.4, 0.0F, VillagerType.PLAINS, VillagerProfession.SHEPHERD, 2, false);
                spawnVillager(level, 1.6, -0.4, 5.0F, VillagerType.PLAINS, VillagerProfession.TOOLSMITH, 4, false);
                spawnVillager(level, 3.2, -0.4, 10.0F, VillagerType.PLAINS, VillagerProfession.WEAPONSMITH, 5, false);
                spawnVillager(level, 4.8, -0.4, 16.0F, VillagerType.PLAINS, VillagerProfession.NITWIT, 1, false);
                // Babies in foreground
                spawnVillager(level, -2.0, 1.8, -12.0F, VillagerType.PLAINS, VillagerProfession.NONE, 1, true);
                spawnVillager(level, 0.0, 1.8, 0.0F, VillagerType.DESERT, VillagerProfession.NONE, 1, true);
                spawnVillager(level, 2.0, 1.8, 12.0F, VillagerType.SNOW, VillagerProfession.NONE, 1, true);
            });
            snap(context, sp, "02_villagers_professions_b_and_babies", 0.0, groundY + 1.4, 7.6, 180.0F, 6.0F);

            // 3. All 7 Vanilla Biome Villagers
            clearSpawned(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                spawnVillager(level, -4.8, 0.0, -18.0F, VillagerType.PLAINS, VillagerProfession.NONE, 1, false);
                spawnVillager(level, -3.2, 0.0, -12.0F, VillagerType.DESERT, VillagerProfession.NONE, 1, false);
                spawnVillager(level, -1.6, 0.0, -6.0F, VillagerType.JUNGLE, VillagerProfession.NONE, 1, false);
                spawnVillager(level, 0.0, 0.0, 0.0F, VillagerType.SAVANNA, VillagerProfession.NONE, 1, false);
                spawnVillager(level, 1.6, 0.0, 6.0F, VillagerType.SNOW, VillagerProfession.NONE, 1, false);
                spawnVillager(level, 3.2, 0.0, 12.0F, VillagerType.SWAMP, VillagerProfession.NONE, 1, false);
                spawnVillager(level, 4.8, 0.0, 18.0F, VillagerType.TAIGA, VillagerProfession.NONE, 1, false);
            });
            snap(context, sp, "03_villager_biomes", 0.0, groundY + 1.5, 7.2, 180.0F, 4.0F);

            // 4. Zombie Villagers (Adult w/ armor + Baby) & Wandering Trader + Trader Llamas
            clearSpawned(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                HolderGetter.Provider lookup = level.registryAccess();

                // Adult Zombie Villager (Librarian + Iron Helmet & Sword to test vanilla armor + held item)
                spawnMob(level, EntityTypes.ZOMBIE_VILLAGER, -5.2, 0.0, -18.0F, z -> {
                    z.setVillagerData(Villager.createDefaultVillagerData()
                            .withType(lookup, VillagerType.PLAINS)
                            .withProfession(lookup, VillagerProfession.LIBRARIAN)
                            .withLevel(4));
                    z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                });
                // Adult Zombie Villager (Blacksmith/Armorer, no vanilla helmet so 3D visor is visible)
                spawnMob(level, EntityTypes.ZOMBIE_VILLAGER, -3.5, 0.0, -12.0F, z -> {
                    z.setVillagerData(Villager.createDefaultVillagerData()
                            .withType(lookup, VillagerType.TAIGA)
                            .withProfession(lookup, VillagerProfession.ARMORER)
                            .withLevel(3));
                    z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                });
                // Baby Zombie Villager (put a sun-blocking roof far above frame so it doesn't ignite in daylight)
                for (int sx = -7; sx <= -1; sx++) {
                    for (int sz = -2; sz <= 2; sz++) {
                        level.setBlock(new BlockPos(sx, groundY + 12, sz), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    }
                }
                spawnMob(level, EntityTypes.ZOMBIE_VILLAGER, -2.0, 0.9, -8.0F, z -> {
                    z.setBaby(true);
                    z.setVillagerData(Villager.createDefaultVillagerData()
                            .withType(lookup, VillagerType.SNOW)
                            .withProfession(lookup, VillagerProfession.NONE)
                            .withLevel(1));
                });
                // Wandering Trader front 3/4 + back-side 3/4 (to inspect backpack & lantern!)
                spawnMob(level, EntityTypes.WANDERING_TRADER, 0.0, 0.0, -25.0F, t -> {
                    t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.EMERALD));
                });
                spawnMob(level, EntityTypes.WANDERING_TRADER, 1.8, 0.0, 145.0F, t -> {});
                // Adult Trader Llama (angled 3/4) + Baby Trader Llama
                spawnMob(level, EntityTypes.TRADER_LLAMA, 3.8, 0.0, -32.0F, l -> {});
                spawnMob(level, EntityTypes.TRADER_LLAMA, 5.4, 0.7, -25.0F, l -> l.setBaby(true));
            });
            snap(context, sp, "04_zombies_traders_llamas", 0.0, groundY + 1.6, 8.2, 180.0F, 5.0F);

            // 5. Iron Golems (Healthy+Poppy, Cracked), Snow Golems (Pumpkin + Sheared), Allays (Idle, Holding, Dancing)
            clearSpawned(sp);
            final IronGolem[] poppyRef = new IronGolem[1];
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                // Remove high shade canopy used for zombie villager shot
                for (int sx = -7; sx <= -1; sx++) {
                    for (int sz = -2; sz <= 2; sz++) {
                        level.setBlock(new BlockPos(sx, groundY + 12, sz), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
                poppyRef[0] = spawnMob(level, EntityTypes.IRON_GOLEM, -5.2, 0.0, -20.0F, g -> {});
                spawnMob(level, EntityTypes.IRON_GOLEM, -2.6, 0.0, 15.0F, g -> g.setHealth(g.getMaxHealth() * 0.22F));
                spawnMob(level, EntityTypes.SNOW_GOLEM, 0.2, 0.0, -14.0F, sg -> sg.setPumpkin(true));
                spawnMob(level, EntityTypes.SNOW_GOLEM, 2.0, 0.0, 10.0F, sg -> sg.setPumpkin(false));
                spawnMobAtY(level, EntityTypes.ALLAY, 3.6, groundY + 0.9, 0.3, -15.0F, a -> {});
                spawnMobAtY(level, EntityTypes.ALLAY, 4.8, groundY + 0.9, 0.3, 0.0F, a -> a.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND)));
                spawnMobAtY(level, EntityTypes.ALLAY, 6.0, groundY + 0.9, 0.3, 15.0F, a -> a.setDancing(true));
            });
            context.waitTicks(3);
            sp.getServer().runOnServer(server -> {
                if (poppyRef[0] != null) {
                    poppyRef[0].offerFlower(true);
                }
            });
            snap(context, sp, "05_golems_and_allays", 0.3, groundY + 1.7, 8.6, 180.0F, 4.0F);

            // 6. Raiders & Illagers: Witch, Pillager (w/ Ominous Banner!), Vindicator (calm & axe), Evoker (casting), Illusioner (bow & casting)
            clearSpawned(sp);
            clearSurfaceDecor(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                HolderGetter<net.minecraft.world.level.block.entity.BannerPattern> patterns =
                        level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);

                spawnMob(level, EntityTypes.WITCH, -5.4, 0.0, -18.0F, w ->
                        w.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.POTION)));
                spawnMob(level, EntityTypes.PILLAGER, -3.6, 0.0, -14.0F, p -> {
                    p.setItemSlot(EquipmentSlot.HEAD, Raid.getOminousBannerInstance(patterns));
                    p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                    p.setChargingCrossbow(true);
                });
                spawnMob(level, EntityTypes.VINDICATOR, -1.8, 0.0, -8.0F, v -> {
                    v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                });
                spawnMob(level, EntityTypes.VINDICATOR, 0.0, 0.0, 0.0F, v -> {
                    v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    v.setAggressive(true);
                });
                spawnMob(level, EntityTypes.EVOKER, 1.8, 0.0, 8.0F, e -> setCastingSpell(e, "FANGS"));
                spawnMob(level, EntityTypes.ILLUSIONER, 3.6, 0.0, 14.0F, il -> {
                    il.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    il.setAggressive(true);
                });
                spawnMob(level, EntityTypes.ILLUSIONER, 5.4, 0.0, 20.0F, il -> setCastingSpell(il, "BLINDNESS"));
            });
            snap(context, sp, "06_raiders_and_illagers", 0.0, groundY + 1.6, 8.2, 180.0F, 4.0F);

            // 7. v3 Close-up Hero Shot: Ravager (3/4 view), Vex (normal + charging), Allay, Illusioner
            clearSpawned(sp);
            clearSurfaceDecor(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                spawnMob(level, EntityTypes.RAVAGER, -2.6, 0.0, -45.0F, r -> {});
                spawnMobAtY(level, EntityTypes.VEX, 0.5, groundY + 1.0, 0.4, -16.0F, vx -> {
                    vx.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                });
                spawnMobAtY(level, EntityTypes.VEX, 2.0, groundY + 1.0, 0.4, 8.0F, vx -> {
                    vx.setIsCharging(true);
                    vx.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                });
                spawnMobAtY(level, EntityTypes.ALLAY, 3.4, groundY + 1.0, 0.4, 18.0F, al -> {
                    al.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD));
                });
                spawnMob(level, EntityTypes.ILLUSIONER, 4.9, 0.0, 24.0F, il -> {
                    il.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    il.setAggressive(true);
                });
            });
            snap(context, sp, "07_v3_ravager_vex_allay_illusioner", 0.6, groundY + 1.7, 7.0, 180.0F, 5.0F);

            // 8. Gameplay States: Sleeping in Bed, Boat, Minecart, Water Swimming Tank, and Baby Face Close-up
            clearSpawned(sp);
            clearSurfaceDecor(sp);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                // Bed at x=-4, z=0..1
                BlockPos headPos = new BlockPos(-4, groundY, 0);
                BlockPos footPos = new BlockPos(-4, groundY, 1);
                BlockState bedHead = Blocks.BED.red().defaultBlockState()
                        .setValue(BedBlock.FACING, Direction.NORTH)
                        .setValue(BedBlock.PART, BedPart.HEAD);
                BlockState bedFoot = Blocks.BED.red().defaultBlockState()
                        .setValue(BedBlock.FACING, Direction.NORTH)
                        .setValue(BedBlock.PART, BedPart.FOOT);
                level.setBlock(headPos, bedHead, 3);
                level.setBlock(footPos, bedFoot, 3);
                Villager sleeper = spawnVillager(level, -4.0, 0.0, 0.0F, VillagerType.PLAINS, VillagerProfession.FARMER, 3, false);
                sleeper.startSleeping(headPos);

                // Boat at x=-1.2, z=0.5
                Boat boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
                if (boat != null) {
                    boat.snapTo(-1.2, groundY + 0.05, 0.5, 0.0F, 0.0F);
                    level.addFreshEntity(boat);
                    spawned.add(boat);
                    Villager boater = spawnVillager(level, -1.2, 0.5, 0.0F, VillagerType.PLAINS, VillagerProfession.FISHERMAN, 2, false);
                    boater.startRiding(boat, true, false);
                }

                // Minecart at x=1.5, z=0.5
                BlockPos railPos = new BlockPos(1, groundY, 0);
                level.setBlock(railPos, Blocks.RAIL.defaultBlockState(), 3);
                Minecart cart = EntityTypes.MINECART.create(level, EntitySpawnReason.COMMAND);
                if (cart != null) {
                    cart.snapTo(1.5, groundY + 0.08, 0.5, 0.0F, 0.0F);
                    level.addFreshEntity(cart);
                    spawned.add(cart);
                    Villager rider = spawnVillager(level, 1.5, 0.5, 0.0F, VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 5, false);
                    rider.startRiding(cart, true, false);
                }

                // Glass water tank at x=3..5, z=-1..1, y=groundY..groundY+2
                for (int x = 3; x <= 5; x++) {
                    for (int z = -1; z <= 1; z++) {
                        for (int dy = 0; dy <= 2; dy++) {
                            boolean border = (x == 3 || x == 5 || z == -1 || z == 1);
                            BlockPos p = new BlockPos(x, groundY + dy, z);
                            if (border) {
                                level.setBlock(p, Blocks.GLASS.defaultBlockState(), 3);
                            } else {
                                level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
                            }
                        }
                    }
                }
                Villager swimmer = spawnVillager(level, 4.5, 0.5, 0.0F, VillagerType.SWAMP, VillagerProfession.NONE, 1, false);
                swimmer.snapTo(4.5, groundY + 0.4, 0.5, 0.0F, 0.0F);
                swimmer.setYHeadRot(0.0F);
                swimmer.setYBodyRot(0.0F);
            });
            snap(context, sp, "08_gameplay_states_sleep_boat_cart_swim", 0.0, groundY + 1.8, 6.8, 180.0F, 12.0F);

            // Clean up bed/rail/tank blocks before night emissive shot
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                for (int x = -6; x <= 6; x++) {
                    for (int z = -2; z <= 2; z++) {
                        for (int dy = 0; dy <= 3; dy++) {
                            level.setBlock(new BlockPos(x, groundY + dy, z), Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
            });

            // 9. Nighttime Emissive Glow Showcase (Midnight on dark deepslate floor)
            clearSpawned(sp);
            sp.getServer().runCommand("time set 18000");
            buildStage(sp, Blocks.DEEPSLATE_TILES.defaultBlockState(), Blocks.CONCRETE.black().defaultBlockState());
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                HolderGetter.Provider lookup = level.registryAccess();

                spawnMob(level, EntityTypes.IRON_GOLEM, -5.6, 0.0, -20.0F, g -> {});
                spawnMob(level, EntityTypes.ZOMBIE_VILLAGER, -3.7, 0.0, -14.0F, z -> {
                    z.setVillagerData(Villager.createDefaultVillagerData()
                            .withType(lookup, VillagerType.PLAINS)
                            .withProfession(lookup, VillagerProfession.CLERIC)
                            .withLevel(5));
                });
                spawnVillager(level, -2.2, 0.0, -8.0F, VillagerType.PLAINS, VillagerProfession.CLERIC, 5, false);
                spawnMob(level, EntityTypes.WITCH, -0.8, 0.0, -4.0F, w -> {});
                spawnMob(level, EntityTypes.WANDERING_TRADER, 0.6, 0.0, 145.0F, t -> {});
                spawnMob(level, EntityTypes.SNOW_GOLEM, 2.0, 0.0, 6.0F, sg -> sg.setPumpkin(true));
                spawnMob(level, EntityTypes.EVOKER, 3.4, 0.0, 12.0F, e -> setCastingSpell(e, "FANGS"));
                spawnMob(level, EntityTypes.ILLUSIONER, 4.8, 0.0, 16.0F, il -> setCastingSpell(il, "BLINDNESS"));
                spawnMob(level, EntityTypes.RAVAGER, -1.8, -2.8, -22.0F, r -> {});
                spawnMobAtY(level, EntityTypes.VEX, 0.8, groundY + 1.4, 0.6, 0.0F, vx -> vx.setIsCharging(true));
                spawnMobAtY(level, EntityTypes.ALLAY, 2.3, groundY + 1.4, 0.6, 12.0F, al -> {});
            });
            snap(context, sp, "09_night_emissives", 0.0, groundY + 1.8, 8.2, 180.0F, 6.0F);

            // Restore daytime + HUD, then screenshot all 3 tabs of VillagePeopleConfigScreen
            sp.getServer().runCommand("time set 6000");
            context.getInput().pressKey(InputConstants.KEY_F1);
            context.waitTicks(3);

            context.runOnClient(mc -> VillagePeopleConfigScreen.open(mc));
            context.waitForScreen(VillagePeopleConfigScreen.class);
            context.waitTicks(4);
            takeShot(context, "10_config_tab_friendly");

            context.clickScreenButton("tab.villagepeople.raiders");
            context.waitTicks(4);
            takeShot(context, "11_config_tab_raiders");

            context.clickScreenButton("tab.villagepeople.features");
            context.waitTicks(4);
            takeShot(context, "12_config_tab_features");

            // Close screen cleanly
            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.waitTicks(2);

            // 13. Close-up Villager & Baby Relaxed Eyes + Live Sound/Event Expression Showcase
            clearSpawned(sp);
            buildStage(sp, Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.CONCRETE.lightGray().defaultBlockState());
            context.getInput().pressKey(InputConstants.KEY_F1);
            context.waitTicks(2);
            final Villager[] exprRef = new Villager[6];
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                // 0: Calm resting | 1: Happy (VILLAGER_YES + sparkles) | 2: Curious (VILLAGER_TRADE cocked brow)
                // 3: Annoyed (VILLAGER_NO + angry clouds) | 4: Working (WORK_LIBRARIAN) | 5: Startled (Raid sweat 42)
                exprRef[0] = spawnVillager(level, -3.5, 0.0, -8.0F, VillagerType.PLAINS, VillagerProfession.NONE, 1, false);
                exprRef[1] = spawnVillager(level, -2.1, 0.0, -4.0F, VillagerType.PLAINS, VillagerProfession.FARMER, 5, false);
                exprRef[2] = spawnVillager(level, -0.7, 0.0, 0.0F, VillagerType.PLAINS, VillagerProfession.CARTOGRAPHER, 3, false);
                exprRef[3] = spawnVillager(level, 0.7, 0.0, 0.0F, VillagerType.PLAINS, VillagerProfession.BUTCHER, 2, false);
                exprRef[4] = spawnVillager(level, 2.1, 0.0, 4.0F, VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 4, false);
                exprRef[5] = spawnVillager(level, 3.5, 0.0, 8.0F, VillagerType.SNOW, VillagerProfession.NONE, 1, false);
                // Two relaxed babies right in foreground for eye close-up
                spawnVillager(level, -1.1, 1.35, -6.0F, VillagerType.PLAINS, VillagerProfession.NONE, 1, true);
                spawnVillager(level, 1.1, 1.35, 6.0F, VillagerType.DESERT, VillagerProfession.NONE, 1, true);
            });
            // Position camera first, wait for spawn packets, then fire real live sound & entity-event packets!
            sp.getServer().runOnServer(server -> {
                ServerPlayer player = sp.getConnection().getServerPlayer();
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(server.overworld(), 0.0, groundY + 1.45, 5.2, Set.of(), 180.0F, 4.0F, true);
            });
            sp.getConnection().waitForClientboundPackets();
            context.waitTicks(6);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                if (exprRef[1] != null) {
                    level.playSound(null, exprRef[1].getX(), exprRef[1].getY(), exprRef[1].getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
                    level.broadcastEntityEvent(exprRef[1], (byte) 14);
                }
                if (exprRef[2] != null) {
                    level.playSound(null, exprRef[2].getX(), exprRef[2].getY(), exprRef[2].getZ(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                }
                if (exprRef[3] != null) {
                    level.playSound(null, exprRef[3].getX(), exprRef[3].getY(), exprRef[3].getZ(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
                    level.broadcastEntityEvent(exprRef[3], (byte) 13);
                }
                if (exprRef[4] != null) {
                    level.playSound(null, exprRef[4].getX(), exprRef[4].getY(), exprRef[4].getZ(), SoundEvents.VILLAGER_WORK_LIBRARIAN, SoundSource.NEUTRAL, 1.0F, 1.0F);
                }
                if (exprRef[5] != null) {
                    level.broadcastEntityEvent(exprRef[5], (byte) 42);
                }
            });
            sp.getConnection().waitForClientboundPackets();
            context.waitTicks(8);
            takeShot(context, "13_villager_expressions_closeup");

            // 14. v4 Mob Showcase: Copper Golems (all 4 oxidation stages + poppy antenna + item), Village Cats (collars/bells/sitting/kitten), Regular Llamas (carpets + chests)
            clearSpawned(sp);
            clearSurfaceDecor(sp);
            buildStage(sp, Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.CONCRETE.lightGray().defaultBlockState());
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                HolderGetter<CatVariant> catLookup = level.registryAccess().lookupOrThrow(Registries.CAT_VARIANT);

                // Back-left row: All 4 Copper Golem oxidation stages (Unaffected w/ copper ingot & poppy on antenna, Exposed back view, Weathered, Oxidized)
                spawnMob(level, EntityTypes.COPPER_GOLEM, -5.2, -0.4, -22.0F, cg -> {
                    cg.setWeatherState(WeatheringCopper.WeatherState.UNAFFECTED);
                    cg.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COPPER_INGOT));
                    cg.setItemSlot(CopperGolem.EQUIPMENT_SLOT_ANTENNA, new ItemStack(Items.POPPY));
                });
                spawnMob(level, EntityTypes.COPPER_GOLEM, -3.7, -0.4, 152.0F, cg -> {
                    cg.setWeatherState(WeatheringCopper.WeatherState.EXPOSED);
                });
                spawnMob(level, EntityTypes.COPPER_GOLEM, -2.2, -0.4, -12.0F, cg -> {
                    cg.setWeatherState(WeatheringCopper.WeatherState.WEATHERED);
                    cg.setState(CopperGolemState.GETTING_ITEM);
                });
                spawnMob(level, EntityTypes.COPPER_GOLEM, -0.8, -0.4, 14.0F, cg -> {
                    cg.setWeatherState(WeatheringCopper.WeatherState.OXIDIZED);
                });

                // Front-center row: Village Cats (Tabby standing + red collar/bell, Siamese sitting + cyan collar/bell, White heterochromia + purple collar, Calico kitten + lime collar)
                spawnMob(level, EntityTypes.CAT, -2.8, 1.5, -28.0F, c -> {
                    c.setComponent(DataComponents.CAT_VARIANT, catLookup.getOrThrow(CatVariants.TABBY));
                    c.setTame(true, false);
                    c.setComponent(DataComponents.CAT_COLLAR, DyeColor.RED);
                });
                spawnMob(level, EntityTypes.CAT, -1.2, 1.5, -14.0F, c -> {
                    c.setComponent(DataComponents.CAT_VARIANT, catLookup.getOrThrow(CatVariants.SIAMESE));
                    c.setTame(true, false);
                    c.setComponent(DataComponents.CAT_COLLAR, DyeColor.CYAN);
                    c.setInSittingPose(true);
                });
                spawnMob(level, EntityTypes.CAT, 0.3, 1.5, 16.0F, c -> {
                    c.setComponent(DataComponents.CAT_VARIANT, catLookup.getOrThrow(CatVariants.WHITE));
                    c.setTame(true, false);
                    c.setComponent(DataComponents.CAT_COLLAR, DyeColor.PURPLE);
                });
                spawnMob(level, EntityTypes.CAT, 1.7, 1.5, 24.0F, c -> {
                    c.setBaby(true);
                    c.setComponent(DataComponents.CAT_VARIANT, catLookup.getOrThrow(CatVariants.CALICO));
                    c.setTame(true, false);
                    c.setComponent(DataComponents.CAT_COLLAR, DyeColor.LIME);
                });

                // Right side: Regular Llamas (Adult w/ red carpet + oak caravan chests, Adult w/ cyan carpet, Baby w/ yellow carpet)
                spawnMob(level, EntityTypes.LLAMA, 2.2, -0.5, -36.0F, l -> {
                    l.setComponent(DataComponents.LLAMA_VARIANT, Llama.Variant.BROWN);
                    l.setChest(true);
                    l.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.CARPET.red()));
                });
                spawnMob(level, EntityTypes.LLAMA, 4.1, -0.5, -26.0F, l -> {
                    l.setComponent(DataComponents.LLAMA_VARIANT, Llama.Variant.WHITE);
                    l.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.CARPET.cyan()));
                });
                spawnMob(level, EntityTypes.LLAMA, 5.5, 0.9, -22.0F, l -> {
                    l.setBaby(true);
                    l.setComponent(DataComponents.LLAMA_VARIANT, Llama.Variant.CREAMY);
                    l.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.CARPET.yellow()));
                });
            });
            snap(context, sp, "14_v4_copper_golems_cats_llamas", 0.2, groundY + 1.5, 7.6, 180.0F, 7.0F);

            // 15. Biome Raid Patrol Live Showcase via /fillbiome (Snowy Plains winter raid patrol!)
            clearSpawned(sp);
            clearSurfaceDecor(sp);
            sp.getServer().runCommand("fillbiome -12 " + (groundY - 4) + " -12 12 " + (groundY + 16) + " 12 minecraft:snowy_plains");
            buildStage(sp, Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState());
            context.waitTicks(4);
            sp.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                HolderGetter<net.minecraft.world.level.block.entity.BannerPattern> patterns =
                        level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
                spawnMob(level, EntityTypes.WITCH, -3.2, 0.0, -16.0F, w ->
                        w.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.POTION)));
                spawnMob(level, EntityTypes.PILLAGER, -1.1, 0.0, -8.0F, p -> {
                    p.setItemSlot(EquipmentSlot.HEAD, Raid.getOminousBannerInstance(patterns));
                    p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                    p.setChargingCrossbow(true);
                });
                spawnMob(level, EntityTypes.VINDICATOR, 1.1, 0.0, 8.0F, v -> {
                    v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    v.setAggressive(true);
                });
                spawnMob(level, EntityTypes.EVOKER, 3.2, 0.0, 16.0F, e -> setCastingSpell(e, "FANGS"));
            });
            snap(context, sp, "15_biome_raid_patrols_snow", 0.0, groundY + 1.5, 6.8, 180.0F, 5.0F);
            clearSpawned(sp);
        }

        VillagePeople.LOGGER.info("[VisualInspector] Completed all 15 in-game inspection screenshots in {}", this.outputDir);
    }

    private void buildStage(TestSingleplayerContext sp, BlockState floor, BlockState backdrop) {
        sp.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (int x = -12; x <= 12; x++) {
                for (int z = -8; z <= 12; z++) {
                    level.setBlock(new BlockPos(x, groundY - 1, z), floor, 3);
                }
                for (int dy = 0; dy <= 7; dy++) {
                    level.setBlock(new BlockPos(x, groundY + dy, -7), backdrop, 3);
                }
            }
        });
    }

    private Villager spawnVillager(
            ServerLevel level,
            double x,
            double z,
            float yaw,
            ResourceKey<VillagerType> type,
            ResourceKey<VillagerProfession> profession,
            int badgeLevel,
            boolean baby
    ) {
        HolderGetter.Provider lookup = level.registryAccess();
        return spawnMob(level, EntityTypes.VILLAGER, x, z, yaw, v -> {
            v.setBaby(baby);
            v.setVillagerData(Villager.createDefaultVillagerData()
                    .withType(lookup, type)
                    .withProfession(lookup, profession)
                    .withLevel(badgeLevel));
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setCastingSpell(SpellcasterIllager illager, String spellName) {
        try {
            Class<? extends Enum> spellClass = (Class<? extends Enum>)
                    Class.forName("net.minecraft.world.entity.monster.illager.SpellcasterIllager$IllagerSpell");
            Object spell = Enum.valueOf(spellClass, spellName);
            SpellcasterIllager.class.getMethod("setIsCastingSpell", spellClass).invoke(illager, spell);
        } catch (ReflectiveOperationException e) {
            VillagePeople.LOGGER.warn("[VisualInspector] Could not set spell {}: {}", spellName, e.getMessage());
        }
    }

    private <T extends Mob> T spawnMob(
            ServerLevel level,
            EntityType<T> type,
            double x,
            double z,
            float yaw,
            Consumer<T> configure
    ) {
        return spawnMobAtY(level, type, x, groundY, z, yaw, configure);
    }

    private <T extends Mob> T spawnMobAtY(
            ServerLevel level,
            EntityType<T> type,
            double x,
            double y,
            double z,
            float yaw,
            Consumer<T> configure
    ) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            throw new IllegalStateException("Failed to create entity: " + type);
        }
        mob.snapTo(x, y, z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.setPermanentlyInvulnerable(true);
        mob.setPersistenceRequired();
        configure.accept(mob);
        level.addFreshEntity(mob);
        this.spawned.add(mob);
        return mob;
    }

    private void clearSpawned(TestSingleplayerContext sp) {
        sp.getServer().runOnServer(server -> {
            for (Entity e : this.spawned) {
                if (!e.isRemoved()) {
                    e.discard();
                }
            }
            this.spawned.clear();
        });
    }

    private void clearSurfaceDecor(TestSingleplayerContext sp) {
        sp.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (int x = -8; x <= 8; x++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos p = new BlockPos(x, groundY, z);
                    if (level.getBlockState(p).is(Blocks.SNOW)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        });
    }

    private void snap(
            ClientGameTestContext context,
            TestSingleplayerContext sp,
            String name,
            double camX,
            double camY,
            double camZ,
            float yaw,
            float pitch
    ) {
        sp.getServer().runOnServer(server -> {
            ServerPlayer player = sp.getConnection().getServerPlayer();
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(server.overworld(), camX, camY, camZ, Set.of(), yaw, pitch, true);
        });
        sp.getConnection().waitForClientboundPackets();
        context.waitTicks(12);
        context.runOnClient(mc -> {
            if (mc.player != null) {
                mc.player.setYRot(yaw);
                mc.player.setXRot(pitch);
                mc.player.yRotO = yaw;
                mc.player.xRotO = pitch;
                mc.player.setYHeadRot(yaw);
            }
        });
        context.waitTicks(6);
        takeShot(context, name);
    }

    private void takeShot(ClientGameTestContext context, String name) {
        Path saved = context.takeScreenshot(
                TestScreenshotOptions.of(name)
                        .disableCounterPrefix()
                        .withSize(SHOT_W, SHOT_H)
                        .withDestinationDir(this.outputDir)
        );
        VillagePeople.LOGGER.info("[VisualInspector] Saved screenshot: {}", saved);
    }
}
