package com.darkstarworks.villagepeople.config;

import com.darkstarworks.villagepeople.VillagePeople;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class VillagePeopleConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "villagepeople-client.json";

    public boolean enableVillagers = true;
    public boolean enableZombieVillagers = true;
    public boolean enableWanderingTrader = true;
    public boolean enableTraderLlama = true;
    public boolean enableIronGolem = true;
    public boolean enableWitch = true;
    public boolean enablePillager = true;
    public boolean enableVindicator = true;
    public boolean enableEvoker = true;
    public boolean enableSnowGolem = true;
    public boolean enableRavager = true;
    public boolean enableVex = true;
    public boolean enableAllay = true;
    public boolean enableIllusioner = true;
    public boolean enableCopperGolem = true;
    public boolean enableCat = true;
    public boolean enableLlama = true;

    public boolean enableProfessionGear = true;
    public boolean enableProfessionLevelBadges = true;
    public boolean enableBiomeVariants = true;
    public boolean enableFaceAnimations = true;
    public boolean enableSoundReactions = true;
    public boolean enableEmissiveLayers = true;
    public boolean enableIronGolemEmissiveEyes = true;
    public boolean enableZombieVillagerEmissiveEyes = true;
    public boolean enableRavagerEmissiveEyes = true;
    public boolean enableSpiritEmissiveGlow = true;
    public boolean enableDebugLogging = false;

    public static Path resolveConfigPath() {
        Minecraft mc = Minecraft.getInstance();
        Path gameDir = (mc != null && mc.gameDirectory != null)
                ? mc.gameDirectory.toPath()
                : Path.of(".");
        return gameDir.resolve("config").resolve(FILE_NAME);
    }

    public static VillagePeopleConfig loadOrCreate() {
        return loadOrCreate(resolveConfigPath());
    }

    public static VillagePeopleConfig loadOrCreate(Path path) {
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                VillagePeopleConfig parsed = GSON.fromJson(reader, VillagePeopleConfig.class);
                if (parsed != null) {
                    return parsed;
                }
            } catch (JsonParseException e) {
                VillagePeople.LOGGER.warn("Failed to parse {}, using defaults: {}", path, e.getMessage());
                if (!keepBrokenCopy(path)) {
                    return new VillagePeopleConfig();
                }
            } catch (IOException e) {
                VillagePeople.LOGGER.warn("Failed to read {}, using defaults: {}", path, e.getMessage());
                return new VillagePeopleConfig();
            }
        }

        VillagePeopleConfig defaults = new VillagePeopleConfig();
        defaults.saveQuietly(path);
        return defaults;
    }

    private static boolean keepBrokenCopy(Path path) {
        Path backup = path.resolveSibling(path.getFileName() + ".broken");
        try {
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            VillagePeople.LOGGER.warn("Kept your unreadable settings file as {}", backup);
            return true;
        } catch (IOException e) {
            VillagePeople.LOGGER.warn("Could not back up {}, leaving it untouched: {}", path, e.getMessage());
            return false;
        }
    }

    public void resetDefaults() {
        VillagePeopleConfig defaults = new VillagePeopleConfig();
        this.enableVillagers = defaults.enableVillagers;
        this.enableZombieVillagers = defaults.enableZombieVillagers;
        this.enableWanderingTrader = defaults.enableWanderingTrader;
        this.enableTraderLlama = defaults.enableTraderLlama;
        this.enableIronGolem = defaults.enableIronGolem;
        this.enableWitch = defaults.enableWitch;
        this.enablePillager = defaults.enablePillager;
        this.enableVindicator = defaults.enableVindicator;
        this.enableEvoker = defaults.enableEvoker;
        this.enableSnowGolem = defaults.enableSnowGolem;
        this.enableRavager = defaults.enableRavager;
        this.enableVex = defaults.enableVex;
        this.enableAllay = defaults.enableAllay;
        this.enableIllusioner = defaults.enableIllusioner;
        this.enableCopperGolem = defaults.enableCopperGolem;
        this.enableCat = defaults.enableCat;
        this.enableLlama = defaults.enableLlama;
        this.enableProfessionGear = defaults.enableProfessionGear;
        this.enableProfessionLevelBadges = defaults.enableProfessionLevelBadges;
        this.enableBiomeVariants = defaults.enableBiomeVariants;
        this.enableFaceAnimations = defaults.enableFaceAnimations;
        this.enableSoundReactions = defaults.enableSoundReactions;
        this.enableEmissiveLayers = defaults.enableEmissiveLayers;
        this.enableIronGolemEmissiveEyes = defaults.enableIronGolemEmissiveEyes;
        this.enableZombieVillagerEmissiveEyes = defaults.enableZombieVillagerEmissiveEyes;
        this.enableRavagerEmissiveEyes = defaults.enableRavagerEmissiveEyes;
        this.enableSpiritEmissiveGlow = defaults.enableSpiritEmissiveGlow;
        this.enableDebugLogging = defaults.enableDebugLogging;
    }

    public void save() {
        saveQuietly(resolveConfigPath());
    }

    public void saveQuietly(Path path) {
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            VillagePeople.LOGGER.warn("Could not save settings to {}: {}", path, e.getMessage());
        }
    }
}
