package com.darkstarworks.villagepeople.render;

import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.animation.CatAnimator;
import com.darkstarworks.villagepeople.animation.CopperGolemAnimator;
import com.darkstarworks.villagepeople.animation.HumanoidBodyAnimator;
import com.darkstarworks.villagepeople.animation.IllagerAnimator;
import com.darkstarworks.villagepeople.animation.IronGolemAnimator;
import com.darkstarworks.villagepeople.animation.RavagerAnimator;
import com.darkstarworks.villagepeople.animation.SnowGolemAnimator;
import com.darkstarworks.villagepeople.animation.SpiritAnimator;
import com.darkstarworks.villagepeople.animation.TraderLlamaAnimator;
import com.darkstarworks.villagepeople.config.VillagePeopleConfig;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.AllayRenderer;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.client.renderer.entity.EvokerRenderer;
import net.minecraft.client.renderer.entity.IllusionerRenderer;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.LlamaRenderer;
import net.minecraft.client.renderer.entity.PillagerRenderer;
import net.minecraft.client.renderer.entity.RavagerRenderer;
import net.minecraft.client.renderer.entity.SnowGolemRenderer;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.VindicatorRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.entity.WitchRenderer;
import net.minecraft.client.renderer.entity.ZombieVillagerRenderer;
import net.minecraft.client.renderer.entity.layers.CatCollarLayer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.LlamaDecorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SnowGolemHeadLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.layers.WitchItemLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Crackiness;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.CopperGolemRenderer;
import net.minecraft.client.renderer.entity.layers.BlockDecorationLayer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.state.AllayRenderState;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
import net.minecraft.client.renderer.entity.state.EvokerRenderState;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.IllusionerRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
import net.minecraft.client.renderer.entity.state.SnowGolemRenderState;
import net.minecraft.client.renderer.entity.state.VexRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.entity.state.WitchRenderState;
import net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
//? if >=26.1 {
import net.minecraft.util.LightCoordsUtil;
//?} else {
/*import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.Blocks;
*///?}
//?} else {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
*///?}

/**
 * Central client render dispatcher hooking into {@link LivingEntityRenderer}.
 * Submits pure vanilla {@link VillagePeopleModel} ({@code ModelPart}) trees via
 * {@code SubmitNodeCollector} (1.21.11+) or {@code MultiBufferSource} (1.21.1) for
 * full Sodium, Iris shader, and Minecraft 26.4 Vulkan compatibility.
 */
public final class VillagePeopleRenderDispatcher {
    private VillagePeopleRenderDispatcher() {}

    //? if >=1.21.11 {
    public static boolean trySubmit(
            LivingEntityRenderer<?, ?, ?> renderer,
            LivingEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        if (MobModelRegistry.modelCount() == 0) {
            return false;
        }
        VillagePeopleState vp = VillagePeopleStateHolder.of(state);
        VillagePeopleConfig cfg = VillagePeople.config();

        if (renderer instanceof VillagerRenderer && state instanceof VillagerRenderState villagerState) {
            return cfg.enableVillagers && submitVillager(villagerState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof ZombieVillagerRenderer && state instanceof ZombieVillagerRenderState zombieState) {
            return cfg.enableZombieVillagers && submitZombieVillager(zombieState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof WanderingTraderRenderer && state instanceof VillagerRenderState traderState) {
            return cfg.enableWanderingTrader && submitWanderingTrader(traderState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof LlamaRenderer && state instanceof LlamaRenderState llamaState) {
            if (llamaState.isTraderLlama) {
                return cfg.enableTraderLlama && submitTraderLlama(llamaState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
            }
            return cfg.enableLlama && submitRegularLlama(llamaState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof IronGolemRenderer && state instanceof IronGolemRenderState golemState) {
            return cfg.enableIronGolem && submitIronGolem(golemState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof CopperGolemRenderer && state instanceof CopperGolemRenderState copperState) {
            return cfg.enableCopperGolem && submitCopperGolem(copperState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof CatRenderer && state instanceof CatRenderState catState) {
            return cfg.enableCat && submitCat(catState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof WitchRenderer && state instanceof WitchRenderState witchState) {
            return cfg.enableWitch && submitWitch(witchState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof PillagerRenderer && state instanceof IllagerRenderState illagerState) {
            return cfg.enablePillager && submitIllager("pillager", false, true, illagerState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof VindicatorRenderer && state instanceof IllagerRenderState illagerState) {
            return cfg.enableVindicator && submitIllager("vindicator", false, vp.aggressive, illagerState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof EvokerRenderer && state instanceof EvokerRenderState evokerState) {
            return cfg.enableEvoker && submitIllager("evoker", true, vp.castingSpell, evokerState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof IllusionerRenderer && state instanceof IllusionerRenderState illusionerState) {
            return cfg.enableIllusioner && submitIllager("illusioner", true, vp.castingSpell || vp.aggressive || vp.illagerArmPose != VillagePeopleState.IllagerArmPose.CROSSED, illusionerState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof SnowGolemRenderer && state instanceof SnowGolemRenderState snowState) {
            return cfg.enableSnowGolem && submitSnowGolem(snowState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof RavagerRenderer && state instanceof RavagerRenderState ravagerState) {
            return cfg.enableRavager && submitRavager(ravagerState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof VexRenderer && state instanceof VexRenderState vexState) {
            return cfg.enableVex && submitVex(vexState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (renderer instanceof AllayRenderer && state instanceof AllayRenderState allayState) {
            return cfg.enableAllay && submitAllay(allayState, vp, poseStack, collector, bodyVisible, translucent, overlayCoords, tintColor);
        }
        return false;
    }

    private static boolean submitVillager(
            VillagerRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "villager/baby" : "villager/adult";
        VillagePeopleModel<LivingEntityRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "villager", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.VILLAGER
        );
        if (baseModel == null) {
            return false;
        }

        Identifier baseTex = resolveFirstTexture(
                cfg.enableBiomeVariants && vp.baby ? "textures/entity/villager/biome/" + vp.villagerType + "_baby.png" : null,
                cfg.enableBiomeVariants ? "textures/entity/villager/biome/" + vp.villagerType + ".png" : null,
                vp.baby ? "textures/entity/villager/villager_baby.png" : null,
                "textures/entity/villager/villager_base.png"
        );
        if (baseTex == null) {
            return false;
        }

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableBiomeVariants) {
            String biomeGearId = vp.baby ? vp.villagerType + "_baby" : vp.villagerType;
            String biomeModelKey = "villager/biome/" + biomeGearId;
            Identifier biomeGearTex = resolveFirstTexture(
                    "textures/entity/villager/biome/" + biomeGearId + "_gear.png",
                    "textures/entity/villager/biome/" + vp.villagerType + "_gear.png"
            );
            submitModularAttachment(
                    biomeModelKey, "villager", HumanoidBodyAnimator.VILLAGER,
                    state, poseStack, collector, biomeGearTex,
                    "textures/entity/villager/biome/" + biomeGearId + "_gear_emissive.png",
                    bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
            );
        }

        if (!vp.baby && cfg.enableProfessionGear) {
            if (vp.hasProfessionGear()) {
                String profKey = "villager/profession/" + vp.profession;
                Identifier profTex = resolveFirstTexture("textures/entity/villager/profession/" + vp.profession + ".png");
                submitModularAttachment(
                        profKey, "villager", HumanoidBodyAnimator.VILLAGER,
                        state, poseStack, collector, profTex,
                        "textures/entity/villager/profession/" + vp.profession + "_emissive.png",
                        bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
                );
                if (cfg.enableProfessionLevelBadges) {
                    String lvl = levelTextureSlug(vp.professionLevel);
                    Identifier badgeTex = resolveFirstTexture("textures/entity/villager/level/" + lvl + ".png");
                    submitModularAttachment(
                            "villager/level_badge", "villager", HumanoidBodyAnimator.VILLAGER,
                            state, poseStack, collector, badgeTex,
                            "textures/entity/villager/level/" + lvl + "_emissive.png",
                            bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
                    );
                }
            } else if (vp.isNitwit()) {
                Identifier nitwitTex = resolveFirstTexture("textures/entity/villager/profession/nitwit.png");
                submitModularAttachment(
                        "villager/profession/nitwit", "villager", HumanoidBodyAnimator.VILLAGER,
                        state, poseStack, collector, nitwitTex,
                        null,
                        bodyVisible, translucent, overlayCoords, tintColor, false
                );
            }
        }

        submitCrossedArmsHeldItem(baseModel, state, poseStack, collector);
        return true;
    }

    private static boolean submitZombieVillager(
            ZombieVillagerRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "zombie_villager/baby" : "zombie_villager/adult";
        VillagePeopleModel<LivingEntityRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "zombie_villager", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.ZOMBIE_VILLAGER
        );
        if (baseModel == null) {
            return false;
        }

        Identifier baseTex = resolveFirstTexture(
                cfg.enableBiomeVariants && vp.baby ? "textures/entity/zombie_villager/biome/" + vp.villagerType + "_baby.png" : null,
                cfg.enableBiomeVariants ? "textures/entity/zombie_villager/biome/" + vp.villagerType + ".png" : null,
                vp.baby ? "textures/entity/zombie_villager/zombie_villager_baby.png" : null,
                "textures/entity/zombie_villager/zombie_villager_base.png"
        );
        if (baseTex == null) {
            return false;
        }

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableZombieVillagerEmissiveEyes && bodyVisible && !translucent) {
            VillagePeopleModel<LivingEntityRenderState> emissiveEyes = MobModelRegistry.getOrCreateModel(
                    baseModelKey, "zombie_villager", VillagePeopleModel.PassMode.EMISSIVE_ONLY, HumanoidBodyAnimator.ZOMBIE_VILLAGER
            );
            Identifier eyesTex = resolveFirstTexture(
                    vp.baby ? "textures/entity/zombie_villager/zombie_villager_baby_emissive.png" : null,
                    "textures/entity/zombie_villager/zombie_villager_emissive.png"
            );
            if (emissiveEyes != null && eyesTex != null) {
                submitEmissive(emissiveEyes, state, poseStack, collector, eyesTex);
            }
        }

        if (cfg.enableBiomeVariants) {
            String biomeGearId = vp.baby ? vp.villagerType + "_baby" : vp.villagerType;
            String biomeModelKey = "villager/biome/" + biomeGearId;
            Identifier biomeTex = resolveFirstTexture(
                    "textures/entity/zombie_villager/biome/" + biomeGearId + "_gear.png",
                    "textures/entity/villager/biome/" + biomeGearId + "_gear.png",
                    "textures/entity/villager/biome/" + vp.villagerType + "_gear.png"
            );
            submitModularAttachment(
                    biomeModelKey, "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER,
                    state, poseStack, collector, biomeTex,
                    "textures/entity/villager/biome/" + biomeGearId + "_gear_emissive.png",
                    bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
            );
        }

        if (!vp.baby && cfg.enableProfessionGear) {
            if (vp.hasProfessionGear()) {
                String profKey = "villager/profession/" + vp.profession;
                Identifier profTex = resolveFirstTexture(
                        "textures/entity/zombie_villager/profession/" + vp.profession + ".png",
                        "textures/entity/villager/profession/" + vp.profession + ".png"
                );
                submitModularAttachment(
                        profKey, "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER,
                        state, poseStack, collector, profTex,
                        "textures/entity/villager/profession/" + vp.profession + "_emissive.png",
                        bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
                );
                if (cfg.enableProfessionLevelBadges) {
                    String lvl = levelTextureSlug(vp.professionLevel);
                    Identifier badgeTex = resolveFirstTexture("textures/entity/villager/level/" + lvl + ".png");
                    submitModularAttachment(
                            "villager/level_badge", "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER,
                            state, poseStack, collector, badgeTex,
                            "textures/entity/villager/level/" + lvl + "_emissive.png",
                            bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
                    );
                }
            } else if (vp.isNitwit()) {
                Identifier nitwitTex = resolveFirstTexture(
                        "textures/entity/zombie_villager/profession/nitwit.png",
                        "textures/entity/villager/profession/nitwit.png"
                );
                submitModularAttachment(
                        "villager/profession/nitwit", "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER,
                        state, poseStack, collector, nitwitTex,
                        null,
                        bodyVisible, translucent, overlayCoords, tintColor, false
                );
            }
        }

        submitZombieHeldItems(baseModel, state, vp, poseStack, collector);
        return true;
    }

    private static boolean submitWanderingTrader(
            VillagerRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String variant = cfg.enableBiomeVariants ? vp.biomeVariant : "default";
        String modelKey = MobModelRegistry.getBaked("wandering_trader/" + variant) != null
                ? "wandering_trader/" + variant
                : "wandering_trader/default";

        VillagePeopleModel<LivingEntityRenderState> model = MobModelRegistry.getOrCreateModel(
                modelKey, "wandering_trader", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.WANDERING_TRADER
        );
        if (model == null) {
            return false;
        }

        Identifier baseTex = resolveFirstTexture(
                cfg.enableBiomeVariants ? "textures/entity/wandering_trader/" + variant + ".png" : null,
                "textures/entity/wandering_trader/default.png"
        );
        if (baseTex == null) {
            return false;
        }

        submitSolid(model, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<LivingEntityRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "wandering_trader", VillagePeopleModel.PassMode.EMISSIVE_ONLY, HumanoidBodyAnimator.WANDERING_TRADER
            );
            Identifier emissiveTex = resolveFirstTexture(
                    cfg.enableBiomeVariants ? "textures/entity/wandering_trader/" + variant + "_emissive.png" : null,
                    "textures/entity/wandering_trader/default_emissive.png"
            );
            if (emissive != null && emissiveTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emissiveTex);
            }
        }

        submitCrossedArmsHeldItem(model, state, poseStack, collector);
        return true;
    }

    private static boolean submitTraderLlama(
            LlamaRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "trader_llama/baby" : "trader_llama/adult";
        VillagePeopleModel<LlamaRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "trader_llama", VillagePeopleModel.PassMode.SOLID_ONLY, TraderLlamaAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }

        String coatName = state.variant != null ? state.variant.name().toLowerCase(Locale.ROOT) : "creamy";
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : "default";
        Identifier baseTex = vp.baby
                ? resolveFirstTexture(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves_baby.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + "_baby.png",
                        "textures/entity/trader_llama/trader_llama_baby.png"
                )
                : resolveFirstTexture(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + ".png",
                        "textures/entity/trader_llama/trader_llama_base.png"
                );
        if (baseTex == null) {
            return false;
        }

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        String biomeGearKey = "trader_llama/gear_" + biome + (vp.baby ? "_baby" : "");
        String defaultGearKey = vp.baby ? "trader_llama/gear_baby" : "trader_llama/gear_adult";
        String gearModelKey = (cfg.enableBiomeVariants && MobModelRegistry.getBaked(biomeGearKey) != null)
                ? biomeGearKey
                : defaultGearKey;

        Identifier gearTex = vp.baby
                ? resolveFirstTexture(
                        cfg.enableBiomeVariants ? "textures/entity/trader_llama/gear_baby_" + biome + ".png" : null,
                        "textures/entity/trader_llama/gear_baby_default.png"
                )
                : resolveFirstTexture(
                        cfg.enableBiomeVariants ? "textures/entity/trader_llama/gear_" + biome + ".png" : null,
                        "textures/entity/trader_llama/gear_default.png"
                );
        submitModularAttachment(
                gearModelKey, "trader_llama", TraderLlamaAnimator.INSTANCE,
                state, poseStack, collector, gearTex,
                !vp.baby && cfg.enableBiomeVariants
                        ? "textures/entity/trader_llama/gear_" + biome + "_emissive.png"
                        : null,
                !vp.baby ? "textures/entity/trader_llama/gear_default_emissive.png" : null,
                bodyVisible, translucent, overlayCoords, tintColor, cfg.enableEmissiveLayers
        );
        return true;
    }

    private static boolean submitIronGolem(
            IronGolemRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "iron_golem/default";
        VillagePeopleModel<IronGolemRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "iron_golem", VillagePeopleModel.PassMode.SOLID_ONLY, IronGolemAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }

        Identifier baseTex = resolveFirstTexture(
                cfg.enableBiomeVariants ? "textures/entity/iron_golem/biome/" + vp.biomeVariant + ".png" : null,
                "textures/entity/iron_golem/iron_golem.png"
        );
        if (baseTex == null) {
            return false;
        }

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (bodyVisible && !translucent && state.crackiness != null && state.crackiness != Crackiness.Level.NONE) {
            String crackName = state.crackiness.name().toLowerCase(Locale.ROOT);
            Identifier crackTex = resolveFirstTexture("textures/entity/iron_golem/crackiness_" + crackName + ".png");
            if (crackTex != null) {
                VillagePeopleModel<IronGolemRenderState> crackModel = MobModelRegistry.getOrCreateModel(
                        modelKey, "iron_golem_crack", VillagePeopleModel.PassMode.SOLID_ONLY, IronGolemAnimator.INSTANCE
                );
                if (crackModel != null) {
                    submitSolidOrdered(crackModel, state, poseStack, collector.order(1), crackTex, true, false, overlayCoords, -1);
                }
            }
        }

        if (cfg.enableEmissiveLayers && cfg.enableIronGolemEmissiveEyes && bodyVisible && !translucent) {
            VillagePeopleModel<IronGolemRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "iron_golem", VillagePeopleModel.PassMode.EMISSIVE_ONLY, IronGolemAnimator.INSTANCE
            );
            Identifier eyesTex = resolveFirstTexture(
                    cfg.enableBiomeVariants ? "textures/entity/iron_golem/biome/" + vp.biomeVariant + "_emissive.png" : null,
                    "textures/entity/iron_golem/iron_golem_emissive.png"
            );
            if (emissive != null && eyesTex != null) {
                submitEmissive(emissive, state, poseStack, collector, eyesTex);
            }
        }

        submitIronGolemFlower(baseModel, state, poseStack, collector);
        return true;
    }

    private static boolean submitWitch(
            WitchRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "witch/default";
        VillagePeopleModel<LivingEntityRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "witch", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.WITCH
        );
        if (baseModel == null) {
            return false;
        }
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : null;
        Identifier baseTex = resolveFirstTexture(
                biome != null ? "textures/entity/witch/biome/" + biome + ".png" : null,
                "textures/entity/witch/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<LivingEntityRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "witch", VillagePeopleModel.PassMode.EMISSIVE_ONLY, HumanoidBodyAnimator.WITCH
            );
            Identifier emTex = resolveFirstTexture(
                    biome != null ? "textures/entity/witch/biome/" + biome + "_emissive.png" : null,
                    "textures/entity/witch/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }
        submitCrossedArmsHeldItem(baseModel, state, poseStack, collector);
        return true;
    }

    private static boolean submitIllager(
            String illagerId,
            boolean hasEmissive,
            boolean showHeldItems,
            IllagerRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = illagerId + "/default";
        VillagePeopleModel<LivingEntityRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, illagerId, VillagePeopleModel.PassMode.SOLID_ONLY, IllagerAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : null;
        Identifier baseTex = resolveFirstTexture(
                biome != null ? "textures/entity/" + illagerId + "/biome/" + biome + ".png" : null,
                "textures/entity/" + illagerId + "/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (hasEmissive && cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<LivingEntityRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, illagerId, VillagePeopleModel.PassMode.EMISSIVE_ONLY, IllagerAnimator.INSTANCE
            );
            Identifier emTex = resolveFirstTexture(
                    biome != null ? "textures/entity/" + illagerId + "/biome/" + biome + "_emissive.png" : null,
                    "textures/entity/" + illagerId + "/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }
        if (showHeldItems && vp.illagerArmPose != VillagePeopleState.IllagerArmPose.CROSSED) {
            submitZombieHeldItems(baseModel, state, vp, poseStack, collector);
        }
        return true;
    }

    private static boolean submitSnowGolem(
            SnowGolemRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "snow_golem/default";
        VillagePeopleModel<SnowGolemRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "snow_golem", VillagePeopleModel.PassMode.SOLID_ONLY, SnowGolemAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }
        Identifier baseTex = resolveFirstTexture(
                cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/snow_golem/biome/ice_caves.png" : null,
                "textures/entity/snow_golem/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (vp.hasPumpkin && cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<SnowGolemRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "snow_golem", VillagePeopleModel.PassMode.EMISSIVE_ONLY, SnowGolemAnimator.INSTANCE
            );
            Identifier emTex = resolveFirstTexture(
                    cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/snow_golem/biome/ice_caves_emissive.png" : null,
                    "textures/entity/snow_golem/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }
        return true;
    }

    private static boolean submitRavager(
            RavagerRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "ravager/default";
        VillagePeopleModel<RavagerRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "ravager", VillagePeopleModel.PassMode.SOLID_ONLY, RavagerAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }
        Identifier baseTex = resolveFirstTexture(
                cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/ravager/biome/ice_caves.png" : null,
                "textures/entity/ravager/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableRavagerEmissiveEyes && bodyVisible && !translucent) {
            VillagePeopleModel<RavagerRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "ravager", VillagePeopleModel.PassMode.EMISSIVE_ONLY, RavagerAnimator.INSTANCE
            );
            Identifier emTex = resolveFirstTexture(
                    cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/ravager/biome/ice_caves_emissive.png" : null,
                    "textures/entity/ravager/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }
        return true;
    }

    private static boolean submitVex(
            VexRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "vex/default";
        VillagePeopleModel<VexRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "vex", VillagePeopleModel.PassMode.SOLID_ONLY, SpiritAnimator.VEX
        );
        if (baseModel == null) {
            return false;
        }
        Identifier baseTex = resolveFirstTexture(
                vp.vexCharging ? "textures/entity/vex/charging.png" : null,
                "textures/entity/vex/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableSpiritEmissiveGlow && bodyVisible && !translucent) {
            VillagePeopleModel<VexRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "vex", VillagePeopleModel.PassMode.EMISSIVE_ONLY, SpiritAnimator.VEX
            );
            Identifier emTex = resolveFirstTexture(
                    vp.vexCharging ? "textures/entity/vex/charging_emissive.png" : null,
                    "textures/entity/vex/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }
        submitVexHeldItems(baseModel, state, poseStack, collector);
        return true;
    }

    private static boolean submitAllay(
            AllayRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "allay/default";
        VillagePeopleModel<AllayRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "allay", VillagePeopleModel.PassMode.SOLID_ONLY, SpiritAnimator.ALLAY
        );
        if (baseModel == null) {
            return false;
        }
        Identifier baseTex = resolveFirstTexture("textures/entity/allay/default.png");
        if (baseTex == null) {
            return false;
        }
        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableSpiritEmissiveGlow && bodyVisible && !translucent) {
            VillagePeopleModel<AllayRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "allay", VillagePeopleModel.PassMode.EMISSIVE_ONLY, SpiritAnimator.ALLAY
            );
            Identifier emTex = resolveFirstTexture("textures/entity/allay/default_emissive.png");
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }
        submitAllayHeldItem(baseModel, state, poseStack, collector);
        return true;
    }

    private static boolean submitRegularLlama(
            LlamaRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "trader_llama/baby" : "trader_llama/adult";
        VillagePeopleModel<LlamaRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "llama", VillagePeopleModel.PassMode.SOLID_ONLY, TraderLlamaAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }

        String coatName = state.variant != null ? state.variant.name().toLowerCase(Locale.ROOT) : "creamy";
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : "default";
        Identifier baseTex = vp.baby
                ? resolveFirstTexture(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves_baby.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + "_baby.png",
                        "textures/entity/trader_llama/trader_llama_baby.png"
                )
                : resolveFirstTexture(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + ".png",
                        "textures/entity/trader_llama/trader_llama_base.png"
                );
        if (baseTex == null) {
            return false;
        }

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (vp.llamaCarpetColor != null) {
            String carpetModelKey = vp.baby ? "llama/carpet_baby" : "llama/carpet_adult";
            Identifier carpetTex = resolveFirstTexture(
                    vp.baby ? "textures/entity/llama/carpet_baby.png" : "textures/entity/llama/carpet_adult.png"
            );
            int carpetTint = multiplyArgb(tintColor, dyeColorArgb(vp.llamaCarpetColor));
            submitModularAttachment(
                    carpetModelKey, "llama", TraderLlamaAnimator.INSTANCE,
                    state, poseStack, collector, carpetTex,
                    null, bodyVisible, translucent, overlayCoords, carpetTint, false
            );
        }

        if (!vp.baby && vp.llamaHasChest) {
            Identifier chestTex = resolveFirstTexture("textures/entity/llama/chest_adult.png");
            submitModularAttachment(
                    "llama/chest_adult", "llama", TraderLlamaAnimator.INSTANCE,
                    state, poseStack, collector, chestTex,
                    null, bodyVisible, translucent, overlayCoords, tintColor, false
            );
        }
        return true;
    }

    private static boolean submitCopperGolem(
            CopperGolemRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "copper_golem/default";
        VillagePeopleModel<CopperGolemRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "copper_golem", VillagePeopleModel.PassMode.SOLID_ONLY, CopperGolemAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }

        String stage = vp.copperOxidation != null ? vp.copperOxidation.slug() : "unaffected";
        Identifier baseTex = resolveFirstTexture(
                "textures/entity/copper_golem/" + stage + ".png",
                "textures/entity/copper_golem/unaffected.png"
        );
        if (baseTex == null) {
            return false;
        }

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<CopperGolemRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "copper_golem", VillagePeopleModel.PassMode.EMISSIVE_ONLY, CopperGolemAnimator.INSTANCE
            );
            Identifier emTex = resolveFirstTexture(
                    "textures/entity/copper_golem/" + stage + "_emissive.png",
                    "textures/entity/copper_golem/unaffected_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }

        submitCopperGolemHeldItems(baseModel, state, poseStack, collector);
        submitCopperGolemAntennaBlock(baseModel, state, poseStack, collector);
        return true;
    }

    private static void submitCopperGolemHeldItems(
            VillagePeopleModel<CopperGolemRenderState> baseModel,
            CopperGolemRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        boolean hasRight = !state.rightHandItemState.isEmpty();
        boolean hasLeft = !state.leftHandItemState.isEmpty();
        if (!hasRight && !hasLeft) {
            return;
        }
        baseModel.setupAnim(state);
        if (hasRight) {
            submitCopperGolemHandItem(baseModel, state.rightHandItemState, "right_arm", false, state, poseStack, collector);
        }
        if (hasLeft) {
            submitCopperGolemHandItem(baseModel, state.leftHandItemState, "left_arm", true, state, poseStack, collector);
        }
    }

    private static void submitCopperGolemHandItem(
            VillagePeopleModel<CopperGolemRenderState> baseModel,
            ItemStackRenderState itemState,
            String armBoneName,
            boolean leftHand,
            CopperGolemRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        ModelPart arm = baseModel.bone(armBoneName);
        if (arm == null) {
            return;
        }
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart body = baseModel.bone("body");
        if (body != null) {
            body.translateAndRotate(poseStack);
        }
        arm.translateAndRotate(poseStack);
        poseStack.translate((leftHand ? -1 : 1) * 0.06F, 0.44F, -0.14F);
        rotateXDegrees(poseStack, -90.0F);
        rotateYDegrees(poseStack, 180.0F);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    private static void submitCopperGolemAntennaBlock(
            VillagePeopleModel<CopperGolemRenderState> baseModel,
            CopperGolemRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        //? if >=26.1 {
        if (state.blockOnAntenna.isEmpty()) {
            return;
        }
        //?} else {
        /*if (state.blockOnAntenna.isEmpty()) {
            return;
        }
        *///?}
        baseModel.setupAnim(state);
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart body = baseModel.bone("body");
        if (body != null) {
            body.translateAndRotate(poseStack);
        }
        ModelPart head = baseModel.bone("head");
        if (head != null) {
            head.translateAndRotate(poseStack);
        }
        ModelPart antenna = baseModel.bone("antenna");
        if (antenna != null) {
            antenna.translateAndRotate(poseStack);
        }
        poseStack.translate(0.0F, -0.50F, 0.0F);
        rotateZDegrees(poseStack, 180.0F);
        poseStack.scale(0.65F, 0.65F, 0.65F);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        //? if >=26.1 {
        state.blockOnAntenna.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        //?} else {
        /*collector.submitBlock(poseStack, state.blockOnAntenna.get(), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        *///?}
        poseStack.popPose();
    }

    private static boolean submitCat(
            CatRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "cat/baby" : "cat/adult";
        VillagePeopleModel<CatRenderState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "cat", VillagePeopleModel.PassMode.SOLID_ONLY, CatAnimator.INSTANCE
        );
        if (baseModel == null) {
            return false;
        }

        String variant = vp.catVariant != null ? vp.catVariant : "tabby";
        boolean iceLynx = cfg.enableBiomeVariants && vp.isIceCaves();
        Identifier baseTex = vp.baby
                ? resolveFirstTexture(
                        iceLynx ? "textures/entity/cat/biome/ice_caves_baby.png" : null,
                        "textures/entity/cat/" + variant + "_baby.png",
                        "textures/entity/cat/tabby_baby.png"
                )
                : resolveFirstTexture(
                        iceLynx ? "textures/entity/cat/biome/ice_caves.png" : null,
                        "textures/entity/cat/" + variant + ".png",
                        "textures/entity/cat/tabby.png"
                );
        if (baseTex == null) {
            return false;
        }

        // Match vanilla AdultCatModel's 0.8x mesh scale anchored to ground level (y=1.501)
        poseStack.pushPose();
        poseStack.translate(0.0F, 1.501F, 0.0F);
        poseStack.scale(0.8F, 0.8F, 0.8F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        submitSolid(baseModel, state, poseStack, collector, baseTex, bodyVisible, translucent, overlayCoords, tintColor);

        if (iceLynx && cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<CatRenderState> emissive = MobModelRegistry.getOrCreateModel(
                    baseModelKey, "cat", VillagePeopleModel.PassMode.EMISSIVE_ONLY, CatAnimator.INSTANCE
            );
            Identifier emTex = resolveFirstTexture(
                    vp.baby ? "textures/entity/cat/biome/ice_caves_baby_emissive.png" : "textures/entity/cat/biome/ice_caves_emissive.png"
            );
            if (emissive != null && emTex != null) {
                submitEmissive(emissive, state, poseStack, collector, emTex);
            }
        }

        if (vp.catCollarColor != null) {
            String collarModelKey = vp.baby ? "cat/collar_baby" : "cat/collar_adult";
            Identifier collarTex = resolveFirstTexture(
                    vp.baby ? "textures/entity/cat/collar_baby.png" : "textures/entity/cat/collar.png"
            );
            int collarTint = multiplyArgb(tintColor, dyeColorArgb(vp.catCollarColor));
            submitModularAttachment(
                    collarModelKey, "cat", CatAnimator.INSTANCE,
                    state, poseStack, collector, collarTex,
                    null, bodyVisible, translucent, overlayCoords, collarTint, false
            );

            String bellModelKey = vp.baby ? "cat/bell_baby" : "cat/bell_adult";
            Identifier bellTex = resolveFirstTexture(
                    vp.baby ? "textures/entity/cat/bell_baby.png" : "textures/entity/cat/bell.png"
            );
            submitModularAttachment(
                    bellModelKey, "cat", CatAnimator.INSTANCE,
                    state, poseStack, collector, bellTex,
                    null, bodyVisible, translucent, overlayCoords, tintColor, false
            );
        }

        poseStack.popPose();
        return true;
    }

    private static void submitIronGolemFlower(
            VillagePeopleModel<IronGolemRenderState> baseModel,
            IronGolemRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        //? if >=26.1 {
        if (state.offerFlowerTick <= 0 || state.flowerBlock.isEmpty()) {
            return;
        }
        //?} else {
        /*if (state.offerFlowerTick <= 0) {
            return;
        }
        *///?}
        baseModel.setupAnim(state);
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart upperBody = baseModel.bone("upper_body");
        if (upperBody != null) {
            upperBody.translateAndRotate(poseStack);
        }
        ModelPart rightArm = baseModel.bone("right_arm");
        if (rightArm != null) {
            rightArm.translateAndRotate(poseStack);
        }
        // In our iron_golem rig, right_arm already pivots at x=-11px (-0.6875) with fist at (0, +26px, -3px)
        poseStack.translate(0.0F, 1.625F, -0.22F);
        poseStack.scale(0.5F, 0.5F, 0.5F);
        rotateXDegrees(poseStack, -90.0F);
        poseStack.translate(-0.5F, -0.15F, -0.5F);
        //? if >=26.1 {
        state.flowerBlock.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        //?} else {
        /*collector.submitBlock(poseStack, Blocks.POPPY.defaultBlockState(), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        *///?}
        poseStack.popPose();
    }

    private static <S extends LivingEntityRenderState> void submitModularAttachment(
            String modelKey,
            String animatorKey,
            VillagePeopleModel.Animator<S> animator,
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            @Nullable Identifier texture,
            @Nullable String emissivePath,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor,
            boolean allowEmissive
    ) {
        submitModularAttachment(
                modelKey, animatorKey, animator, state, poseStack, collector,
                texture, emissivePath, null, bodyVisible, translucent, overlayCoords, tintColor, allowEmissive
        );
    }

    private static <S extends LivingEntityRenderState> void submitModularAttachment(
            String modelKey,
            String animatorKey,
            VillagePeopleModel.Animator<S> animator,
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            @Nullable Identifier texture,
            @Nullable String emissivePath,
            @Nullable String fallbackEmissivePath,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor,
            boolean allowEmissive
    ) {
        if (texture == null) {
            return;
        }
        VillagePeopleModel<S> solid = MobModelRegistry.getOrCreateModel(
                modelKey, animatorKey, VillagePeopleModel.PassMode.SOLID_ONLY, animator
        );
        if (solid != null) {
            submitSolid(solid, state, poseStack, collector, texture, bodyVisible, translucent, overlayCoords, tintColor);
        }
        if (allowEmissive && bodyVisible && !translucent) {
            VillagePeopleModel<S> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, animatorKey, VillagePeopleModel.PassMode.EMISSIVE_ONLY, animator
            );
            if (emissive != null) {
                Identifier emTex = resolveFirstTexture(emissivePath, fallbackEmissivePath);
                if (emTex != null) {
                    submitEmissive(emissive, state, poseStack, collector, emTex);
                }
            }
        }
    }

    private static void submitCrossedArmsHeldItem(
            VillagePeopleModel<LivingEntityRenderState> baseModel,
            HoldingEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        if (state.heldItem.isEmpty()) {
            return;
        }
        baseModel.setupAnim(state);
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart upperBody = baseModel.bone("upper_body");
        if (upperBody != null) {
            upperBody.translateAndRotate(poseStack);
        }
        ModelPart arms = baseModel.bone("arms");
        if (arms != null) {
            arms.translateAndRotate(poseStack);
        }
        rotateXRadians(poseStack, 0.75F);
        poseStack.scale(1.07F, 1.07F, 1.07F);
        poseStack.translate(0.0F, 0.13F, -0.34F);
        rotateXRadians(poseStack, (float) Math.PI);
        state.heldItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    private static void submitZombieHeldItems(
            VillagePeopleModel<LivingEntityRenderState> baseModel,
            ArmedEntityRenderState state,
            VillagePeopleState vp,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        boolean hasRight = !state.rightHandItemState.isEmpty();
        boolean hasLeft = !state.leftHandItemState.isEmpty();
        if (!hasRight && !hasLeft) {
            return;
        }
        baseModel.setupAnim(state);
        if (hasRight) {
            submitZombieHandItem(baseModel, state.rightHandItemState, "right_arm", false, vp.baby, state, poseStack, collector);
        }
        if (hasLeft) {
            submitZombieHandItem(baseModel, state.leftHandItemState, "left_arm", true, vp.baby, state, poseStack, collector);
        }
    }

    private static void submitZombieHandItem(
            VillagePeopleModel<LivingEntityRenderState> baseModel,
            ItemStackRenderState itemState,
            String armBoneName,
            boolean leftHand,
            boolean baby,
            ArmedEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        ModelPart arm = baseModel.bone(armBoneName);
        if (arm == null) {
            return;
        }
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart upperBody = baseModel.bone("upper_body");
        if (upperBody != null) {
            upperBody.translateAndRotate(poseStack);
        }
        arm.translateAndRotate(poseStack);
        rotateXDegrees(poseStack, -90.0F);
        rotateYDegrees(poseStack, 180.0F);
        if (baby) {
            poseStack.scale(0.65F, 0.65F, 0.65F);
            poseStack.translate((leftHand ? 1 : -1) * 0.04F, 0.08F, -0.35F);
        } else {
            poseStack.translate((leftHand ? 1 : -1) * 0.0625F, 0.125F, -0.625F);
        }
        itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    private static void submitVexHeldItems(
            VillagePeopleModel<VexRenderState> baseModel,
            VexRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        boolean hasRight = !state.rightHandItemState.isEmpty();
        boolean hasLeft = !state.leftHandItemState.isEmpty();
        if (!hasRight && !hasLeft) {
            return;
        }
        baseModel.setupAnim(state);
        if (hasRight) {
            submitVexHandItem(baseModel, state.rightHandItemState, "right_arm", false, state, poseStack, collector);
        }
        if (hasLeft) {
            submitVexHandItem(baseModel, state.leftHandItemState, "left_arm", true, state, poseStack, collector);
        }
    }

    private static void submitVexHandItem(
            VillagePeopleModel<VexRenderState> baseModel,
            ItemStackRenderState itemState,
            String armBoneName,
            boolean leftHand,
            VexRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        ModelPart arm = baseModel.bone(armBoneName);
        if (arm == null) {
            return;
        }
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart body = baseModel.bone("body");
        if (body != null) {
            body.translateAndRotate(poseStack);
        }
        arm.translateAndRotate(poseStack);
        rotateXDegrees(poseStack, -90.0F);
        rotateYDegrees(poseStack, 180.0F);
        poseStack.translate((leftHand ? -1 : 1) * 0.025F, 0.06F, -0.225F);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    private static void submitAllayHeldItem(
            VillagePeopleModel<AllayRenderState> baseModel,
            AllayRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        ItemStackRenderState itemState = !state.rightHandItemState.isEmpty()
                ? state.rightHandItemState
                : state.leftHandItemState;
        if (itemState.isEmpty()) {
            return;
        }
        baseModel.setupAnim(state);
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart body = baseModel.bone("body");
        if (body != null) {
            body.translateAndRotate(poseStack);
        }
        poseStack.translate(0.0F, 0.04F, -0.24F);
        rotateXDegrees(poseStack, -90.0F);
        rotateYDegrees(poseStack, 180.0F);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    private static <S extends LivingEntityRenderState> void submitSolid(
            VillagePeopleModel<S> model,
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Identifier texture,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        submitSolidOrdered(model, state, poseStack, collector, texture, bodyVisible, translucent, overlayCoords, tintColor);
    }

    private static <S extends LivingEntityRenderState> void submitSolidOrdered(
            VillagePeopleModel<S> model,
            S state,
            PoseStack poseStack,
            net.minecraft.client.renderer.OrderedSubmitNodeCollector collector,
            Identifier texture,
            boolean bodyVisible,
            boolean translucent,
            int overlayCoords,
            int tintColor
    ) {
        RenderType renderType;
        if (translucent) {
            renderType = RenderTypes.entityTranslucent(texture);
        } else if (bodyVisible) {
            //? if >=26.1 {
            renderType = RenderTypes.entityCutout(texture);
            //?} else {
            /*renderType = RenderTypes.entityCutoutNoCull(texture);
            *///?}
        } else if (state.appearsGlowing()) {
            renderType = RenderTypes.outline(texture);
        } else {
            return;
        }

        //? if >=26.4 {
        collector.submitModel(
                model,
                state,
                poseStack,
                renderType,
                state.lightCoords,
                overlayCoords,
                tintColor,
                null,
                state.outlineColor
        );
        //?} else {
        /*collector.submitModel(
                model,
                state,
                poseStack,
                renderType,
                state.lightCoords,
                overlayCoords,
                tintColor,
                null,
                state.outlineColor,
                null
        );
        *///?}
    }

    private static <S extends LivingEntityRenderState> void submitEmissive(
            VillagePeopleModel<S> model,
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Identifier emissiveTexture
    ) {
        //? if >=26.4 {
        collector.order(2).submitModel(
                model,
                state,
                poseStack,
                RenderTypes.eyes(emissiveTexture),
                LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor
        );
        //?} else if >=26.1 {
        /*collector.order(2).submitModel(
                model,
                state,
                poseStack,
                RenderTypes.eyes(emissiveTexture),
                LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor,
                null
        );
        *///?} else {
        /*collector.order(2).submitModel(
                model,
                state,
                poseStack,
                RenderTypes.eyes(emissiveTexture),
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor,
                null
        );
        *///?}
    }

    private static void rotateXRadians(PoseStack poseStack, float radians) {
        //? if >=26.4 {
        poseStack.rotate(Axis.XP, radians);
        //?} else {
        /*poseStack.mulPose(Axis.XP.rotation(radians));
        *///?}
    }

    private static void rotateXDegrees(PoseStack poseStack, float degrees) {
        //? if >=26.4 {
        poseStack.rotateDegrees(Axis.XP, degrees);
        //?} else {
        /*poseStack.mulPose(Axis.XP.rotationDegrees(degrees));
        *///?}
    }

    private static void rotateYDegrees(PoseStack poseStack, float degrees) {
        //? if >=26.4 {
        poseStack.rotateDegrees(Axis.YP, degrees);
        //?} else {
        /*poseStack.mulPose(Axis.YP.rotationDegrees(degrees));
        *///?}
    }

    private static void rotateZDegrees(PoseStack poseStack, float degrees) {
        //? if >=26.4 {
        poseStack.rotateDegrees(Axis.ZP, degrees);
        //?} else {
        /*poseStack.mulPose(Axis.ZP.rotationDegrees(degrees));
        *///?}
    }

    @Nullable
    private static Identifier resolveFirstTexture(@Nullable String... candidatePaths) {
        for (String path : candidatePaths) {
            if (path == null || path.isEmpty()) {
                continue;
            }
            Identifier id = VillagePeople.id(path);
            if (MobModelRegistry.hasTexture(id)) {
                return id;
            }
        }
        return null;
    }
    //?} else {
    /*public static boolean tryRenderLegacy(
            LivingEntityRenderer<?, ?> renderer,
            LivingEntity entity,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        if (MobModelRegistry.modelCount() == 0) {
            return false;
        }
        VillagePeopleConfig cfg = VillagePeople.config();

        if (renderer instanceof VillagerRenderer && entity instanceof Villager villager) {
            return cfg.enableVillagers && renderVillagerLegacy(villager, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof ZombieVillagerRenderer && entity instanceof ZombieVillager zombie) {
            return cfg.enableZombieVillagers && renderZombieVillagerLegacy(zombie, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof WanderingTraderRenderer && entity instanceof WanderingTrader trader) {
            return cfg.enableWanderingTrader && renderWanderingTraderLegacy(trader, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof LlamaRenderer && entity instanceof Llama llama) {
            if (llama instanceof TraderLlama traderLlama) {
                return cfg.enableTraderLlama && renderTraderLlamaLegacy(traderLlama, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
            }
            return cfg.enableLlama && renderRegularLlamaLegacy(llama, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof IronGolemRenderer && entity instanceof IronGolem golem) {
            return cfg.enableIronGolem && renderIronGolemLegacy(golem, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof CatRenderer && entity instanceof Cat cat) {
            return cfg.enableCat && renderCatLegacy(cat, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof WitchRenderer && entity instanceof Witch witch) {
            return cfg.enableWitch && renderWitchLegacy(witch, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof PillagerRenderer && entity instanceof Pillager pillager) {
            return cfg.enablePillager && renderIllagerLegacy("pillager", false, true, pillager, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof VindicatorRenderer && entity instanceof Vindicator vindicator) {
            return cfg.enableVindicator && renderIllagerLegacy("vindicator", false, vp.aggressive, vindicator, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof EvokerRenderer && entity instanceof Evoker evoker) {
            return cfg.enableEvoker && renderIllagerLegacy("evoker", true, vp.castingSpell, evoker, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof IllusionerRenderer && entity instanceof Illusioner illusioner) {
            return cfg.enableIllusioner && renderIllagerLegacy("illusioner", true, vp.castingSpell || vp.aggressive || vp.illagerArmPose != VillagePeopleState.IllagerArmPose.CROSSED, illusioner, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof SnowGolemRenderer && entity instanceof SnowGolem snowGolem) {
            return cfg.enableSnowGolem && renderSnowGolemLegacy(snowGolem, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof RavagerRenderer && entity instanceof Ravager ravager) {
            return cfg.enableRavager && renderRavagerLegacy(ravager, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof VexRenderer && entity instanceof Vex vex) {
            return cfg.enableVex && renderVexLegacy(vex, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (renderer instanceof AllayRenderer && entity instanceof Allay allay) {
            return cfg.enableAllay && renderAllayLegacy(allay, vp, poseStack, bufferSource, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        return false;
    }

    private static boolean renderVillagerLegacy(
            Villager villager,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "villager/baby" : "villager/adult";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "villager", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.VILLAGER_STATE
        );
        if (baseModel == null) {
            return false;
        }

        ResourceLocation baseTex = resolveFirstTextureLegacy(
                cfg.enableBiomeVariants && vp.baby ? "textures/entity/villager/biome/" + vp.villagerType + "_baby.png" : null,
                cfg.enableBiomeVariants ? "textures/entity/villager/biome/" + vp.villagerType + ".png" : null,
                vp.baby ? "textures/entity/villager/villager_baby.png" : null,
                "textures/entity/villager/villager_base.png"
        );
        if (baseTex == null) {
            return false;
        }

        // In 1.21.1 VillagerRenderer.scale applies 0.5F on babies; undo it around ground so our 1:1 baby rig matches true baby height
        boolean undoBabyHalfScale = vp.baby;
        if (undoBabyHalfScale) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 1.501F, 0.0F);
            poseStack.scale(2.0F, 2.0F, 2.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
        }

        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableBiomeVariants) {
            String biomeGearId = vp.baby ? vp.villagerType + "_baby" : vp.villagerType;
            String biomeModelKey = "villager/biome/" + biomeGearId;
            ResourceLocation biomeGearTex = resolveFirstTextureLegacy(
                    "textures/entity/villager/biome/" + biomeGearId + "_gear.png",
                    "textures/entity/villager/biome/" + vp.villagerType + "_gear.png"
            );
            renderAttachmentLegacy(
                    biomeModelKey, "villager", HumanoidBodyAnimator.VILLAGER_STATE,
                    vp, poseStack, bufferSource, biomeGearTex,
                    "textures/entity/villager/biome/" + biomeGearId + "_gear_emissive.png",
                    packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
            );
        }

        if (!vp.baby && cfg.enableProfessionGear) {
            if (vp.hasProfessionGear()) {
                String profKey = "villager/profession/" + vp.profession;
                ResourceLocation profTex = resolveFirstTextureLegacy("textures/entity/villager/profession/" + vp.profession + ".png");
                renderAttachmentLegacy(
                        profKey, "villager", HumanoidBodyAnimator.VILLAGER_STATE,
                        vp, poseStack, bufferSource, profTex,
                        "textures/entity/villager/profession/" + vp.profession + "_emissive.png",
                        packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
                );
                if (cfg.enableProfessionLevelBadges) {
                    String lvl = levelTextureSlug(vp.professionLevel);
                    ResourceLocation badgeTex = resolveFirstTextureLegacy("textures/entity/villager/level/" + lvl + ".png");
                    renderAttachmentLegacy(
                            "villager/level_badge", "villager", HumanoidBodyAnimator.VILLAGER_STATE,
                            vp, poseStack, bufferSource, badgeTex,
                            "textures/entity/villager/level/" + lvl + "_emissive.png",
                            packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
                    );
                }
            } else if (vp.isNitwit()) {
                ResourceLocation nitwitTex = resolveFirstTextureLegacy("textures/entity/villager/profession/nitwit.png");
                renderAttachmentLegacy(
                        "villager/profession/nitwit", "villager", HumanoidBodyAnimator.VILLAGER_STATE,
                        vp, poseStack, bufferSource, nitwitTex,
                        null,
                        packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, false
                );
            }
        }

        renderHeldItemLegacy(baseModel, villager, vp, poseStack, bufferSource, packedLight);

        if (undoBabyHalfScale) {
            poseStack.popPose();
        }
        return true;
    }

    private static boolean renderZombieVillagerLegacy(
            ZombieVillager zombie,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "zombie_villager/baby" : "zombie_villager/adult";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "zombie_villager", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE
        );
        if (baseModel == null) {
            return false;
        }

        ResourceLocation baseTex = resolveFirstTextureLegacy(
                cfg.enableBiomeVariants && vp.baby ? "textures/entity/zombie_villager/biome/" + vp.villagerType + "_baby.png" : null,
                cfg.enableBiomeVariants ? "textures/entity/zombie_villager/biome/" + vp.villagerType + ".png" : null,
                vp.baby ? "textures/entity/zombie_villager/zombie_villager_baby.png" : null,
                "textures/entity/zombie_villager/zombie_villager_base.png"
        );
        if (baseTex == null) {
            return false;
        }

        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableZombieVillagerEmissiveEyes && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissiveEyes = MobModelRegistry.getOrCreateModel(
                    baseModelKey, "zombie_villager", VillagePeopleModel.PassMode.EMISSIVE_ONLY, HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE
            );
            ResourceLocation eyesTex = resolveFirstTextureLegacy(
                    vp.baby ? "textures/entity/zombie_villager/zombie_villager_baby_emissive.png" : null,
                    "textures/entity/zombie_villager/zombie_villager_emissive.png"
            );
            if (emissiveEyes != null && eyesTex != null) {
                renderEmissiveLegacy(emissiveEyes, vp, poseStack, bufferSource, eyesTex);
            }
        }

        if (cfg.enableBiomeVariants) {
            String biomeGearId = vp.baby ? vp.villagerType + "_baby" : vp.villagerType;
            String biomeModelKey = "villager/biome/" + biomeGearId;
            ResourceLocation biomeTex = resolveFirstTextureLegacy(
                    "textures/entity/zombie_villager/biome/" + biomeGearId + "_gear.png",
                    "textures/entity/villager/biome/" + biomeGearId + "_gear.png",
                    "textures/entity/villager/biome/" + vp.villagerType + "_gear.png"
            );
            renderAttachmentLegacy(
                    biomeModelKey, "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE,
                    vp, poseStack, bufferSource, biomeTex,
                    "textures/entity/villager/biome/" + biomeGearId + "_gear_emissive.png",
                    packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
            );
        }

        if (!vp.baby && cfg.enableProfessionGear) {
            if (vp.hasProfessionGear()) {
                String profKey = "villager/profession/" + vp.profession;
                ResourceLocation profTex = resolveFirstTextureLegacy(
                        "textures/entity/zombie_villager/profession/" + vp.profession + ".png",
                        "textures/entity/villager/profession/" + vp.profession + ".png"
                );
                renderAttachmentLegacy(
                        profKey, "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE,
                        vp, poseStack, bufferSource, profTex,
                        "textures/entity/villager/profession/" + vp.profession + "_emissive.png",
                        packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
                );
                if (cfg.enableProfessionLevelBadges) {
                    String lvl = levelTextureSlug(vp.professionLevel);
                    ResourceLocation badgeTex = resolveFirstTextureLegacy("textures/entity/villager/level/" + lvl + ".png");
                    renderAttachmentLegacy(
                            "villager/level_badge", "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE,
                            vp, poseStack, bufferSource, badgeTex,
                            "textures/entity/villager/level/" + lvl + "_emissive.png",
                            packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
                    );
                }
            } else if (vp.isNitwit()) {
                ResourceLocation nitwitTex = resolveFirstTextureLegacy(
                        "textures/entity/zombie_villager/profession/nitwit.png",
                        "textures/entity/villager/profession/nitwit.png"
                );
                renderAttachmentLegacy(
                        "villager/profession/nitwit", "zombie_villager", HumanoidBodyAnimator.ZOMBIE_VILLAGER_STATE,
                        vp, poseStack, bufferSource, nitwitTex,
                        null,
                        packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, false
                );
            }
        }

        renderArmedHeldItemsLegacy(baseModel, zombie, vp, poseStack, bufferSource, packedLight);
        return true;
    }

    private static boolean renderWanderingTraderLegacy(
            WanderingTrader trader,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String variant = cfg.enableBiomeVariants ? vp.biomeVariant : "default";
        String modelKey = MobModelRegistry.getBaked("wandering_trader/" + variant) != null
                ? "wandering_trader/" + variant
                : "wandering_trader/default";

        VillagePeopleModel<VillagePeopleState> model = MobModelRegistry.getOrCreateModel(
                modelKey, "wandering_trader", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.WANDERING_TRADER_STATE
        );
        if (model == null) {
            return false;
        }

        ResourceLocation baseTex = resolveFirstTextureLegacy(
                cfg.enableBiomeVariants ? "textures/entity/wandering_trader/" + variant + ".png" : null,
                "textures/entity/wandering_trader/default.png"
        );
        if (baseTex == null) {
            return false;
        }

        renderSolidLegacy(model, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "wandering_trader", VillagePeopleModel.PassMode.EMISSIVE_ONLY, HumanoidBodyAnimator.WANDERING_TRADER_STATE
            );
            ResourceLocation emissiveTex = resolveFirstTextureLegacy(
                    cfg.enableBiomeVariants ? "textures/entity/wandering_trader/" + variant + "_emissive.png" : null,
                    "textures/entity/wandering_trader/default_emissive.png"
            );
            if (emissive != null && emissiveTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emissiveTex);
            }
        }

        renderHeldItemLegacy(model, trader, vp, poseStack, bufferSource, packedLight);
        return true;
    }

    private static boolean renderTraderLlamaLegacy(
            TraderLlama llama,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "trader_llama/baby" : "trader_llama/adult";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "trader_llama", VillagePeopleModel.PassMode.SOLID_ONLY, TraderLlamaAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }

        Llama.Variant coat = llama.getVariant();
        String coatName = coat != null ? coat.name().toLowerCase(Locale.ROOT) : "creamy";
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : "default";
        ResourceLocation baseTex = vp.baby
                ? resolveFirstTextureLegacy(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves_baby.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + "_baby.png",
                        "textures/entity/trader_llama/trader_llama_baby.png"
                )
                : resolveFirstTextureLegacy(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + ".png",
                        "textures/entity/trader_llama/trader_llama_base.png"
                );
        if (baseTex == null) {
            return false;
        }

        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        String biomeGearKey = "trader_llama/gear_" + biome + (vp.baby ? "_baby" : "");
        String defaultGearKey = vp.baby ? "trader_llama/gear_baby" : "trader_llama/gear_adult";
        String gearModelKey = (cfg.enableBiomeVariants && MobModelRegistry.getBaked(biomeGearKey) != null)
                ? biomeGearKey
                : defaultGearKey;

        ResourceLocation gearTex = vp.baby
                ? resolveFirstTextureLegacy(
                        cfg.enableBiomeVariants ? "textures/entity/trader_llama/gear_baby_" + biome + ".png" : null,
                        "textures/entity/trader_llama/gear_baby_default.png"
                )
                : resolveFirstTextureLegacy(
                        cfg.enableBiomeVariants ? "textures/entity/trader_llama/gear_" + biome + ".png" : null,
                        "textures/entity/trader_llama/gear_default.png"
                );
        renderAttachmentLegacy(
                gearModelKey, "trader_llama", TraderLlamaAnimator.STATE,
                vp, poseStack, bufferSource, gearTex,
                !vp.baby && cfg.enableBiomeVariants
                        ? "textures/entity/trader_llama/gear_" + biome + "_emissive.png"
                        : null,
                !vp.baby ? "textures/entity/trader_llama/gear_default_emissive.png" : null,
                packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, cfg.enableEmissiveLayers
        );
        return true;
    }

    private static boolean renderIronGolemLegacy(
            IronGolem golem,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "iron_golem/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "iron_golem", VillagePeopleModel.PassMode.SOLID_ONLY, IronGolemAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }

        ResourceLocation baseTex = resolveFirstTextureLegacy(
                cfg.enableBiomeVariants ? "textures/entity/iron_golem/biome/" + vp.biomeVariant + ".png" : null,
                "textures/entity/iron_golem/iron_golem.png"
        );
        if (baseTex == null) {
            return false;
        }

        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        Crackiness.Level crackiness = golem.getCrackiness();
        if (bodyVisible && !translucent && crackiness != null && crackiness != Crackiness.Level.NONE) {
            String crackName = crackiness.name().toLowerCase(Locale.ROOT);
            ResourceLocation crackTex = resolveFirstTextureLegacy("textures/entity/iron_golem/crackiness_" + crackName + ".png");
            if (crackTex != null) {
                renderSolidLegacy(baseModel, vp, poseStack, bufferSource, crackTex, packedLight, true, false, false, overlayCoords, -1);
            }
        }

        if (cfg.enableEmissiveLayers && cfg.enableIronGolemEmissiveEyes && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "iron_golem", VillagePeopleModel.PassMode.EMISSIVE_ONLY, IronGolemAnimator.STATE
            );
            ResourceLocation eyesTex = resolveFirstTextureLegacy(
                    cfg.enableBiomeVariants ? "textures/entity/iron_golem/biome/" + vp.biomeVariant + "_emissive.png" : null,
                    "textures/entity/iron_golem/iron_golem_emissive.png"
            );
            if (emissive != null && eyesTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, eyesTex);
            }
        }

        if (vp.offerFlowerTick > 0) {
            baseModel.setupAnim(vp);
            poseStack.pushPose();
            ModelPart root = baseModel.bone("root");
            if (root != null) {
                root.translateAndRotate(poseStack);
            }
            ModelPart upperBody = baseModel.bone("upper_body");
            if (upperBody != null) {
                upperBody.translateAndRotate(poseStack);
            }
            ModelPart rightArm = baseModel.bone("right_arm");
            if (rightArm != null) {
                rightArm.translateAndRotate(poseStack);
            }
            poseStack.translate(0.0F, 1.625F, -0.22F);
            poseStack.scale(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.translate(-0.5F, -0.15F, -0.5F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    Blocks.POPPY.defaultBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY
            );
            poseStack.popPose();
        }
        return true;
    }

    private static boolean renderWitchLegacy(
            Witch witch,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "witch/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "witch", VillagePeopleModel.PassMode.SOLID_ONLY, HumanoidBodyAnimator.WITCH_STATE
        );
        if (baseModel == null) {
            return false;
        }
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : null;
        ResourceLocation baseTex = resolveFirstTextureLegacy(
                biome != null ? "textures/entity/witch/biome/" + biome + ".png" : null,
                "textures/entity/witch/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "witch", VillagePeopleModel.PassMode.EMISSIVE_ONLY, HumanoidBodyAnimator.WITCH_STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy(
                    biome != null ? "textures/entity/witch/biome/" + biome + "_emissive.png" : null,
                    "textures/entity/witch/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }
        renderHeldItemLegacy(baseModel, witch, vp, poseStack, bufferSource, packedLight);
        return true;
    }

    private static boolean renderIllagerLegacy(
            String illagerId,
            boolean hasEmissive,
            boolean showHeldItems,
            AbstractIllager illager,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = illagerId + "/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, illagerId, VillagePeopleModel.PassMode.SOLID_ONLY, IllagerAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : null;
        ResourceLocation baseTex = resolveFirstTextureLegacy(
                biome != null ? "textures/entity/" + illagerId + "/biome/" + biome + ".png" : null,
                "textures/entity/" + illagerId + "/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (hasEmissive && cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, illagerId, VillagePeopleModel.PassMode.EMISSIVE_ONLY, IllagerAnimator.STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy(
                    biome != null ? "textures/entity/" + illagerId + "/biome/" + biome + "_emissive.png" : null,
                    "textures/entity/" + illagerId + "/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }
        if (showHeldItems && vp.illagerArmPose != VillagePeopleState.IllagerArmPose.CROSSED) {
            renderArmedHeldItemsLegacy(baseModel, illager, vp, poseStack, bufferSource, packedLight);
        }
        return true;
    }

    private static boolean renderSnowGolemLegacy(
            SnowGolem snowGolem,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "snow_golem/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "snow_golem", VillagePeopleModel.PassMode.SOLID_ONLY, SnowGolemAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }
        ResourceLocation baseTex = resolveFirstTextureLegacy(
                cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/snow_golem/biome/ice_caves.png" : null,
                "textures/entity/snow_golem/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (vp.hasPumpkin && cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "snow_golem", VillagePeopleModel.PassMode.EMISSIVE_ONLY, SnowGolemAnimator.STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy(
                    cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/snow_golem/biome/ice_caves_emissive.png" : null,
                    "textures/entity/snow_golem/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }
        return true;
    }

    private static boolean renderRavagerLegacy(
            Ravager ravager,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "ravager/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "ravager", VillagePeopleModel.PassMode.SOLID_ONLY, RavagerAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }
        ResourceLocation baseTex = resolveFirstTextureLegacy(
                cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/ravager/biome/ice_caves.png" : null,
                "textures/entity/ravager/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableRavagerEmissiveEyes && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "ravager", VillagePeopleModel.PassMode.EMISSIVE_ONLY, RavagerAnimator.STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy(
                    cfg.enableBiomeVariants && vp.isIceCaves() ? "textures/entity/ravager/biome/ice_caves_emissive.png" : null,
                    "textures/entity/ravager/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }
        return true;
    }

    private static boolean renderVexLegacy(
            Vex vex,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "vex/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "vex", VillagePeopleModel.PassMode.SOLID_ONLY, SpiritAnimator.VEX_STATE
        );
        if (baseModel == null) {
            return false;
        }
        ResourceLocation baseTex = resolveFirstTextureLegacy(
                vp.vexCharging ? "textures/entity/vex/charging.png" : null,
                "textures/entity/vex/default.png"
        );
        if (baseTex == null) {
            return false;
        }
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableSpiritEmissiveGlow && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "vex", VillagePeopleModel.PassMode.EMISSIVE_ONLY, SpiritAnimator.VEX_STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy(
                    vp.vexCharging ? "textures/entity/vex/charging_emissive.png" : null,
                    "textures/entity/vex/default_emissive.png"
            );
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }
        renderVexHeldItemsLegacy(baseModel, vex, vp, poseStack, bufferSource, packedLight);
        return true;
    }

    private static boolean renderAllayLegacy(
            Allay allay,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String modelKey = "allay/default";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                modelKey, "allay", VillagePeopleModel.PassMode.SOLID_ONLY, SpiritAnimator.ALLAY_STATE
        );
        if (baseModel == null) {
            return false;
        }
        ResourceLocation baseTex = resolveFirstTextureLegacy("textures/entity/allay/default.png");
        if (baseTex == null) {
            return false;
        }
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (cfg.enableEmissiveLayers && cfg.enableSpiritEmissiveGlow && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, "allay", VillagePeopleModel.PassMode.EMISSIVE_ONLY, SpiritAnimator.ALLAY_STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy("textures/entity/allay/default_emissive.png");
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }
        renderAllayHeldItemLegacy(baseModel, allay, vp, poseStack, bufferSource, packedLight);
        return true;
    }

    private static boolean renderRegularLlamaLegacy(
            Llama llama,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "trader_llama/baby" : "trader_llama/adult";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "llama", VillagePeopleModel.PassMode.SOLID_ONLY, TraderLlamaAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }

        Llama.Variant coat = llama.getVariant();
        String coatName = coat != null ? coat.name().toLowerCase(Locale.ROOT) : "creamy";
        String biome = cfg.enableBiomeVariants ? vp.biomeVariant : "default";
        ResourceLocation baseTex = vp.baby
                ? resolveFirstTextureLegacy(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves_baby.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + "_baby.png",
                        "textures/entity/trader_llama/trader_llama_baby.png"
                )
                : resolveFirstTextureLegacy(
                        cfg.enableBiomeVariants && "ice_caves".equals(biome) ? "textures/entity/trader_llama/biome/ice_caves.png" : null,
                        "textures/entity/trader_llama/coat_" + coatName + ".png",
                        "textures/entity/trader_llama/trader_llama_base.png"
                );
        if (baseTex == null) {
            return false;
        }

        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (vp.llamaCarpetColor != null) {
            String carpetModelKey = vp.baby ? "llama/carpet_baby" : "llama/carpet_adult";
            ResourceLocation carpetTex = resolveFirstTextureLegacy(
                    vp.baby ? "textures/entity/llama/carpet_baby.png" : "textures/entity/llama/carpet_adult.png"
            );
            int carpetTint = multiplyArgb(tintColor, dyeColorArgb(vp.llamaCarpetColor));
            renderAttachmentLegacy(
                    carpetModelKey, "llama", TraderLlamaAnimator.STATE,
                    vp, poseStack, bufferSource, carpetTex,
                    null, packedLight, bodyVisible, translucent, glowing, overlayCoords, carpetTint, false
            );
        }

        if (!vp.baby && vp.llamaHasChest) {
            ResourceLocation chestTex = resolveFirstTextureLegacy("textures/entity/llama/chest_adult.png");
            renderAttachmentLegacy(
                    "llama/chest_adult", "llama", TraderLlamaAnimator.STATE,
                    vp, poseStack, bufferSource, chestTex,
                    null, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, false
            );
        }
        return true;
    }

    private static boolean renderCatLegacy(
            Cat cat,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        VillagePeopleConfig cfg = VillagePeople.config();
        String baseModelKey = vp.baby ? "cat/baby" : "cat/adult";
        VillagePeopleModel<VillagePeopleState> baseModel = MobModelRegistry.getOrCreateModel(
                baseModelKey, "cat", VillagePeopleModel.PassMode.SOLID_ONLY, CatAnimator.STATE
        );
        if (baseModel == null) {
            return false;
        }

        String variant = vp.catVariant != null ? vp.catVariant : "tabby";
        boolean iceLynx = cfg.enableBiomeVariants && vp.isIceCaves();
        ResourceLocation baseTex = vp.baby
                ? resolveFirstTextureLegacy(
                        iceLynx ? "textures/entity/cat/biome/ice_caves_baby.png" : null,
                        "textures/entity/cat/" + variant + "_baby.png",
                        "textures/entity/cat/tabby_baby.png"
                )
                : resolveFirstTextureLegacy(
                        iceLynx ? "textures/entity/cat/biome/ice_caves.png" : null,
                        "textures/entity/cat/" + variant + ".png",
                        "textures/entity/cat/tabby.png"
                );
        if (baseTex == null) {
            return false;
        }

        // CatRenderer.scale() on 1.21.1 already applies 0.8x to poseStack
        renderSolidLegacy(baseModel, vp, poseStack, bufferSource, baseTex, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);

        if (iceLynx && cfg.enableEmissiveLayers && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    baseModelKey, "cat", VillagePeopleModel.PassMode.EMISSIVE_ONLY, CatAnimator.STATE
            );
            ResourceLocation emTex = resolveFirstTextureLegacy(
                    vp.baby ? "textures/entity/cat/biome/ice_caves_baby_emissive.png" : "textures/entity/cat/biome/ice_caves_emissive.png"
            );
            if (emissive != null && emTex != null) {
                renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
            }
        }

        if (vp.catCollarColor != null) {
            String collarModelKey = vp.baby ? "cat/collar_baby" : "cat/collar_adult";
            ResourceLocation collarTex = resolveFirstTextureLegacy(
                    vp.baby ? "textures/entity/cat/collar_baby.png" : "textures/entity/cat/collar.png"
            );
            int collarTint = multiplyArgb(tintColor, dyeColorArgb(vp.catCollarColor));
            renderAttachmentLegacy(
                    collarModelKey, "cat", CatAnimator.STATE,
                    vp, poseStack, bufferSource, collarTex,
                    null, packedLight, bodyVisible, translucent, glowing, overlayCoords, collarTint, false
            );

            String bellModelKey = vp.baby ? "cat/bell_baby" : "cat/bell_adult";
            ResourceLocation bellTex = resolveFirstTextureLegacy(
                    vp.baby ? "textures/entity/cat/bell_baby.png" : "textures/entity/cat/bell.png"
            );
            renderAttachmentLegacy(
                    bellModelKey, "cat", CatAnimator.STATE,
                    vp, poseStack, bufferSource, bellTex,
                    null, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, false
            );
        }
        return true;
    }

    private static void renderAttachmentLegacy(
            String modelKey,
            String animatorKey,
            VillagePeopleModel.Animator<VillagePeopleState> animator,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            @Nullable ResourceLocation texture,
            @Nullable String emissivePath,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor,
            boolean allowEmissive
    ) {
        renderAttachmentLegacy(
                modelKey, animatorKey, animator, vp, poseStack, bufferSource,
                texture, emissivePath, null, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor, allowEmissive
        );
    }

    private static void renderAttachmentLegacy(
            String modelKey,
            String animatorKey,
            VillagePeopleModel.Animator<VillagePeopleState> animator,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            @Nullable ResourceLocation texture,
            @Nullable String emissivePath,
            @Nullable String fallbackEmissivePath,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor,
            boolean allowEmissive
    ) {
        if (texture == null) {
            return;
        }
        VillagePeopleModel<VillagePeopleState> solid = MobModelRegistry.getOrCreateModel(
                modelKey, animatorKey, VillagePeopleModel.PassMode.SOLID_ONLY, animator
        );
        if (solid != null) {
            renderSolidLegacy(solid, vp, poseStack, bufferSource, texture, packedLight, bodyVisible, translucent, glowing, overlayCoords, tintColor);
        }
        if (allowEmissive && bodyVisible && !translucent) {
            VillagePeopleModel<VillagePeopleState> emissive = MobModelRegistry.getOrCreateModel(
                    modelKey, animatorKey, VillagePeopleModel.PassMode.EMISSIVE_ONLY, animator
            );
            if (emissive != null) {
                ResourceLocation emTex = resolveFirstTextureLegacy(emissivePath, fallbackEmissivePath);
                if (emTex != null) {
                    renderEmissiveLegacy(emissive, vp, poseStack, bufferSource, emTex);
                }
            }
        }
    }

    private static void renderHeldItemLegacy(
            VillagePeopleModel<VillagePeopleState> baseModel,
            LivingEntity entity,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ItemStack stack = entity.getMainHandItem();
        if (stack.isEmpty()) {
            return;
        }
        baseModel.setupAnim(vp);
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart upperBody = baseModel.bone("upper_body");
        if (upperBody != null) {
            upperBody.translateAndRotate(poseStack);
        }
        ModelPart arms = baseModel.bone("arms");
        if (arms != null) {
            arms.translateAndRotate(poseStack);
        }
        poseStack.mulPose(Axis.XP.rotation(0.75F));
        poseStack.scale(1.07F, 1.07F, 1.07F);
        poseStack.translate(0.0F, 0.13F, -0.34F);
        poseStack.mulPose(Axis.XP.rotation((float) Math.PI));
        Minecraft.getInstance().getItemRenderer().renderStatic(
                entity, stack, ItemDisplayContext.GROUND, false,
                poseStack, bufferSource, entity.level(), packedLight, OverlayTexture.NO_OVERLAY, entity.getId()
        );
        poseStack.popPose();
    }

    private static void renderArmedHeldItemsLegacy(
            VillagePeopleModel<VillagePeopleState> baseModel,
            LivingEntity entity,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ItemStack main = entity.getMainHandItem();
        ItemStack off = entity.getOffhandItem();
        if (main.isEmpty() && off.isEmpty()) {
            return;
        }
        baseModel.setupAnim(vp);
        if (!main.isEmpty()) {
            renderZombieHandItemLegacy(baseModel, entity, main, vp.mainArmRight ? "right_arm" : "left_arm", !vp.mainArmRight, vp.baby, poseStack, bufferSource, packedLight);
        }
        if (!off.isEmpty()) {
            renderZombieHandItemLegacy(baseModel, entity, off, vp.mainArmRight ? "left_arm" : "right_arm", vp.mainArmRight, vp.baby, poseStack, bufferSource, packedLight);
        }
    }

    private static void renderZombieHandItemLegacy(
            VillagePeopleModel<VillagePeopleState> baseModel,
            LivingEntity entity,
            ItemStack stack,
            String armBoneName,
            boolean leftHand,
            boolean baby,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ModelPart arm = baseModel.bone(armBoneName);
        if (arm == null) {
            return;
        }
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart upperBody = baseModel.bone("upper_body");
        if (upperBody != null) {
            upperBody.translateAndRotate(poseStack);
        }
        arm.translateAndRotate(poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        if (baby) {
            poseStack.scale(0.65F, 0.65F, 0.65F);
            poseStack.translate((leftHand ? 1 : -1) * 0.04F, 0.08F, -0.35F);
        } else {
            poseStack.translate((leftHand ? 1 : -1) * 0.0625F, 0.125F, -0.625F);
        }
        Minecraft.getInstance().getItemRenderer().renderStatic(
                entity, stack,
                leftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                leftHand, poseStack, bufferSource, entity.level(), packedLight, OverlayTexture.NO_OVERLAY, entity.getId()
        );
        poseStack.popPose();
    }

    private static void renderVexHeldItemsLegacy(
            VillagePeopleModel<VillagePeopleState> baseModel,
            LivingEntity entity,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ItemStack main = entity.getMainHandItem();
        ItemStack off = entity.getOffhandItem();
        if (main.isEmpty() && off.isEmpty()) {
            return;
        }
        baseModel.setupAnim(vp);
        if (!main.isEmpty()) {
            renderVexHandItemLegacy(baseModel, entity, main, vp.mainArmRight ? "right_arm" : "left_arm", !vp.mainArmRight, poseStack, bufferSource, packedLight);
        }
        if (!off.isEmpty()) {
            renderVexHandItemLegacy(baseModel, entity, off, vp.mainArmRight ? "left_arm" : "right_arm", vp.mainArmRight, poseStack, bufferSource, packedLight);
        }
    }

    private static void renderVexHandItemLegacy(
            VillagePeopleModel<VillagePeopleState> baseModel,
            LivingEntity entity,
            ItemStack stack,
            String armBoneName,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ModelPart arm = baseModel.bone(armBoneName);
        if (arm == null) {
            return;
        }
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart body = baseModel.bone("body");
        if (body != null) {
            body.translateAndRotate(poseStack);
        }
        arm.translateAndRotate(poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate((leftHand ? -1 : 1) * 0.025F, 0.06F, -0.225F);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                entity, stack,
                leftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                leftHand, poseStack, bufferSource, entity.level(), packedLight, OverlayTexture.NO_OVERLAY, entity.getId()
        );
        poseStack.popPose();
    }

    private static void renderAllayHeldItemLegacy(
            VillagePeopleModel<VillagePeopleState> baseModel,
            LivingEntity entity,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        ItemStack stack = !entity.getMainHandItem().isEmpty() ? entity.getMainHandItem() : entity.getOffhandItem();
        if (stack.isEmpty()) {
            return;
        }
        baseModel.setupAnim(vp);
        poseStack.pushPose();
        ModelPart root = baseModel.bone("root");
        if (root != null) {
            root.translateAndRotate(poseStack);
        }
        ModelPart body = baseModel.bone("body");
        if (body != null) {
            body.translateAndRotate(poseStack);
        }
        poseStack.translate(0.0F, 0.04F, -0.24F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(0.55F, 0.55F, 0.55F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false,
                poseStack, bufferSource, entity.level(), packedLight, OverlayTexture.NO_OVERLAY, entity.getId()
        );
        poseStack.popPose();
    }

    private static void renderSolidLegacy(
            VillagePeopleModel<VillagePeopleState> model,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            ResourceLocation texture,
            int packedLight,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            int overlayCoords,
            int tintColor
    ) {
        RenderType renderType;
        if (translucent) {
            renderType = RenderType.entityTranslucentCull(texture);
        } else if (bodyVisible) {
            renderType = RenderType.entityCutoutNoCull(texture);
        } else if (glowing) {
            renderType = RenderType.outline(texture);
        } else {
            return;
        }

        model.setupAnim(vp);
        VertexConsumer consumer = bufferSource.getBuffer(renderType);
        model.renderToBuffer(poseStack, consumer, packedLight, overlayCoords, tintColor);
    }

    private static void renderEmissiveLegacy(
            VillagePeopleModel<VillagePeopleState> model,
            VillagePeopleState vp,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            ResourceLocation emissiveTexture
    ) {
        model.setupAnim(vp);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.eyes(emissiveTexture));
        model.renderToBuffer(poseStack, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
    }

    @Nullable
    private static ResourceLocation resolveFirstTextureLegacy(@Nullable String... candidatePaths) {
        for (String path : candidatePaths) {
            if (path == null || path.isEmpty()) {
                continue;
            }
            ResourceLocation id = VillagePeople.id(path);
            if (MobModelRegistry.hasTexture(id)) {
                return id;
            }
        }
        return null;
    }
    *///?}

    /**
     * Returns {@code true} for vanilla {@link RenderLayer} instances whose visuals are replaced
     * by VillagePeople's custom 3D models, attachments, crackiness, and held-item rendering.
     * Non-conflicting vanilla and third-party layers ({@code HumanoidArmorLayer},
     * {@code CustomHeadLayer}, {@code WingsLayer}/{@code ElytraLayer}, and modded overlays)
     * return {@code false} so they continue rendering normally.
     */
    public static boolean isReplacedVanillaLayer(@Nullable RenderLayer<?, ?> layer) {
        return layer != null && isReplacedVanillaLayerClass(layer.getClass());
    }

    public static boolean isReplacedVanillaLayerClass(@Nullable Class<?> layerClass) {
        if (layerClass == null) {
            return false;
        }
        boolean replaced = VillagerProfessionLayer.class.isAssignableFrom(layerClass)
                || CrossedArmsItemLayer.class.isAssignableFrom(layerClass)
                || WitchItemLayer.class.isAssignableFrom(layerClass)
                || LlamaDecorLayer.class.isAssignableFrom(layerClass)
                || CatCollarLayer.class.isAssignableFrom(layerClass)
                || IronGolemCrackinessLayer.class.isAssignableFrom(layerClass)
                || IronGolemFlowerLayer.class.isAssignableFrom(layerClass)
                || SnowGolemHeadLayer.class.isAssignableFrom(layerClass)
                || ItemInHandLayer.class.isAssignableFrom(layerClass);
        //? if >=1.21.11 {
        replaced = replaced
                || LivingEntityEmissiveLayer.class.isAssignableFrom(layerClass)
                || BlockDecorationLayer.class.isAssignableFrom(layerClass);
        //?}
        return replaced;
    }

    /**
     * Clean-room ARGB tint palette for all 16 Minecraft dye colors (used by Village Cat
     * collars and Regular Llama woven wool carpets identically across 1.21.1 - 26.4.1).
     */
    public static int dyeColorArgb(@Nullable String colorName) {
        if (colorName == null) {
            return 0xFFFFFFFF;
        }
        return switch (colorName.toLowerCase(Locale.ROOT)) {
            case "white" -> 0xFFF9FFFE;
            case "orange" -> 0xFFF9801D;
            case "magenta" -> 0xFFC74EBD;
            case "light_blue" -> 0xFF3AB3DA;
            case "yellow" -> 0xFFFED83D;
            case "lime" -> 0xFF80C71F;
            case "pink" -> 0xFFF38BAA;
            case "gray" -> 0xFF474F52;
            case "light_gray" -> 0xFF9D9D97;
            case "cyan" -> 0xFF169C9C;
            case "purple" -> 0xFF8932B8;
            case "blue" -> 0xFF3C44AA;
            case "brown" -> 0xFF835432;
            case "green" -> 0xFF5E7C16;
            case "red" -> 0xFFB02E26;
            case "black" -> 0xFF1D1D21;
            default -> 0xFFFFFFFF;
        };
    }

    public static int multiplyArgb(int a, int b) {
        int alpha = ((a >>> 24) & 0xFF) * ((b >>> 24) & 0xFF) / 255;
        int red = ((a >>> 16) & 0xFF) * ((b >>> 16) & 0xFF) / 255;
        int green = ((a >>> 8) & 0xFF) * ((b >>> 8) & 0xFF) / 255;
        int blue = (a & 0xFF) * (b & 0xFF) / 255;
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    public static String levelTextureSlug(int level) {
        return switch (Math.max(1, Math.min(5, level))) {
            case 1 -> "level_1_stone";
            case 2 -> "level_2_iron";
            case 3 -> "level_3_gold";
            case 4 -> "level_4_emerald";
            default -> "level_5_diamond";
        };
    }
}
