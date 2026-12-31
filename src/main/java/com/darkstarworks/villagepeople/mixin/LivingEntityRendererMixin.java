package com.darkstarworks.villagepeople.mixin;

import com.darkstarworks.villagepeople.animation.HumanoidBodyAnimator;
import com.darkstarworks.villagepeople.render.VillagePeopleRenderDispatcher;
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import com.darkstarworks.villagepeople.state.VillagePeopleStateExtractor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import net.minecraft.util.ARGB;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<
        T extends LivingEntity,
        S extends LivingEntityRenderState,
        M extends EntityModel<? super S>
> extends EntityRenderer<T, S> {

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Shadow
    protected M model;

    @Shadow
    @Final
    protected List<RenderLayer<S, M>> layers;

    @Shadow
    protected abstract boolean isBodyVisible(S state);

    @Shadow
    protected abstract float getWhiteOverlayProgress(S state);

    @Shadow
    protected abstract int getModelTint(S state);

    @Shadow
    protected abstract boolean shouldRenderLayers(S state);

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void villagePeople$extractState(T entity, S state, float partialTick, CallbackInfo ci) {
        VillagePeopleStateExtractor.extract(entity, state, partialTick);
    }

    //? if >=26.1 {
    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"
            ),
            cancellable = true
    )
    //?} else {
    /*@Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"
            ),
            cancellable = true
    )
    *///?}
    private void villagePeople$submitCustomModel(
            S state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState cameraRenderState,
            CallbackInfo ci
    ) {
        boolean bodyVisible = this.isBodyVisible(state);
        boolean translucent = !bodyVisible && !state.isInvisibleToPlayer;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, this.getWhiteOverlayProgress(state));
        int baseTint = translucent ? 654311423 : -1;
        int tint = ARGB.multiply(baseTint, this.getModelTint(state));

        VillagePeopleState vp = VillagePeopleStateHolder.of(state);
        if (vp.followArmorPose && this.model instanceof HumanoidModel<?> humanoid) {
            this.model.setupAnim(state);
            HumanoidBodyAnimator.captureArmorPose(humanoid, vp);
        }

        if (VillagePeopleRenderDispatcher.trySubmit(
                (LivingEntityRenderer<?, ?, ?>) (Object) this,
                state,
                poseStack,
                submitNodeCollector,
                bodyVisible,
                translucent,
                overlay,
                tint
        )) {
            if (this.shouldRenderLayers(state) && !this.layers.isEmpty()) {
                this.model.setupAnim(state);
                for (RenderLayer<S, M> layer : this.layers) {
                    if (!VillagePeopleRenderDispatcher.isReplacedVanillaLayer(layer)) {
                        layer.submit(poseStack, submitNodeCollector, state.lightCoords, state, state.yRot, state.xRot);
                    }
                }
            }
            poseStack.popPose();
            super.submit(state, poseStack, submitNodeCollector, cameraRenderState);
            ci.cancel();
        }
    }
}
//?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<
        T extends LivingEntity,
        M extends EntityModel<T>
> extends EntityRenderer<T> {

    @Unique
    private final VillagePeopleState villagePeople$legacyState = new VillagePeopleState();

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Shadow
    protected M model;

    @Shadow
    @Final
    protected List<RenderLayer<T, M>> layers;

    @Shadow
    protected abstract boolean isBodyVisible(T entity);

    @Shadow
    protected abstract float getWhiteOverlayProgress(T entity, float partialTick);

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z"
            ),
            cancellable = true
    )
    private void villagePeople$renderLegacyCustomModel(
            T entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        float bodyRot = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headRot = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        // Turn riders with their mount, as Minecraft does.
        if (entity.isPassenger() && entity.getVehicle() instanceof LivingEntity mount) {
            float mountRot = Mth.rotLerp(partialTick, mount.yBodyRotO, mount.yBodyRot);
            float offset = Mth.clamp(Mth.wrapDegrees(headRot - mountRot), -85.0F, 85.0F);
            bodyRot = headRot - offset;
            if (offset * offset > 2500.0F) {
                bodyRot += offset * 0.2F;
            }
        }
        float netHeadYaw = headRot - bodyRot;
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        if (LivingEntityRenderer.isEntityUpsideDown(entity)) {
            headPitch *= -1.0F;
            netHeadYaw *= -1.0F;
        }
        netHeadYaw = Mth.wrapDegrees(netHeadYaw);
        float ageInTicks = entity.tickCount + partialTick;
        float walkPos = 0.0F;
        float walkSpeed = 0.0F;
        if (!entity.isPassenger() && entity.isAlive()) {
            walkSpeed = Math.min(1.0F, entity.walkAnimation.speed(partialTick));
            walkPos = entity.walkAnimation.position(partialTick);
            if (entity.isBaby()) {
                walkPos *= 3.0F;
            }
        }

        VillagePeopleStateExtractor.extractLegacy(
                entity, this.villagePeople$legacyState, partialTick,
                ageInTicks, walkPos, walkSpeed, bodyRot, netHeadYaw, headPitch
        );

        Minecraft mc = Minecraft.getInstance();
        boolean bodyVisible = this.isBodyVisible(entity);
        boolean translucent = !bodyVisible && !entity.isInvisibleTo(mc.player);
        boolean glowing = mc.shouldEntityAppearGlowing(entity);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, this.getWhiteOverlayProgress(entity, partialTick));
        int tint = translucent ? 654311423 : -1;

        if (this.villagePeople$legacyState.followArmorPose && this.model instanceof HumanoidModel<?> humanoid) {
            this.model.setupAnim(entity, walkPos, walkSpeed, ageInTicks, netHeadYaw, headPitch);
            HumanoidBodyAnimator.captureArmorPose(humanoid, this.villagePeople$legacyState);
        }

        if (VillagePeopleRenderDispatcher.tryRenderLegacy(
                (LivingEntityRenderer<?, ?>) (Object) this,
                entity,
                this.villagePeople$legacyState,
                poseStack,
                bufferSource,
                packedLight,
                bodyVisible,
                translucent,
                glowing,
                overlay,
                tint
        )) {
            if (!entity.isSpectator() && !this.layers.isEmpty()) {
                this.model.setupAnim(entity, walkPos, walkSpeed, ageInTicks, netHeadYaw, headPitch);
                for (RenderLayer<T, M> layer : this.layers) {
                    if (!VillagePeopleRenderDispatcher.isReplacedVanillaLayer(layer)) {
                        layer.render(poseStack, bufferSource, packedLight, entity, walkPos, walkSpeed, partialTick, ageInTicks, netHeadYaw, headPitch);
                    }
                }
            }
            poseStack.popPose();
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            ci.cancel();
        }
    }
}
*///?}
