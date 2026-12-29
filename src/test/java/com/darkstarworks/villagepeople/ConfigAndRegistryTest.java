package com.darkstarworks.villagepeople;

import com.darkstarworks.villagepeople.config.VillagePeopleConfig;
import com.darkstarworks.villagepeople.model.BakedMobModel;
import com.darkstarworks.villagepeople.model.MobModelDefinition;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import com.darkstarworks.villagepeople.model.VillagePeopleModel;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies client config persistence/fallback, JSON mob schema validation,
 * F3+T hot-reload cache invalidation in MobModelRegistry, and en_us.json completeness.
 */
class ConfigAndRegistryTest {

    @Test
    void configRoundTripsAndRecoversFromMalformedJson(@TempDir Path tempDir) throws Exception {
        Path cfgFile = tempDir.resolve("villagepeople-client.json");

        // First load creates defaults on disk
        VillagePeopleConfig created = VillagePeopleConfig.loadOrCreate(cfgFile);
        assertTrue(Files.isRegularFile(cfgFile));
        assertTrue(created.enableVillagers);
        assertTrue(created.enableProfessionLevelBadges);
        assertTrue(created.enableIronGolemEmissiveEyes);

        // Toggle options, save, and reload
        created.enableVillagers = false;
        created.enableProfessionLevelBadges = false;
        created.enableIronGolemEmissiveEyes = false;
        created.enableZombieVillagerEmissiveEyes = false;
        created.enableWitch = false;
        created.enableSnowGolem = false;
        created.enableRavager = false;
        created.enableVex = false;
        created.enableAllay = false;
        created.enableIllusioner = false;
        created.enableCopperGolem = false;
        created.enableCat = false;
        created.enableLlama = false;
        created.enableSoundReactions = false;
        created.enableRavagerEmissiveEyes = false;
        created.enableSpiritEmissiveGlow = false;
        created.enableDebugLogging = true;
        created.saveQuietly(cfgFile);

        VillagePeopleConfig reloaded = VillagePeopleConfig.loadOrCreate(cfgFile);
        assertFalse(reloaded.enableVillagers);
        assertFalse(reloaded.enableProfessionLevelBadges);
        assertFalse(reloaded.enableIronGolemEmissiveEyes);
        assertFalse(reloaded.enableZombieVillagerEmissiveEyes);
        assertFalse(reloaded.enableWitch);
        assertFalse(reloaded.enableSnowGolem);
        assertFalse(reloaded.enableRavager);
        assertFalse(reloaded.enableVex);
        assertFalse(reloaded.enableAllay);
        assertFalse(reloaded.enableIllusioner);
        assertFalse(reloaded.enableCopperGolem);
        assertFalse(reloaded.enableCat);
        assertFalse(reloaded.enableLlama);
        assertFalse(reloaded.enableSoundReactions);
        assertFalse(reloaded.enableRavagerEmissiveEyes);
        assertFalse(reloaded.enableSpiritEmissiveGlow);
        assertTrue(reloaded.enablePillager);
        assertTrue(reloaded.enableDebugLogging);
        assertTrue(reloaded.enableIronGolem);

        // resetDefaults restores every toggle including debug logging
        reloaded.resetDefaults();
        assertTrue(reloaded.enableVillagers);
        assertTrue(reloaded.enableProfessionLevelBadges);
        assertTrue(reloaded.enableIronGolemEmissiveEyes);
        assertTrue(reloaded.enableZombieVillagerEmissiveEyes);
        assertTrue(reloaded.enableWitch);
        assertTrue(reloaded.enableSnowGolem);
        assertTrue(reloaded.enableRavager);
        assertTrue(reloaded.enableVex);
        assertTrue(reloaded.enableAllay);
        assertTrue(reloaded.enableIllusioner);
        assertTrue(reloaded.enableCopperGolem);
        assertTrue(reloaded.enableCat);
        assertTrue(reloaded.enableLlama);
        assertTrue(reloaded.enableSoundReactions);
        assertTrue(reloaded.enableRavagerEmissiveEyes);
        assertTrue(reloaded.enableSpiritEmissiveGlow);
        assertFalse(reloaded.enableDebugLogging);

        // Corrupted JSON falls back cleanly to defaults without throwing
        Files.writeString(cfgFile, "{ not valid json !!!", StandardCharsets.UTF_8);
        VillagePeopleConfig recovered = VillagePeopleConfig.loadOrCreate(cfgFile);
        assertTrue(recovered.enableVillagers);
        assertTrue(recovered.enableProfessionGear);
    }

    @Test
    void mobModelDefinitionRejectsInvalidFormatAndDimensions() {
        JsonObject badVersion = JsonParser.parseString("{\"format_version\": 99, \"texture_width\": 64, \"texture_height\": 64, \"bones\": []}").getAsJsonObject();
        assertThrows(JsonParseException.class, () -> MobModelDefinition.fromJson(badVersion, "bad_version"));

        JsonObject badTex = JsonParser.parseString("{\"format_version\": 1, \"texture_width\": 0, \"texture_height\": 64, \"bones\": []}").getAsJsonObject();
        assertThrows(JsonParseException.class, () -> MobModelDefinition.fromJson(badTex, "bad_tex"));

        JsonObject minimal = JsonParser.parseString("{\"format_version\": 1, \"bones\": []}").getAsJsonObject();
        MobModelDefinition parsed = MobModelDefinition.fromJson(minimal, "minimal");
        assertEquals("minimal", parsed.name());
        assertEquals(64, parsed.textureWidth());
        assertEquals(64, parsed.textureHeight());
        assertTrue(parsed.bones().isEmpty());
    }

    @Test
    void registryReloadIncrementsGenerationAndInvalidatesCachedModels() throws Exception {
        BakedMobModel ironGolem;
        try (InputStream in = getClass().getResourceAsStream("/assets/villagepeople/models/mob/iron_golem/default.json")) {
            assertNotNull(in);
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            ironGolem = BakedMobModel.bake("iron_golem/default", MobModelDefinition.fromJson(json, "iron_golem/default"));
        }

        int genBefore = MobModelRegistry.generation();
        var texId = VillagePeople.id("textures/entity/iron_golem/iron_golem.png");
        MobModelRegistry.update(Map.of("iron_golem/default", ironGolem), Set.of(texId));

        assertEquals(genBefore + 1, MobModelRegistry.generation());
        assertEquals(1, MobModelRegistry.modelCount());
        assertTrue(MobModelRegistry.hasTexture(texId));
        assertFalse(MobModelRegistry.hasTexture(VillagePeople.id("textures/entity/nonexistent.png")));

        VillagePeopleModel<Void> solid1 = MobModelRegistry.getOrCreateModel(
                "iron_golem/default", "golem", VillagePeopleModel.PassMode.SOLID_ONLY, null
        );
        VillagePeopleModel<Void> solid1Cached = MobModelRegistry.getOrCreateModel(
                "iron_golem/default", "golem", VillagePeopleModel.PassMode.SOLID_ONLY, null
        );
        VillagePeopleModel<Void> emissive1 = MobModelRegistry.getOrCreateModel(
                "iron_golem/default", "golem", VillagePeopleModel.PassMode.EMISSIVE_ONLY, null
        );
        assertNotNull(solid1);
        assertSame(solid1, solid1Cached, "Same generation must reuse cached Model instance");
        assertNotNull(emissive1);
        assertNotSame(solid1, emissive1, "SOLID_ONLY and EMISSIVE_ONLY must have distinct instances");

        // Simulating F3+T resource reload must flush cache and yield a fresh Model instance
        MobModelRegistry.update(Map.of("iron_golem/default", ironGolem), Set.of(texId));
        assertEquals(genBefore + 2, MobModelRegistry.generation());
        VillagePeopleModel<Void> solid2 = MobModelRegistry.getOrCreateModel(
                "iron_golem/default", "golem", VillagePeopleModel.PassMode.SOLID_ONLY, null
        );
        assertNotNull(solid2);
        assertNotSame(solid1, solid2, "Reload generation bump must invalidate stale cached Model");
    }

    @Test
    void englishLangFileContainsAllConfigAndCommandKeys() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/assets/villagepeople/lang/en_us.json")) {
            assertNotNull(in, "Missing assets/villagepeople/lang/en_us.json");
            JsonObject lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            String[] requiredKeys = {
                    "screen.villagepeople.config.title",
                    "screen.villagepeople.config.subtitle",
                    "tab.villagepeople.mobs",
                    "tab.villagepeople.friendly",
                    "tab.villagepeople.raiders",
                    "tab.villagepeople.features",
                    "option.villagepeople.villagers",
                    "option.villagepeople.villagers.tooltip",
                    "option.villagepeople.zombie_villagers",
                    "option.villagepeople.wandering_trader",
                    "option.villagepeople.trader_llama",
                    "option.villagepeople.iron_golem",
                    "option.villagepeople.witch",
                    "option.villagepeople.pillager",
                    "option.villagepeople.vindicator",
                    "option.villagepeople.evoker",
                    "option.villagepeople.illusioner",
                    "option.villagepeople.illusioner.tooltip",
                    "option.villagepeople.snow_golem",
                    "option.villagepeople.ravager",
                    "option.villagepeople.ravager.tooltip",
                    "option.villagepeople.vex",
                    "option.villagepeople.vex.tooltip",
                    "option.villagepeople.allay",
                    "option.villagepeople.allay.tooltip",
                    "option.villagepeople.copper_golem",
                    "option.villagepeople.copper_golem.tooltip",
                    "option.villagepeople.cat",
                    "option.villagepeople.cat.tooltip",
                    "option.villagepeople.llama",
                    "option.villagepeople.llama.tooltip",
                    "option.villagepeople.profession_gear",
                    "option.villagepeople.level_badges",
                    "option.villagepeople.biome_variants",
                    "option.villagepeople.face_animations",
                    "option.villagepeople.sound_reactions",
                    "option.villagepeople.sound_reactions.tooltip",
                    "option.villagepeople.emissive_layers",
                    "option.villagepeople.golem_emissive_eyes",
                    "option.villagepeople.zombie_emissive_eyes",
                    "option.villagepeople.ravager_emissive_eyes",
                    "option.villagepeople.ravager_emissive_eyes.tooltip",
                    "option.villagepeople.spirit_emissive_glow",
                    "option.villagepeople.spirit_emissive_glow.tooltip",
                    "button.villagepeople.reset",
                    "button.villagepeople.done",
                    "command.villagepeople.status",
                    "command.villagepeople.reloaded"
            };
            for (String key : requiredKeys) {
                assertTrue(lang.has(key), "Missing en_us.json key: " + key);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank en_us.json value: " + key);
            }
        }
    }
}
