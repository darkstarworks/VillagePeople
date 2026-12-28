package com.darkstarworks.villagepeople;

import com.darkstarworks.villagepeople.animation.AnimationMath;
import com.darkstarworks.villagepeople.animation.FaceAnimationHelper;
import com.darkstarworks.villagepeople.model.BakedMobModel;
import com.darkstarworks.villagepeople.model.MobModelDefinition;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.darkstarworks.villagepeople.render.VillagePeopleRenderDispatcher;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemFlowerLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.LlamaDecorLayer;
import net.minecraft.client.renderer.entity.layers.SnowGolemHeadLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.layers.WitchItemLayer;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MobModelBakingTest {
    private static final List<String> ALL_V1_MODELS = List.of(
            "villager/adult",
            "villager/baby",
            "villager/level_badge",
            "villager/biome/ice_caves",
            "villager/biome/ice_caves_baby",
            "villager/biome/snow",
            "villager/biome/snow_baby",
            "villager/biome/desert",
            "villager/biome/desert_baby",
            "villager/biome/swamp",
            "villager/biome/swamp_baby",
            "villager/biome/taiga",
            "villager/biome/jungle",
            "villager/biome/savanna",
            "villager/profession/armorer",
            "villager/profession/butcher",
            "villager/profession/cartographer",
            "villager/profession/cleric",
            "villager/profession/farmer",
            "villager/profession/fisherman",
            "villager/profession/fletcher",
            "villager/profession/leatherworker",
            "villager/profession/librarian",
            "villager/profession/mason",
            "villager/profession/nitwit",
            "villager/profession/shepherd",
            "villager/profession/toolsmith",
            "villager/profession/weaponsmith",
            "zombie_villager/adult",
            "zombie_villager/baby",
            "wandering_trader/default",
            "wandering_trader/ice_caves",
            "trader_llama/adult",
            "trader_llama/baby",
            "trader_llama/gear_adult",
            "trader_llama/gear_baby",
            "trader_llama/gear_ice_caves",
            "iron_golem/default",
            "witch/default",
            "pillager/default",
            "vindicator/default",
            "evoker/default",
            "illusioner/default",
            "snow_golem/default",
            "ravager/default",
            "vex/default",
            "allay/default"
    );

    @Test
    void all47ModelsParseAndBakeIntoVanillaModelParts() throws Exception {
        assertEquals(47, ALL_V1_MODELS.size(), "Expected 47 mob models");
        int emissiveModels = 0;
        for (String key : ALL_V1_MODELS) {
            String resourcePath = "/assets/villagepeople/models/mob/" + key + ".json";
            try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
                assertNotNull(in, "Missing exported mob model resource: " + resourcePath);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                MobModelDefinition def = MobModelDefinition.fromJson(json, key);
                BakedMobModel baked = BakedMobModel.bake(key, def);
                BakedMobModel.BakedInstance instance = baked.instantiate();
                assertFalse(instance.bones().isEmpty(), "Model baked zero bones: " + key);
                assertTrue(instance.bones().containsKey("root"), "Model missing root bone: " + key);

                VillagePeopleModel<Void> solid = VillagePeopleModel.solid(baked, null);
                solid.setupAnim(null);

                if (baked.hasEmissiveBones()) {
                    emissiveModels++;
                    for (String emBone : baked.emissiveBoneNames()) {
                        ModelPart solidPart = solid.bone(emBone);
                        assertNotNull(solidPart);
                        assertTrue(solidPart.skipDraw, "Emissive bone must skipDraw in SOLID_ONLY: " + key + "/" + emBone);
                    }

                    VillagePeopleModel<Void> emissive = VillagePeopleModel.emissive(baked, null);
                    emissive.setupAnim(null);
                    for (String emBone : baked.emissiveBoneNames()) {
                        ModelPart emPart = emissive.bone(emBone);
                        assertNotNull(emPart);
                        assertFalse(emPart.skipDraw, "Emissive bone must draw in EMISSIVE_ONLY: " + key + "/" + emBone);
                    }
                }
            }
        }
        assertEquals(18, emissiveModels, "Expected 18 emissive-equipped models");
    }

    @Test
    void nitwitStateDistinguishedFromTradeProfessions() {
        VillagePeopleState state = new VillagePeopleState();
        state.profession = "none";
        assertFalse(state.hasProfessionGear());
        assertFalse(state.isNitwit());

        state.profession = "nitwit";
        assertFalse(state.hasProfessionGear(), "Nitwits must not receive trade profession gear or level badges");
        assertTrue(state.isNitwit());

        state.profession = "librarian";
        assertTrue(state.hasProfessionGear());
        assertFalse(state.isNitwit());
    }

    @Test
    void renderLayerFilterReplacesOnlyConflictingVanillaLayers() {
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(VillagerProfessionLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(CrossedArmsItemLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(WitchItemLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(LlamaDecorLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(IronGolemCrackinessLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(IronGolemFlowerLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(SnowGolemHeadLayer.class));
        assertTrue(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(ItemInHandLayer.class));

        assertFalse(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(HumanoidArmorLayer.class));
        assertFalse(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(CustomHeadLayer.class));
        assertFalse(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(Object.class));
        assertFalse(VillagePeopleRenderDispatcher.isReplacedVanillaLayerClass(null));
    }

    @Test
    void professionLevelBadgeSlugsClampCleanly() {
        assertEquals("level_1_stone", VillagePeopleRenderDispatcher.levelTextureSlug(0));
        assertEquals("level_1_stone", VillagePeopleRenderDispatcher.levelTextureSlug(1));
        assertEquals("level_2_iron", VillagePeopleRenderDispatcher.levelTextureSlug(2));
        assertEquals("level_3_gold", VillagePeopleRenderDispatcher.levelTextureSlug(3));
        assertEquals("level_4_emerald", VillagePeopleRenderDispatcher.levelTextureSlug(4));
        assertEquals("level_5_diamond", VillagePeopleRenderDispatcher.levelTextureSlug(5));
        assertEquals("level_5_diamond", VillagePeopleRenderDispatcher.levelTextureSlug(9));
    }

    @Test
    void faceAnimationClampsBabyEyebrowsAndClosesSleepingEyes() throws Exception {
        BakedMobModel babyBaked = loadBaked("villager/baby");
        VillagePeopleModel<VillagePeopleState> model = VillagePeopleModel.solid(
                babyBaked,
                (m, vp) -> FaceAnimationHelper.animateFace(m, vp, 42.0F, FaceAnimationHelper.BrowLimits.BABY, false, false)
        );

        // Extreme panic on baby must stay strictly inside BABY brow clamp limits
        VillagePeopleState panicState = new VillagePeopleState();
        panicState.baby = true;
        panicState.panicking = true;
        panicState.eyeTargetX = 1.0F;
        panicState.eyeTargetY = -1.0F;

        ModelPart leftBrow = model.bone("left_eyebrow");
        assertNotNull(leftBrow);
        model.resetAllBones();
        float restY = leftBrow.y;

        model.setupAnim(panicState);
        float dy = leftBrow.y - restY;
        assertTrue(dy >= FaceAnimationHelper.BrowLimits.BABY.minY() - 1e-4F, "Baby brow exceeded upper clamp: " + dy);
        assertTrue(dy <= FaceAnimationHelper.BrowLimits.BABY.maxY() + 1e-4F, "Baby brow exceeded lower clamp: " + dy);

        // Sleeping must force eyelids closed and hide pupils
        VillagePeopleState sleepState = new VillagePeopleState();
        sleepState.baby = true;
        sleepState.sleeping = true;
        model.setupAnim(sleepState);

        ModelPart leftLid = model.bone("left_eyelid");
        ModelPart leftPupil = model.bone("left_pupil");
        assertNotNull(leftLid);
        assertNotNull(leftPupil);
        assertTrue(leftLid.visible);
        assertEquals(1.0F, leftLid.yScale, 1e-4F);
        assertFalse(leftPupil.visible);
    }

    @Test
    void deterministicBlinkCurveCyclesCleanlyAcrossSeeds() {
        for (int seed = 1; seed <= 40; seed++) {
            boolean sawOpen = false;
            boolean sawClosed = false;
            for (int step = 0; step < 500; step++) {
                float v = AnimationMath.blinkEnvelope(step * 0.5F, seed * 0x45D9F3B);
                assertFalse(Float.isNaN(v));
                assertTrue(v >= 0.0F && v <= 1.0F);
                if (v < 0.01F) sawOpen = true;
                if (v > 0.99F) sawClosed = true;
            }
            assertTrue(sawOpen && sawClosed, "Blink curve did not cycle for seed " + seed);
        }
    }

    private BakedMobModel loadBaked(String key) throws Exception {
        String resourcePath = "/assets/villagepeople/models/mob/" + key + ".json";
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            assertNotNull(in);
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            return BakedMobModel.bake(key, MobModelDefinition.fromJson(json, key));
        }
    }
}
