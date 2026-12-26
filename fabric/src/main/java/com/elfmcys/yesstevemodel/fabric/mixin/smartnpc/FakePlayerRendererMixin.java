package com.elfmcys.yesstevemodel.fabric.mixin.smartnpc;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.client.renderer.CustomPlayerRenderer;
import com.elfmcys.yesstevemodel.client.renderer.RenderContext;
import com.elfmcys.yesstevemodel.client.renderer.RendererManager;
import com.elfmcys.yesstevemodel.config.GeneralConfig;
import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcAnimatable;
import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcModelComponent;
import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcRenderAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.renderer.FakePlayerRenderer;
import com.pla.smart_npc.client.renderer.FakePlayerRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rip.ysm.compat.oculus.OculusCompat;

@Mixin(value = FakePlayerRenderer.class, remap = false)
public abstract class FakePlayerRendererMixin {
    // The mod-defined overload named submit is called by the remapped Minecraft bridge method.
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true, remap = false)
    private void openYsm$submitModel(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                                     CameraRenderState camera, CallbackInfo ci) {
        if (!YesSteveModel.isAvailable() || GeneralConfig.DISABLE_OTHER_MODEL.get()
                || !(state instanceof FakePlayerRenderState npcState) || npcState.playerNpc == null
                || !((Object) npcState.playerNpc instanceof SmartNpcRenderAccess renderAccess)) {
            return;
        }
        SmartNpcModelComponent selection = SmartNpcModelComponent.KEY.getNullable(npcState.playerNpc);
        if (selection == null || selection.modelId().isEmpty()) {
            return;
        }
        CustomPlayerRenderer renderer = RendererManager.getPlayerRenderer();
        if (renderer == null) {
            return;
        }
        SmartNpcAnimatable animatable = renderAccess.openYsm$animatable();
        if (!animatable.prepare(selection.modelId(), selection.textureId())) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        SubmitNodeCollector previousCollector = RenderContext.collector();
        CameraRenderState previousCamera = RenderContext.camera();
        RenderContext.enter(collector, camera);
        try {
            renderer.renderEntityWithTexture(animatable, state, null, npcState.playerNpc.getYRot(),
                    npcState.partialTick, poseStack, buffers, state.lightCoords, npcState.hideHead);
            if (OculusCompat.isRenderingShadowPass()) {
                buffers.endBatch();
            }
        } finally {
            if (previousCollector != null && previousCamera != null) {
                RenderContext.enter(previousCollector, previousCamera);
            } else {
                RenderContext.exit();
            }
        }
        ci.cancel();
    }
}
