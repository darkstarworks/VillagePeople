package com.darkstarworks.villagepeople.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable data-driven representation of a VillagePeople mob model loaded from
 * {@code assets/villagepeople/models/mob/*.json}.
 */
public record MobModelDefinition(
        int formatVersion,
        String name,
        int textureWidth,
        int textureHeight,
        List<BoneDef> bones
) {
    public static final int SUPPORTED_FORMAT_VERSION = 1;

    public record BoneDef(
            String name,
            float pivotX,
            float pivotY,
            float pivotZ,
            float rotX,
            float rotY,
            float rotZ,
            boolean emissive,
            List<CubeDef> cubes,
            List<BoneDef> children
    ) {}

    public record CubeDef(
            float originX,
            float originY,
            float originZ,
            float sizeX,
            float sizeY,
            float sizeZ,
            int uvU,
            int uvV,
            float inflate,
            boolean mirror
    ) {}

    public static MobModelDefinition fromJson(JsonObject root, String fallbackName) {
        int formatVersion = root.has("format_version") ? root.get("format_version").getAsInt() : 1;
        if (formatVersion != SUPPORTED_FORMAT_VERSION) {
            throw new JsonParseException("Unsupported mob model format_version " + formatVersion + " in " + fallbackName);
        }

        String name = root.has("name") ? root.get("name").getAsString() : fallbackName;
        int texWidth = root.has("texture_width") ? root.get("texture_width").getAsInt() : 64;
        int texHeight = root.has("texture_height") ? root.get("texture_height").getAsInt() : 64;
        if (texWidth <= 0 || texHeight <= 0) {
            throw new JsonParseException("Invalid texture dimensions (" + texWidth + "x" + texHeight + ") in " + name);
        }

        List<BoneDef> bones = new ArrayList<>();
        if (root.has("bones") && root.get("bones").isJsonArray()) {
            for (JsonElement elem : root.getAsJsonArray("bones")) {
                if (elem.isJsonObject()) {
                    bones.add(parseBone(elem.getAsJsonObject()));
                }
            }
        }
        return new MobModelDefinition(formatVersion, name, texWidth, texHeight, List.copyOf(bones));
    }

    private static BoneDef parseBone(JsonObject obj) {
        String name = obj.has("name") ? obj.get("name").getAsString() : "bone";
        float[] pivot = readVec3(obj, "pivot", 0.0F, 0.0F, 0.0F);
        float[] rot = readVec3(obj, "rotation", 0.0F, 0.0F, 0.0F);
        boolean emissive = obj.has("emissive") && obj.get("emissive").getAsBoolean();

        List<CubeDef> cubes = new ArrayList<>();
        if (obj.has("cubes") && obj.get("cubes").isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray("cubes")) {
                if (elem.isJsonObject()) {
                    cubes.add(parseCube(elem.getAsJsonObject()));
                }
            }
        }

        List<BoneDef> children = new ArrayList<>();
        if (obj.has("children") && obj.get("children").isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray("children")) {
                if (elem.isJsonObject()) {
                    children.add(parseBone(elem.getAsJsonObject()));
                }
            }
        }

        return new BoneDef(
                name,
                pivot[0], pivot[1], pivot[2],
                rot[0], rot[1], rot[2],
                emissive,
                List.copyOf(cubes),
                List.copyOf(children)
        );
    }

    private static CubeDef parseCube(JsonObject obj) {
        float[] origin = readVec3(obj, "origin", 0.0F, 0.0F, 0.0F);
        float[] size = readVec3(obj, "size", 1.0F, 1.0F, 1.0F);
        int[] uv = readVec2Int(obj, "uv", 0, 0);
        float inflate = obj.has("inflate") ? obj.get("inflate").getAsFloat() : 0.0F;
        boolean mirror = obj.has("mirror") && obj.get("mirror").getAsBoolean();

        return new CubeDef(
                origin[0], origin[1], origin[2],
                size[0], size[1], size[2],
                uv[0], uv[1],
                inflate,
                mirror
        );
    }

    private static float[] readVec3(JsonObject obj, String key, float dx, float dy, float dz) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return new float[]{dx, dy, dz};
        }
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr.size() < 3) {
            return new float[]{dx, dy, dz};
        }
        return new float[]{
                arr.get(0).getAsFloat(),
                arr.get(1).getAsFloat(),
                arr.get(2).getAsFloat()
        };
    }

    private static int[] readVec2Int(JsonObject obj, String key, int du, int dv) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return new int[]{du, dv};
        }
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr.size() < 2) {
            return new int[]{du, dv};
        }
        return new int[]{
                arr.get(0).getAsInt(),
                arr.get(1).getAsInt()
        };
    }
}
