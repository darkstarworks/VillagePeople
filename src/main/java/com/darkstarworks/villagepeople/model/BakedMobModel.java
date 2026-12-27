package com.darkstarworks.villagepeople.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Compiles a {@link MobModelDefinition} into vanilla {@link LayerDefinition} and {@link ModelPart}
 * hierarchies, keeping full compatibility with Sodium, Iris shaders, and 26.4 Vulkan.
 */
public final class BakedMobModel {
    private final String key;
    private final MobModelDefinition definition;
    private final LayerDefinition layerDefinition;
    private final Set<String> emissiveBoneNames;
    private final boolean hasEmissiveBones;

    private BakedMobModel(
            String key,
            MobModelDefinition definition,
            LayerDefinition layerDefinition,
            Set<String> emissiveBoneNames
    ) {
        this.key = key;
        this.definition = definition;
        this.layerDefinition = layerDefinition;
        this.emissiveBoneNames = Set.copyOf(emissiveBoneNames);
        this.hasEmissiveBones = !emissiveBoneNames.isEmpty();
    }

    public static BakedMobModel bake(String key, MobModelDefinition def) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Set<String> emissiveBones = new HashSet<>();

        for (MobModelDefinition.BoneDef bone : def.bones()) {
            addBoneRecursive(root, bone, false, emissiveBones);
        }

        LayerDefinition layer = LayerDefinition.create(mesh, def.textureWidth(), def.textureHeight());
        return new BakedMobModel(key, def, layer, emissiveBones);
    }

    private static void addBoneRecursive(
            PartDefinition parent,
            MobModelDefinition.BoneDef bone,
            boolean parentEmissive,
            Set<String> emissiveBones
    ) {
        boolean isEmissive = parentEmissive || bone.emissive();
        if (isEmissive) {
            emissiveBones.add(bone.name());
        }

        CubeListBuilder builder = CubeListBuilder.create();
        for (MobModelDefinition.CubeDef cube : bone.cubes()) {
            builder.texOffs(cube.uvU(), cube.uvV());
            builder.mirror(cube.mirror());
            CubeDeformation deform = Math.abs(cube.inflate()) > 1e-5F
                    ? new CubeDeformation(cube.inflate())
                    : CubeDeformation.NONE;
            builder.addBox(
                    cube.originX(), cube.originY(), cube.originZ(),
                    cube.sizeX(), cube.sizeY(), cube.sizeZ(),
                    deform
            );
        }

        PartPose pose = PartPose.offsetAndRotation(
                bone.pivotX(), bone.pivotY(), bone.pivotZ(),
                bone.rotX(), bone.rotY(), bone.rotZ()
        );
        PartDefinition part = parent.addOrReplaceChild(bone.name(), builder, pose);

        for (MobModelDefinition.BoneDef child : bone.children()) {
            addBoneRecursive(part, child, isEmissive, emissiveBones);
        }
    }

    public String key() {
        return key;
    }

    public MobModelDefinition definition() {
        return definition;
    }

    public boolean hasEmissiveBones() {
        return hasEmissiveBones;
    }

    public Set<String> emissiveBoneNames() {
        return emissiveBoneNames;
    }

    /**
     * Bakes a fresh {@link ModelPart} instance along with a flat name lookup table and initial pose map.
     */
    public BakedInstance instantiate() {
        ModelPart root = layerDefinition.bakeRoot();
        Map<String, ModelPart> bones = new HashMap<>();
        Map<String, PartPose> initialPoses = new HashMap<>();
        collectBones(root, definition.bones(), bones, initialPoses);
        return new BakedInstance(root, Map.copyOf(bones), Map.copyOf(initialPoses), emissiveBoneNames);
    }

    private static void collectBones(
            ModelPart parent,
            java.util.List<MobModelDefinition.BoneDef> defs,
            Map<String, ModelPart> bones,
            Map<String, PartPose> initialPoses
    ) {
        for (MobModelDefinition.BoneDef def : defs) {
            if (parent.hasChild(def.name())) {
                ModelPart child = parent.getChild(def.name());
                bones.putIfAbsent(def.name(), child);
                initialPoses.putIfAbsent(def.name(), child.getInitialPose());
                collectBones(child, def.children(), bones, initialPoses);
            }
        }
    }

    public record BakedInstance(
            ModelPart root,
            Map<String, ModelPart> bones,
            Map<String, PartPose> initialPoses,
            Set<String> emissiveBoneNames
    ) {}
}
