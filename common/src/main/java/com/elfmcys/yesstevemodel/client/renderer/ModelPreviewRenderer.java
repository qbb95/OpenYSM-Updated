package com.elfmcys.yesstevemodel.client.renderer;

import com.elfmcys.yesstevemodel.capability.VehicleCapability;
import com.elfmcys.yesstevemodel.capability.PlayerCapability;
import rip.ysm.compat.firstperson.FirstPersonCompat;
import rip.ysm.compat.oculus.OculusCompat;
import rip.ysm.compat.touhoulittlemaid.TouhouLittleMaidCompat;
import com.elfmcys.yesstevemodel.client.animation.AnimationTracker;
import com.elfmcys.yesstevemodel.geckolib3.core.processor.IBone;
import com.elfmcys.yesstevemodel.geckolib3.geo.animated.AnimatedGeoModel;
import com.elfmcys.yesstevemodel.geckolib3.util.RenderUtils;
import com.elfmcys.yesstevemodel.util.AnimatableCacheUtil;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.joml.Quaternionf;

import java.util.List;
import java.util.concurrent.ExecutionException;
import com.mojang.math.Axis;
import com.elfmcys.yesstevemodel.client.entity.PlayerPreviewEntity;

public final class ModelPreviewRenderer {

    private static boolean isPreviewMode = false;

    private static boolean isExtraPlayerMode = false;

    private static boolean isFirstPersonMode = false;

    private static boolean headHiddenInFirstPerson = false;

    /**
     * 仅表示"当前这一遍世界渲染正把本地玩家的头部藏起来"，与 {@link #isFirstPerson()} 不同：
     * 纸娃娃 / 模型预览 / RealCamera 的外部捕获永远不会置位。
     */
    public static void setHeadHiddenInFirstPerson(boolean hidden) {
        headHiddenInFirstPerson = hidden;
    }

    public static boolean isHeadHiddenInFirstPerson() {
        return headHiddenInFirstPerson;
    }

    public static void setPreviewMode(boolean previewMode) {
        isPreviewMode = previewMode;
    }

    public static boolean isPreview() {
        return isPreviewMode;
    }

    public static void setExtraPlayerMode(boolean extraPlayerMode) {
        isExtraPlayerMode = extraPlayerMode;
    }

    public static boolean isExtraPlayer() {
        return isExtraPlayerMode;
    }

    public static void setFirstPersonMode(boolean firstPersonMode) {
        isFirstPersonMode = firstPersonMode;
    }

    public static boolean isFirstPerson() {
        return isFirstPersonMode || OculusCompat.isPBRActive() || FirstPersonCompat.isFirstPersonActive();
    }

    public static boolean isFirstPersonOnRenderThread() {
        RenderSystem.assertOnRenderThread();
        return isFirstPersonMode && !FirstPersonCompat.isFirstPersonActive();
    }

    public static void renderVehicleModel(Entity entity, PoseStack poseStack, float partialTick) {
        Entity vehicle = entity.getVehicle();
        if (vehicle != null) {
            VehicleCapability.get(vehicle).ifPresent(cap -> {
                int index;
                AnimatedGeoModel model;
                List<IBone> list;
                if (!cap.isModelInitialized() || !cap.isModelReady() || (index = vehicle.getPassengers().indexOf(entity)) < 0 || (model = cap.getCurrentModel()) == null || model.passengerGroupChains().isEmpty() || index >= model.passengerGroupChains().size() || (list = model.passengerGroupChains().get(index)) == null) {
                    return;
                }
                float bodyRotation = CustomVehicleRenderer.getBodyRotation(vehicle, Mth.lerp(partialTick, vehicle.yRotO, vehicle.getYRot()), partialTick);
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - bodyRotation));
                RenderUtils.prepMatrixForLocator(poseStack, list);
                poseStack.mulPose(Axis.YN.rotationDegrees(180.0f - bodyRotation));
                double myRidingOffset = -(vehicle.getPassengerRidingPosition(entity).y - vehicle.getY());
                if (((entity instanceof Player) && PlayerCapability.get(entity).isPresent()) || TouhouLittleMaidCompat.isMaidRideable(entity)) {
                    myRidingOffset -= 0.5d;
                }
                poseStack.translate(0.0d, myRidingOffset, 0.0d);
            });
        }
    }

    public static void submitLivingEntityPreview(GuiGraphics graphics, int x0, int y0, int x1, int y1,
            int displaySize, float partialTick, PlayerPreviewEntity animatable, boolean disablePreviewRotation,
            boolean hideEquipment) {
        Player entity = animatable.getEntity();
        if (entity == null || displaySize <= 0 || x1 <= x0 || y1 <= y0) {
            return;
        }
        graphics.enableScissor(x0, y0, x1, y1);
        boolean previousPreview = isPreview();
        setPreviewMode(true);
        EquipmentSlot[] slots = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.FEET,
                EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        ItemStack[] savedEquipment = new ItemStack[slots.length];
        try {
            if (hideEquipment) {
                for (int i = 0; i < slots.length; i++) {
                    savedEquipment[i] = entity.getItemBySlot(slots[i]);
                    setPreviewEquipment(entity, slots[i], ItemStack.EMPTY);
                }
            }
            float scale = displaySize / entity.getScale();
            float anchorY = (y0 + y1) * 0.5f + scale * entity.getBbHeight() * 0.5f
                    + (disablePreviewRotation ? 5.5f : 0.0f);
            float yaw = disablePreviewRotation ? 180.0f : 200.0f;
            withPreviewPose(graphics, (x0 + x1) * 0.5f, anchorY, scale, disablePreviewRotation ? 0.0f : -10.0f,
                    () -> withRotation(entity, yaw, yaw, 0.0f, () -> RendererManager.getPlayerRenderer()
                            .renderEntity(animatable, 0.0f, partialTick, graphics.pose(), graphics.bufferSource(), 15728880)));
        } finally {
            for (int i = 0; i < slots.length; i++) {
                if (savedEquipment[i] != null) {
                    setPreviewEquipment(entity, slots[i], savedEquipment[i]);
                }
            }
            setPreviewMode(previousPreview);
            graphics.disableScissor();
        }
    }

    // Preview equipment changes must not trigger Player's equip-game-event / sound path.
    private static void setPreviewEquipment(Player player, EquipmentSlot slot, ItemStack stack) {
        var inventory = player.getInventory();
        switch (slot) {
            case MAINHAND -> inventory.items.set(inventory.selected, stack);
            case OFFHAND -> inventory.offhand.set(0, stack);
            case FEET, LEGS, CHEST, HEAD -> inventory.armor.set(slot.getIndex(), stack);
            default -> throw new IllegalArgumentException("Unsupported preview equipment slot " + slot);
        }
    }

    public static void submitPlayerOverlay(GuiGraphics graphics, LocalPlayer localPlayer, double x, double y,
            float scale, float yawOffset, float partialTick) {
        PlayerCapability capability = PlayerCapability.get(localPlayer).orElse(null);
        if (capability == null || scale <= 0.0f) {
            return;
        }
        capability.tickModel();
        boolean previousExtraPlayer = isExtraPlayer();
        setExtraPlayerMode(true);
        try {
            float zoom = scale / localPlayer.getScale();
            float bodyYaw = Mth.rotLerp(partialTick, localPlayer.yBodyRotO, localPlayer.yBodyRot);
            float headYaw = Mth.rotLerp(partialTick, localPlayer.yHeadRotO, localPlayer.yHeadRot);
            float pitch = Mth.lerp(partialTick, localPlayer.xRotO, localPlayer.getXRot());
            withPreviewPose(graphics, (float) (x + scale * 0.6f),
                    (float) (y + scale + zoom * localPlayer.getBbHeight() * 0.5f), zoom, 0.0f,
                    () -> withRotation(localPlayer, 180.0f + yawOffset, 180.0f + yawOffset + Mth.wrapDegrees(headYaw - bodyYaw), pitch,
                            () -> RendererManager.getPlayerRenderer().renderEntity(capability, 0.0f, partialTick,
                                    graphics.pose(), graphics.bufferSource(), 15728880)));
        } finally {
            setExtraPlayerMode(previousExtraPlayer);
        }
    }

    public static void submitTexturePreview(GuiGraphics graphics, int x0, int y0, int x1, int y1,
            float anchorX, float anchorY, float zoom, float pitch, float yaw, PlayerPreviewEntity animatable,
            boolean renderGround, float partialTick) {
        Player entity = animatable.getEntity();
        if (entity == null || zoom <= 0.0f || x1 <= x0 || y1 <= y0) {
            return;
        }
        AnimationTracker tracker = animatable.getAnimationStateMachine();
        boolean sleeping = tracker.isCurrentAnimation("sleep");
        Pose previousPose = entity.getPose();
        Pose previewPose = previousPose;
        float offset = 0.0f;
        EntityType<? extends Entity> vehicle = null;
        if (sleeping) {
            previewPose = Pose.SLEEPING;
        } else if (tracker.isCurrentAnimation("swim") || tracker.isCurrentAnimation("swim_stand")) {
            previewPose = Pose.SWIMMING;
        } else if (tracker.isCurrentAnimation("sneak") || tracker.isCurrentAnimation("sneaking")) {
            previewPose = Pose.CROUCHING;
        } else if (tracker.isCurrentAnimation("sit")) {
            offset = -0.5f;
        } else if (tracker.isCurrentAnimation("ride")) {
            vehicle = EntityType.HORSE;
            offset = 0.85f;
        } else if (tracker.isCurrentAnimation("ride_pig")) {
            vehicle = EntityType.PIG;
            offset = 0.3125f;
        } else if (tracker.isCurrentAnimation("boat")) {
            vehicle = EntityType.BOAT;
            offset = -0.45f;
        }
        graphics.enableScissor(x0, y0, x1, y1);
        boolean previousPreview = isPreview();
        setPreviewMode(true);
        try {
            entity.setPose(previewPose);
            float scale = zoom / entity.getScale();
            EntityType<? extends Entity> sceneryVehicle = vehicle;
            withPreviewPose(graphics, anchorX, anchorY + scale * (0.8f + offset), scale, -10.0f + pitch, () -> {
                PoseStack pose = graphics.pose();
                MultiBufferSource buffer = graphics.bufferSource();
                if (sceneryVehicle != null) {
                    renderVehicleScenery(pose, buffer, 15728880, yaw, partialTick, entity, sceneryVehicle);
                }
                if (sleeping) {
                    renderBedScenery(pose, buffer, 15728880, yaw);
                }
                if (renderGround) {
                    renderGroundScenery(pose, buffer, 15728880, yaw);
                }
                withRotation(entity, sleeping ? yaw - 90.0f : -yaw, 180.0f, 0.0f,
                        () -> RendererManager.getPlayerRenderer().renderEntity(animatable, 0.0f, partialTick, pose, buffer, 15728880));
            });
        } finally {
            entity.setPose(previousPose);
            setPreviewMode(previousPreview);
            graphics.disableScissor();
        }
    }

    private static void withPreviewPose(GuiGraphics graphics, float x, float y, float scale, float pitch, Runnable render) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 50.0f);
        pose.scale(scale, scale, -scale);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0f).mul(Axis.XP.rotationDegrees(pitch)));
        Lighting.setupForEntityInInventory();
        try {
            RenderSystem.runAsFancy(render);
        } finally {
            try {
                graphics.flush();
            } finally {
                pose.popPose();
                Lighting.setupFor3DItems();
            }
        }
    }

    private static void withRotation(LivingEntity entity, float bodyYaw, float headYaw, float pitch, Runnable render) {
        float oldBody = entity.yBodyRot, oldBodyO = entity.yBodyRotO;
        float oldHead = entity.yHeadRot, oldHeadO = entity.yHeadRotO;
        float oldYaw = entity.getYRot(), oldYawO = entity.yRotO;
        float oldPitch = entity.getXRot(), oldPitchO = entity.xRotO;
        entity.yBodyRot = entity.yBodyRotO = bodyYaw;
        entity.yHeadRot = entity.yHeadRotO = headYaw;
        entity.setYRot(headYaw);
        entity.yRotO = headYaw;
        entity.setXRot(pitch);
        entity.xRotO = pitch;
        try {
            render.run();
        } finally {
            entity.yBodyRot = oldBody;
            entity.yBodyRotO = oldBodyO;
            entity.yHeadRot = oldHead;
            entity.yHeadRotO = oldHeadO;
            entity.setYRot(oldYaw);
            entity.yRotO = oldYawO;
            entity.setXRot(oldPitch);
            entity.xRotO = oldPitchO;
        }
    }

    private static void renderGroundScenery(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, float yaw) {
        net.minecraft.client.renderer.block.BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.translate(-1.5d, -1.0d, -2.5d);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                poseStack.translate(0.0f, 0.0f, 1.0f);
                blockRenderer.renderSingleBlock(Blocks.GRASS_BLOCK.defaultBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
            }
            poseStack.translate(1.0f, 0.0f, -3.0f);
        }
        poseStack.translate(-1.0f, 1.0f, 1.0f);
        blockRenderer.renderSingleBlock(Blocks.SHORT_GRASS.defaultBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.translate(0.0f, 0.0f, 1.0f);
        blockRenderer.renderSingleBlock(Blocks.RED_TULIP.defaultBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static void renderBedScenery(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, float yaw) {
        net.minecraft.client.renderer.block.BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw + 180.0f));
        poseStack.translate(-0.5d, 0.0d, 0.5d);
        blockRenderer.renderSingleBlock(Blocks.RED_BED.defaultBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static void renderVehicleScenery(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            float yaw,
            float partialTick,
            LivingEntity rider,
            EntityType<? extends Entity> vehicleType
    ) {
        if (rider.level() == null) {
            return;
        }
        Entity vehicle;
        try {
            vehicle = AnimatableCacheUtil.ENTITIES_CACHE.get(EntityType.getKey(vehicleType), () -> vehicleType.create(rider.level()));
        } catch (java.util.concurrent.ExecutionException e) {
            return;
        }
        if (vehicle == null) {
            return;
        }
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.translate(0.0d, -(vehicle.getPassengerRidingPosition(rider).y - vehicle.getY()), 0.0d);
        try {
            dispatcher.getRenderer(vehicle).render(vehicle, 0.0f, partialTick, poseStack, bufferSource, packedLight);
        } finally {
            poseStack.popPose();
        }
    }
}
