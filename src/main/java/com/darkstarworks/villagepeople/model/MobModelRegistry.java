package com.darkstarworks.villagepeople.model;

import com.darkstarworks.villagepeople.VillagePeople;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe runtime registry of baked mob models and available texture identifiers,
 * atomically swapped on every client resource reload ({@code F3+T}).
 */
public final class MobModelRegistry {
    private static volatile Snapshot current = new Snapshot(Map.of(), Set.of(), 0);
    private static final AtomicInteger GENERATION = new AtomicInteger(0);
    private static final Map<CacheKey, VillagePeopleModel<?>> MODEL_CACHE = new ConcurrentHashMap<>();

    private MobModelRegistry() {}

    //? if >=1.21.11 {
    public static void update(Map<String, BakedMobModel> models, Set<Identifier> availableTextures) {
    //?} else {
    /*public static void update(Map<String, BakedMobModel> models, Set<ResourceLocation> availableTextures) {
    *///?}
        int gen = GENERATION.incrementAndGet();
        current = new Snapshot(
                Collections.unmodifiableMap(models),
                Collections.unmodifiableSet(availableTextures),
                gen
        );
        MODEL_CACHE.clear();
        VillagePeople.LOGGER.info(
                "Loaded {} VillagePeople mob models and {} entity textures (reload #{})",
                models.size(), availableTextures.size(), gen
        );
    }

    public static int generation() {
        return current.generation();
    }

    @Nullable
    public static BakedMobModel getBaked(String key) {
        return current.models().get(key);
    }

    //? if >=1.21.11 {
    public static boolean hasTexture(Identifier textureId) {
        return current.textures().contains(textureId);
    }
    //?} else {
    /*public static boolean hasTexture(ResourceLocation textureId) {
        return current.textures().contains(textureId);
    }
    *///?}

    public static int modelCount() {
        return current.models().size();
    }

    @SuppressWarnings("unchecked")
    @Nullable
    public static <S> VillagePeopleModel<S> getOrCreateModel(
            String key,
            String animatorKey,
            VillagePeopleModel.PassMode passMode,
            VillagePeopleModel.Animator<S> animator
    ) {
        Snapshot snap = current;
        BakedMobModel baked = snap.models().get(key);
        if (baked == null) {
            return null;
        }
        if (passMode == VillagePeopleModel.PassMode.EMISSIVE_ONLY && !baked.hasEmissiveBones()) {
            return null;
        }
        CacheKey cacheKey = new CacheKey(key, animatorKey, passMode, snap.generation());
        return (VillagePeopleModel<S>) MODEL_CACHE.computeIfAbsent(cacheKey, k -> switch (passMode) {
            case SOLID_ONLY -> VillagePeopleModel.solid(baked, animator);
            case EMISSIVE_ONLY -> VillagePeopleModel.emissive(baked, animator);
            case ALL_BONES -> VillagePeopleModel.overlay(baked, animator);
        });
    }

    //? if >=1.21.11 {
    private record Snapshot(
            Map<String, BakedMobModel> models,
            Set<Identifier> textures,
            int generation
    ) {}
    //?} else {
    /*private record Snapshot(
            Map<String, BakedMobModel> models,
            Set<ResourceLocation> textures,
            int generation
    ) {}
    *///?}

    private record CacheKey(
            String modelKey,
            String animatorKey,
            VillagePeopleModel.PassMode passMode,
            int generation
    ) {}
}
