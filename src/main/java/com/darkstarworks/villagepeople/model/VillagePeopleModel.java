package com.darkstarworks.villagepeople.model;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Runtime {@link Model} backed by a hot-reloadable {@link BakedMobModel}.
 */
//? if >=1.21.11 {
public final class VillagePeopleModel<S> extends Model<S> {
//?} else {
/*public final class VillagePeopleModel<S> extends Model {
*///?}
    @FunctionalInterface
    public interface Animator<S> {
        void animate(VillagePeopleModel<S> model, S state);
    }

    public enum PassMode {
        /** Renders non-emissive bones; emissive bones keep transforms but skip drawing. */
        SOLID_ONLY,
        /** Renders only emissive bones; non-emissive parent bones keep transforms for inheritance. */
        EMISSIVE_ONLY,
        /** Renders all bones regardless of emissive flag. */
        ALL_BONES
    }

    //? if <1.21.11 {
    /*private final ModelPart root;
    *///?}
    private final Map<String, ModelPart> bones;
    private final Map<String, PartPose> initialPoses;
    private final Set<String> emissiveBones;
    private final PassMode passMode;
    private final Animator<S> animator;

    //? if >=1.21.11 {
    public VillagePeopleModel(
            BakedMobModel baked,
            PassMode passMode,
            Function<Identifier, RenderType> renderTypeFn,
            Animator<S> animator
    ) {
        this(baked.instantiate(), passMode, renderTypeFn, animator);
    }

    private VillagePeopleModel(
            BakedMobModel.BakedInstance instance,
            PassMode passMode,
            Function<Identifier, RenderType> renderTypeFn,
            Animator<S> animator
    ) {
        super(instance.root(), renderTypeFn);
        this.bones = instance.bones();
        this.initialPoses = instance.initialPoses();
        this.emissiveBones = instance.emissiveBoneNames();
        this.passMode = passMode;
        this.animator = animator;
    }

    public static <S> VillagePeopleModel<S> solid(BakedMobModel baked, Animator<S> animator) {
        //? if >=26.1 {
        return new VillagePeopleModel<>(baked, PassMode.SOLID_ONLY, RenderTypes::entityCutout, animator);
        //?} else {
        /*return new VillagePeopleModel<>(baked, PassMode.SOLID_ONLY, RenderTypes::entityCutoutNoCull, animator);
        *///?}
    }

    public static <S> VillagePeopleModel<S> emissive(BakedMobModel baked, Animator<S> animator) {
        return new VillagePeopleModel<>(baked, PassMode.EMISSIVE_ONLY, RenderTypes::eyes, animator);
    }

    public static <S> VillagePeopleModel<S> overlay(BakedMobModel baked, Animator<S> animator) {
        //? if >=26.1 {
        return new VillagePeopleModel<>(baked, PassMode.ALL_BONES, RenderTypes::entityCutout, animator);
        //?} else {
        /*return new VillagePeopleModel<>(baked, PassMode.ALL_BONES, RenderTypes::entityCutoutNoCull, animator);
        *///?}
    }

    @Override
    public void setupAnim(S state) {
        resetAllBones();
        applyPassMask();
        if (animator != null) {
            animator.animate(this, state);
        }
    }
    //?} else {
    /*public VillagePeopleModel(
            BakedMobModel baked,
            PassMode passMode,
            Function<ResourceLocation, RenderType> renderTypeFn,
            Animator<S> animator
    ) {
        this(baked.instantiate(), passMode, renderTypeFn, animator);
    }

    private VillagePeopleModel(
            BakedMobModel.BakedInstance instance,
            PassMode passMode,
            Function<ResourceLocation, RenderType> renderTypeFn,
            Animator<S> animator
    ) {
        super(renderTypeFn);
        this.root = instance.root();
        this.bones = instance.bones();
        this.initialPoses = instance.initialPoses();
        this.emissiveBones = instance.emissiveBoneNames();
        this.passMode = passMode;
        this.animator = animator;
    }

    public static <S> VillagePeopleModel<S> solid(BakedMobModel baked, Animator<S> animator) {
        return new VillagePeopleModel<>(baked, PassMode.SOLID_ONLY, RenderType::entityCutoutNoCull, animator);
    }

    public static <S> VillagePeopleModel<S> emissive(BakedMobModel baked, Animator<S> animator) {
        return new VillagePeopleModel<>(baked, PassMode.EMISSIVE_ONLY, RenderType::eyes, animator);
    }

    public static <S> VillagePeopleModel<S> overlay(BakedMobModel baked, Animator<S> animator) {
        return new VillagePeopleModel<>(baked, PassMode.ALL_BONES, RenderType::entityCutoutNoCull, animator);
    }

    public void setupAnim(S state) {
        resetAllBones();
        applyPassMask();
        if (animator != null) {
            animator.animate(this, state);
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, color);
    }
    *///?}

    public void resetAllBones() {
        for (Map.Entry<String, ModelPart> entry : bones.entrySet()) {
            ModelPart part = entry.getValue();
            PartPose pose = initialPoses.get(entry.getKey());
            if (pose != null) {
                part.loadPose(pose);
            } else {
                part.resetPose();
            }
            part.visible = true;
            part.skipDraw = false;
        }
    }

    private void applyPassMask() {
        if (passMode == PassMode.ALL_BONES) {
            return;
        }
        for (Map.Entry<String, ModelPart> entry : bones.entrySet()) {
            boolean isEmissive = emissiveBones.contains(entry.getKey());
            if (passMode == PassMode.SOLID_ONLY) {
                entry.getValue().skipDraw = isEmissive;
            } else if (passMode == PassMode.EMISSIVE_ONLY) {
                entry.getValue().skipDraw = !isEmissive;
            }
        }
    }

    @Nullable
    public ModelPart bone(String name) {
        return bones.get(name);
    }

    public boolean hasBone(String name) {
        return bones.containsKey(name);
    }

    public void addPos(String name, float dx, float dy, float dz) {
        ModelPart part = bones.get(name);
        if (part != null) {
            part.x += dx;
            part.y += dy;
            part.z += dz;
        }
    }

    public void setRot(String name, float xRot, float yRot, float zRot) {
        ModelPart part = bones.get(name);
        if (part != null) {
            part.xRot = xRot;
            part.yRot = yRot;
            part.zRot = zRot;
        }
    }

    public void addRot(String name, float dxRot, float dyRot, float dzRot) {
        ModelPart part = bones.get(name);
        if (part != null) {
            part.xRot += dxRot;
            part.yRot += dyRot;
            part.zRot += dzRot;
        }
    }

    public void setScale(String name, float sx, float sy, float sz) {
        ModelPart part = bones.get(name);
        if (part != null) {
            part.xScale = sx;
            part.yScale = sy;
            part.zScale = sz;
        }
    }

    public void setVisible(String name, boolean visible) {
        ModelPart part = bones.get(name);
        if (part != null) {
            part.visible = visible;
        }
    }
}
