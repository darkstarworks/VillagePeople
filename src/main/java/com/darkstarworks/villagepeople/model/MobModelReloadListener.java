package com.darkstarworks.villagepeople.model;

import com.darkstarworks.villagepeople.VillagePeople;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//? if fabric && <1.21.11 {
/*import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
*///?}
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client resource reload listener that loads all {@code assets/villagepeople/models/mob/**.json}
 * definitions and indexes available {@code assets/villagepeople/textures/entity/**.png} files.
 * Automatically re-runs whenever the player reloads resources ({@code F3+T}) or toggles resource packs.
 */
//? if fabric && <1.21.11 {
/*public final class MobModelReloadListener
        extends SimplePreparableReloadListener<MobModelReloadListener.PreparedData>
        implements IdentifiableResourceReloadListener {
*///?} else {
public final class MobModelReloadListener extends SimplePreparableReloadListener<MobModelReloadListener.PreparedData> {
//?}
    //? if >=1.21.11 {
    public static final Identifier RELOADER_ID = VillagePeople.id("mob_models");
    //?} else {
    /*public static final ResourceLocation RELOADER_ID = VillagePeople.id("mob_models");
    *///?}
    public static final MobModelReloadListener INSTANCE = new MobModelReloadListener();

    private static final String MODEL_PREFIX = "models/mob/";
    private static final String MODEL_SUFFIX = ".json";
    private static final String TEXTURE_PREFIX = "textures/entity";

    private MobModelReloadListener() {}

    //? if fabric && <1.21.11 {
    /*@Override
    public ResourceLocation getFabricId() {
        return RELOADER_ID;
    }
    *///?}

    @Override
    protected PreparedData prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<String, MobModelDefinition> definitions = new HashMap<>();
        //? if >=1.21.11 {
        Map<Identifier, Resource> modelResources = resourceManager.listResources(
                "models/mob",
                id -> id.getNamespace().equals(VillagePeople.MOD_ID) && id.getPath().endsWith(MODEL_SUFFIX)
        );
        for (Map.Entry<Identifier, Resource> entry : modelResources.entrySet()) {
            Identifier id = entry.getKey();
        //?} else {
        /*Map<ResourceLocation, Resource> modelResources = resourceManager.listResources(
                "models/mob",
                id -> id.getNamespace().equals(VillagePeople.MOD_ID) && id.getPath().endsWith(MODEL_SUFFIX)
        );
        for (Map.Entry<ResourceLocation, Resource> entry : modelResources.entrySet()) {
            ResourceLocation id = entry.getKey();
        *///?}
            String key = extractModelKey(id.getPath());
            if (key.isEmpty()) {
                continue;
            }
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement element = JsonParser.parseReader(reader);
                if (!element.isJsonObject()) {
                    VillagePeople.LOGGER.warn("Skipping mob model {}: root JSON must be an object", id);
                    continue;
                }
                JsonObject obj = element.getAsJsonObject();
                definitions.put(key, MobModelDefinition.fromJson(obj, key));
            } catch (Exception e) {
                VillagePeople.LOGGER.error("Failed to load mob model {}: {}", id, e.getMessage());
            }
        }

        //? if >=1.21.11 {
        Set<Identifier> textures = new HashSet<>(resourceManager.listResources(
                TEXTURE_PREFIX,
                id -> id.getNamespace().equals(VillagePeople.MOD_ID) && id.getPath().endsWith(".png")
        ).keySet());
        //?} else {
        /*Set<ResourceLocation> textures = new HashSet<>(resourceManager.listResources(
                TEXTURE_PREFIX,
                id -> id.getNamespace().equals(VillagePeople.MOD_ID) && id.getPath().endsWith(".png")
        ).keySet());
        *///?}

        return new PreparedData(definitions, textures);
    }

    @Override
    protected void apply(PreparedData prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        VillagePeople.reloadConfig();
        Map<String, BakedMobModel> bakedModels = new HashMap<>();
        for (Map.Entry<String, MobModelDefinition> entry : prepared.definitions().entrySet()) {
            try {
                bakedModels.put(entry.getKey(), BakedMobModel.bake(entry.getKey(), entry.getValue()));
            } catch (Exception e) {
                VillagePeople.LOGGER.error("Failed to bake mob model '{}': {}", entry.getKey(), e.getMessage());
            }
        }
        MobModelRegistry.update(bakedModels, prepared.textures());
        if (VillagePeople.config().enableDebugLogging) {
            List<String> sortedKeys = bakedModels.keySet().stream().sorted().toList();
            long emissiveCount = bakedModels.values().stream().filter(BakedMobModel::hasEmissiveBones).count();
            VillagePeople.LOGGER.info(
                    "[Debug] Loaded {} mob models ({} with emissive layers) and {} entity textures (gen {}): {}",
                    bakedModels.size(),
                    emissiveCount,
                    prepared.textures().size(),
                    MobModelRegistry.generation(),
                    sortedKeys
            );
        }
    }

    private static String extractModelKey(String path) {
        if (!path.startsWith(MODEL_PREFIX) || !path.endsWith(MODEL_SUFFIX)) {
            return "";
        }
        return path.substring(MODEL_PREFIX.length(), path.length() - MODEL_SUFFIX.length());
    }

    //? if >=1.21.11 {
    public record PreparedData(
            Map<String, MobModelDefinition> definitions,
            Set<Identifier> textures
    ) {}
    //?} else {
    /*public record PreparedData(
            Map<String, MobModelDefinition> definitions,
            Set<ResourceLocation> textures
    ) {}
    *///?}
}
