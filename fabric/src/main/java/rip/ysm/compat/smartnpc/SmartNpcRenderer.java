package rip.ysm.compat.smartnpc;

import com.elfmcys.yesstevemodel.client.ClientModelManager;
import com.elfmcys.yesstevemodel.client.entity.CustomPlayerEntity;
import com.elfmcys.yesstevemodel.client.model.ModelAssembly;
import com.elfmcys.yesstevemodel.client.renderer.CustomPlayerRenderer;
import com.elfmcys.yesstevemodel.geckolib3.core.event.predicate.AnimationEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.authlib.GameProfile;
import com.pla.smart_npc.client.compat.YesSteveModelClientCompat;
import com.pla.smart_npc.client.renderer.FakePlayerTextureUtils;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

public final class SmartNpcRenderer extends CustomPlayerRenderer implements YesSteveModelClientCompat.Renderer {
    private final Map<PlayerNpcEntity, Display> displays = new WeakHashMap<>();

    public SmartNpcRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean render(PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        String id = npc.getYsmModelId();
        String texture = npc.getYsmModelTexture();
        ModelAssembly assembly = ClientModelManager.getModelContext(id).orElse(null);
        if (assembly == null || assembly.getTextureRegistry().isAuthModel()
                || (!SmartNpcModels.isSkinModel(id) && !assembly.getAnimationBundle().getTextures().containsKey(texture))
                || !(npc.level() instanceof ClientLevel level)) {
            return false;
        }
        Display display = displays.computeIfAbsent(npc, entity -> new Display(level, entity.getUUID()));
        display.player.copyPose(npc);
        if (!id.equals(display.animation.getModelId()) || !texture.equals(display.animation.currentTextureName)) {
            display.animation.initModelWithTexture(id, texture);
        } else {
            display.animation.tickModel();
        }
        if (!display.animation.isModelReady() || display.animation.getModelAssembly() != assembly) {
            return false;
        }
        String emote = npc.getYsmEmote();
        if (!emote.equals(display.emote) || display.emoteSequence != npc.getYsmEmoteSequence() || display.emoteAssembly != assembly) {
            display.emote = emote;
            display.emoteSequence = npc.getYsmEmoteSequence();
            display.emoteAssembly = assembly;
            display.animation.clearModelSwitch();
            if (!emote.isEmpty()) {
                display.animation.requestModelSwitch(emote);
            }
        }
        renderEntityWithTexture(display.animation, SmartNpcModels.isSkinModel(id) ? FakePlayerTextureUtils.getPlayerSkin(npc) : null,
                yaw, partialTick, poseStack, buffers, light);
        return true;
    }

    @Override
    public boolean shouldShowName(Player player) {
        return false;
    }

    private static final class Display {
        private final DisplayPlayer player;
        private final CustomPlayerEntity animation;
        private String emote = "";
        private int emoteSequence = -1;
        private ModelAssembly emoteAssembly;

        private Display(ClientLevel level, java.util.UUID uuid) {
            player = new DisplayPlayer(level, new GameProfile(uuid, "SmartNPC"));
            animation = new CustomPlayerEntity(player, false, false) {
                @Override
                public boolean shouldSkipAnimation(AnimationEvent<?> event) {
                    // This proxy has no async player update. Let the render-thread pass advance its controllers.
                    return true;
                }

                @Override
                public TexturedModelWrapper buildRenderShape(ModelAssembly model, boolean fallback) {
                    return new TexturedModelWrapper(model, fallback, true, true, 600);
                }
            };
        }
    }

    private static final class DisplayPlayer extends RemotePlayer {
        private boolean inWater;
        private boolean inLava;
        private boolean climbing;
        private float previousSwim;
        private float swim;
        private int lastTick = Integer.MIN_VALUE;

        private DisplayPlayer(ClientLevel level, GameProfile profile) {
            super(level, profile);
        }

        private void copyPose(PlayerNpcEntity npc) {
            setPos(npc.getX(), npc.getY(), npc.getZ());
            xo = npc.xo;
            yo = npc.yo;
            zo = npc.zo;
            xOld = npc.xOld;
            yOld = npc.yOld;
            zOld = npc.zOld;
            setYRot(npc.getYRot());
            setXRot(npc.getXRot());
            yRotO = npc.yRotO;
            xRotO = npc.xRotO;
            yBodyRot = npc.yBodyRot;
            yBodyRotO = npc.yBodyRotO;
            yHeadRot = npc.yHeadRot;
            yHeadRotO = npc.yHeadRotO;
            tickCount = npc.tickCount;
            attackAnim = npc.attackAnim;
            oAttackAnim = npc.oAttackAnim;
            swinging = npc.swinging;
            swingingArm = npc.swingingArm;
            swingTime = npc.swingTime;
            hurtTime = npc.hurtTime;
            deathTime = npc.deathTime;
            setDeltaMovement(npc.getDeltaMovement());
            setOnGround(npc.onGround());
            setPose(npc.getPose());
            setShiftKeyDown(npc.isShiftKeyDown());
            setSprinting(npc.isSprinting());
            setSwimming(npc.isSwimming());
            setInvisible(npc.isInvisible());
            setMainArm(npc.getMainArm());
            setSharedFlag(7, npc.isFallFlying());
            setSharedFlag(0, npc.isOnFire());
            fallDistance = npc.fallDistance;
            setHealth(npc.getHealth());
            inWater = npc.isInWater();
            inLava = npc.isInLava();
            climbing = npc.onClimbable();
            previousSwim = npc.getSwimAmount(0.0f);
            swim = npc.getSwimAmount(1.0f);
            if (lastTick != tickCount) {
                lastTick = tickCount;
                walkAnimation.update(npc.walkAnimation.speed(), 1.0f);
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    setItemSlot(slot, npc.getItemBySlot(slot));
                }
            }
            if (npc.isUsingItem()) {
                if (!isUsingItem() || getUsedItemHand() != npc.getUsedItemHand() || useItem != npc.getUseItem()) {
                    startUsingItem(npc.getUsedItemHand());
                }
                useItemRemaining = npc.getUseItemRemainingTicks();
            } else if (isUsingItem()) {
                stopUsingItem();
            }
        }

        @Override public boolean isInWater() { return inWater; }
        @Override public boolean isInLava() { return inLava; }
        @Override public boolean onClimbable() { return climbing; }
        @Override public float getSwimAmount(float partialTick) { return net.minecraft.util.Mth.lerp(partialTick, previousSwim, swim); }
        @Override public boolean isSpectator() { return false; }
    }
}
