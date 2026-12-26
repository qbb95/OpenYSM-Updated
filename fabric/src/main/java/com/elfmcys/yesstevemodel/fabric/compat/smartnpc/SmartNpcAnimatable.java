package com.elfmcys.yesstevemodel.fabric.compat.smartnpc;

import com.elfmcys.yesstevemodel.client.entity.CustomPlayerEntity;
import com.elfmcys.yesstevemodel.client.model.ModelAssembly;
import com.elfmcys.yesstevemodel.geckolib3.core.event.predicate.AnimationEvent;
import com.mojang.authlib.GameProfile;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Adapts the NPC to the player model and animation APIs without adding a fake player to the level. */
public final class SmartNpcAnimatable extends CustomPlayerEntity {
    private final NpcPlayer player;

    public SmartNpcAnimatable(PlayerNpcEntity npc) {
        this(new NpcPlayer(npc));
    }

    private SmartNpcAnimatable(NpcPlayer player) {
        super(player, false, false);
        this.player = player;
    }

    public boolean prepare(String modelId, String textureId) {
        this.player.updateFromNpc();
        if (!modelId.equals(getModelId())) {
            initModelWithTexture(modelId, textureId);
        }
        tickModel();
        if (!isModelReady() || getCurrentModel() == null || getModelAssembly().getTextureRegistry().isAuthModel()) {
            return false;
        }
        if (!getModelAssembly().getAnimationBundle().getTextures().containsKey(textureId)) {
            return false;
        }
        if (!textureId.equals(currentTextureName)) {
            setCurrentTexture(textureId);
        }
        return true;
    }

    @Override
    public boolean shouldSkipAnimation(AnimationEvent<?> event) {
        // This proxy has no async player update. Let the render-thread pass advance its controllers.
        return true;
    }

    @Override
    public TexturedModelWrapper buildRenderShape(ModelAssembly assembly, boolean isDefault) {
        return new TexturedModelWrapper(assembly, isDefault, true, true, 600);
    }

    private static final class NpcPlayer extends AbstractClientPlayer {
        private final PlayerNpcEntity npc;
        private int lastNpcTick = -1;

        private NpcPlayer(PlayerNpcEntity npc) {
            super((ClientLevel) npc.level(), new GameProfile(npc.getUUID(), "SmartNPC"));
            this.npc = npc;
        }

        private void updateFromNpc() {
            // Keep the real NPC's tick/position and use its interpolated rotation for animation queries.
            tickCount = npc.tickCount;
            setPos(npc.position());
            setYRot(npc.getYRot());
            setXRot(npc.getXRot());
            setOldPosAndRot(npc.oldPosition(), npc.yRotO, npc.xRotO);
            xo = npc.xo;
            yo = npc.yo;
            zo = npc.zo;
            yBodyRot = npc.yBodyRot;
            yBodyRotO = npc.yBodyRotO;
            yHeadRot = npc.yHeadRot;
            yHeadRotO = npc.yHeadRotO;
            setPose(npc.getPose());
            setDeltaMovement(npc.getDeltaMovement());
            setOnGround(npc.onGround());
            hurtTime = npc.hurtTime;
            deathTime = npc.deathTime;
            swinging = npc.swinging;
            swingTime = npc.swingTime;
            swingingArm = npc.swingingArm;
            if (lastNpcTick != tickCount) {
                walkAnimation.update(npc.walkAnimation.speed(), 1.0f, 1.0f);
                lastNpcTick = tickCount;
            }
        }

        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
        @Override public boolean isShiftKeyDown() { return npc != null && npc.isShiftKeyDown(); }
        @Override public boolean isSprinting() { return npc != null && npc.isSprinting(); }
        @Override public boolean isSwimming() { return npc != null && npc.isSwimming(); }
        @Override public boolean isInWater() { return npc != null && npc.isInWater(); }
        @Override public boolean isUnderWater() { return npc != null && npc.isUnderWater(); }
        @Override public boolean isFallFlying() { return npc != null && npc.isFallFlying(); }
        @Override public boolean onClimbable() { return npc != null && npc.onClimbable(); }
        @Override public boolean isAlive() { return npc == null || npc.isAlive(); }
        @Override public boolean isPassenger() { return npc != null && npc.isPassenger(); }
        @Override public @Nullable Entity getVehicle() { return npc == null ? null : npc.getVehicle(); }
        @Override public boolean isInvisibleTo(Player viewer) { return npc != null && npc.isInvisibleTo(viewer); }
        @Override public boolean isCurrentlyGlowing() { return npc != null && npc.isCurrentlyGlowing(); }
        @Override public float getHealth() { return npc == null ? super.getHealth() : npc.getHealth(); }
        @Override public HumanoidArm getMainArm() { return npc == null ? super.getMainArm() : npc.getMainArm(); }
        @Override public ItemStack getItemBySlot(EquipmentSlot slot) { return npc == null ? super.getItemBySlot(slot) : npc.getItemBySlot(slot); }
        @Override public ItemStack getMainHandItem() { return getItemBySlot(EquipmentSlot.MAINHAND); }
        @Override public ItemStack getOffhandItem() { return getItemBySlot(EquipmentSlot.OFFHAND); }
        @Override public boolean isUsingItem() { return npc != null && npc.isUsingItem(); }
        @Override public ItemStack getUseItem() { return npc == null ? ItemStack.EMPTY : npc.getUseItem(); }
        @Override public InteractionHand getUsedItemHand() { return npc == null ? InteractionHand.MAIN_HAND : npc.getUsedItemHand(); }
        @Override public int getTicksUsingItem() { return npc == null ? 0 : npc.getTicksUsingItem(); }
        @Override public float getAttackAnim(float partialTick) { return npc == null ? 0.0f : npc.getAttackAnim(partialTick); }
    }
}
