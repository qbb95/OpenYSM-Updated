package com.elfmcys.yesstevemodel.client.gui.button;

import com.elfmcys.yesstevemodel.client.gui.GuiTextureBlit;
import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.capability.PlayerCapability;
import com.elfmcys.yesstevemodel.capability.StarModelsCapability;
import com.elfmcys.yesstevemodel.client.renderer.CustomPlayerRenderer;
import com.elfmcys.yesstevemodel.resource.models.Metadata;
import com.elfmcys.yesstevemodel.client.animation.AnimationTracker;
import com.elfmcys.yesstevemodel.client.entity.PlayerPreviewEntity;
import com.elfmcys.yesstevemodel.client.model.ModelAssembly;
import com.elfmcys.yesstevemodel.client.gui.ModelMetadataPresenter;
import com.elfmcys.yesstevemodel.client.upload.UploadManager;
import com.elfmcys.yesstevemodel.client.renderer.ModelPreviewRenderer;
import com.elfmcys.yesstevemodel.client.renderer.RendererManager;
import com.elfmcys.yesstevemodel.config.GeneralConfig;
import com.elfmcys.yesstevemodel.geckolib3.core.builder.Animation;
import com.elfmcys.yesstevemodel.client.upload.IResourceLocatable;
import com.elfmcys.yesstevemodel.network.NetworkHandler;
import com.elfmcys.yesstevemodel.network.message.C2SRequestSwitchModelPacket;
import com.elfmcys.yesstevemodel.util.FileTypeUtil;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.objects.Object2ReferenceMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public class ModelButton extends Button {

    private static final ResourceLocation ICON_TEXTURE = ResourceLocation.fromNamespaceAndPath(YesSteveModel.MOD_ID, "texture/icon.png");
    private static final float FOREGROUND_DEPTH = 150.0f;
    private static final float TITLE_DEPTH = FOREGROUND_DEPTH + 1.0f;

    public final boolean isStarred;

    private final int backgroundColor;

    public final ModelAssembly renderContext;

    public final PlayerPreviewEntity modelIdHolder;

    private final String modelId;

    private final String modelName;

    private final String authorName;

    private final double animationDuration;

    private final boolean disablePreviewRotation;

    private final Component displayName;

    @Nullable
    private IResourceLocatable backgroundTexture;

    @Nullable
    private IResourceLocatable foregroundTexture;

    @Nullable
    private String cachedLanguage;

    private int cachedTooltipWidth;

    @Nullable
    private List<FormattedCharSequence> tooltipLines;

    @Nullable
    private List<FormattedCharSequence> detailedTooltipLines;

    private long lastHoverTime;

    public ModelButton(int x, int y, boolean isAuthLocked, PlayerPreviewEntity playerPreviewEntity, ModelAssembly textureRegistry) {
        super(x, y, 52, 90, createDisplayName(playerPreviewEntity, textureRegistry), button -> {
        }, DEFAULT_NARRATION);
        this.backgroundTexture = null;
        this.foregroundTexture = null;
        this.tooltipLines = null;
        this.detailedTooltipLines = null;
        this.lastHoverTime = -1L;
        this.isStarred = isAuthLocked;
        this.backgroundColor = isAuthLocked ? 2130706432 : -12369342;
        this.renderContext = textureRegistry;
        this.modelIdHolder = playerPreviewEntity;
        this.disablePreviewRotation = textureRegistry.getModelData().getModelProperties().isDisablePreviewRotation();
        this.displayName = Component.literal(FileTypeUtil.getNameWithoutArchiveExtension(playerPreviewEntity.getModelId()));
        this.backgroundTexture = textureRegistry.getTextureRegistry().getGuiBackground() == null ? null : UploadManager.getOrCreateLocatableWithSize(textureRegistry.getTextureRegistry().getGuiBackground(), true, 200);
        this.foregroundTexture = textureRegistry.getTextureRegistry().getGuiForeground() == null ? null : UploadManager.getOrCreateLocatableWithSize(textureRegistry.getTextureRegistry().getGuiForeground(), true, 200);
        Object2ReferenceMap<String, Animation> object2ReferenceMapM3399xe6e508ff = textureRegistry.getAnimationBundle().getMainAnimations();
        if (object2ReferenceMapM3399xe6e508ff.containsKey("hover")) {
            this.modelId = "hover";
        } else {
            this.modelId = "empty";
        }
        if (object2ReferenceMapM3399xe6e508ff.containsKey("hover_fadeout")) {
            this.modelName = "hover_fadeout";
            this.animationDuration = object2ReferenceMapM3399xe6e508ff.get("hover_fadeout").animationLength * 50.0f;
        } else {
            this.modelName = "empty";
            this.animationDuration = 0.0d;
        }
        if (object2ReferenceMapM3399xe6e508ff.containsKey("focus")) {
            this.authorName = "focus";
        } else {
            this.authorName = "empty";
        }
    }

    private static MutableComponent createDisplayName(PlayerPreviewEntity previewEntity, ModelAssembly modelAssembly) {
        Metadata metadata2 = modelAssembly.getModelData().getExtraInfo();
        if (metadata2 == null || StringUtils.isBlank(metadata2.getName())) {
            return Component.literal(FileTypeUtil.getNameWithoutArchiveExtension(previewEntity.getModelId()));
        }
        return Component.literal(ModelMetadataPresenter.getLocalizedModelString(modelAssembly, "metadata.name", metadata2.getName()));
    }

    public Component getMessage() {
        if (GeneralConfig.SHOW_MODEL_ID_FIRST.get().booleanValue()) {
            return this.displayName;
        }
        return super.getMessage();
    }

    @Override
    public void onPress() {
        LocalPlayer localPlayer;
        if (!this.isStarred && (localPlayer = Minecraft.getInstance().player) != null) {
            PlayerCapability.get(localPlayer).ifPresent(cap -> {
                if (NetworkHandler.isClientConnected()) {
                    if (cap.hasMolangVars(this.modelIdHolder.getModelAssembly().getModelData().getHashId())) {
                        cap.initModelWithTexture(this.modelIdHolder.getModelId(), this.modelIdHolder.getCurrentTextureName());
                        NetworkHandler.sendToServer(new C2SRequestSwitchModelPacket(cap.getModelId(), cap.getCurrentTextureName()));
                        return;
                    } else {
                        NetworkHandler.sendToServer(new C2SRequestSwitchModelPacket(this.modelIdHolder.getModelId(), this.modelIdHolder.getCurrentTextureName()));
                        return;
                    }
                }
                cap.initModelWithTexture(this.modelIdHolder.getModelId(), this.modelIdHolder.getCurrentTextureName());
            });
        }
    }

    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        AnimationTracker c0117x8455a741Mo1262xaffeef43 = this.modelIdHolder.getAnimationStateMachine();
        if (isHovered()) {
            this.lastHoverTime = Util.getMillis();
            c0117x8455a741Mo1262xaffeef43.setPreviousAnimation(this.modelId);
        } else if (Util.getMillis() - this.lastHoverTime < this.animationDuration) {
            c0117x8455a741Mo1262xaffeef43.setPreviousAnimation(this.modelName);
        } else {
            c0117x8455a741Mo1262xaffeef43.setPreviousAnimation("empty");
        }
        if (isFocused()) {
            c0117x8455a741Mo1262xaffeef43.setQueuedAnimation(this.authorName);
        } else {
            c0117x8455a741Mo1262xaffeef43.setQueuedAnimation("empty");
        }
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        int x = getX();
        int y = getY();
        guiGraphics.fillGradient(x, y, x + this.width, y + this.height, this.backgroundColor, this.backgroundColor);
        if (this.backgroundTexture != null) {
            GuiTextureBlit.blit(guiGraphics, this.backgroundTexture.getResourceLocation().get(), x, y, 0.0f, 0.0f, this.width, this.height, this.width, this.height);
        }

        guiGraphics.enableScissor(x, y, x + this.width, (y + this.height) - 20);

        ModelPreviewRenderer.submitLivingEntityPreview(
                guiGraphics,
                x, y, x + this.width, y + 76,
                30,
                minecraft.getTimer().getGameTimeDeltaPartialTick(false),
                this.modelIdHolder,
                this.disablePreviewRotation,
                true
        );

        guiGraphics.disableScissor();

        if (this.foregroundTexture != null) {
            guiGraphics.pose().pushPose();
            try {
                guiGraphics.pose().translate(0.0f, 0.0f, FOREGROUND_DEPTH);
                GuiTextureBlit.blit(guiGraphics, this.foregroundTexture.getResourceLocation().get(), x, y, 0.0f, 0.0f, this.width, this.height, this.width, this.height);
            } finally {
                guiGraphics.pose().popPose();
            }
        }

        if (this.foregroundTexture != null) {
            // A custom foreground can cover the entire card, including the title area.
            guiGraphics.pose().pushPose();
            try {
                guiGraphics.pose().translate(0.0f, 0.0f, TITLE_DEPTH);
                drawTitle(guiGraphics, font, x, y);
            } finally {
                guiGraphics.pose().popPose();
            }
        } else {
            drawTitle(guiGraphics, font, x, y);
        }

        if (!this.isStarred && isHoveredOrFocused()) {
            guiGraphics.fillGradient(x, y + 1, x + 1, (y + this.height) - 1, -790560, -790560);
            guiGraphics.fillGradient(x, y, x + this.width, y + 1, -790560, -790560);
            guiGraphics.fillGradient((x + this.width) - 1, y + 1, x + this.width, (y + this.height) - 1, -790560, -790560);
            guiGraphics.fillGradient(x, (y + this.height) - 1, x + this.width, y + this.height, -790560, -790560);
        }

        if (this.isStarred) {
            guiGraphics.fillGradient(x, y, x + this.width, y + this.height, -1625152990, -1625152990);
        }
        if (minecraft.player != null) {
            StarModelsCapability.get(minecraft.player).ifPresent(cap -> {
                if (cap.containsModel(this.modelIdHolder.getModelId())) {
                    GuiTextureBlit.blit(guiGraphics, ICON_TEXTURE, (x + this.width) - 14, y, 16.0f, 0.0f, 16, 16, 256, 256);
                }
            });
        }

    }

    private void drawTitle(GuiGraphics guiGraphics, Font font, int x, int y) {
        List<FormattedCharSequence> lines = font.split(getMessage(), 45);
        int centerX = x + this.width / 2;
        int bottom = y + this.height;
        if (lines.size() > 1) {
            guiGraphics.drawCenteredString(font, lines.get(0), centerX, bottom - 19, 0xFFF3F0E0);
            guiGraphics.drawCenteredString(font, lines.get(1), centerX, bottom - 10, 0xFFF3F0E0);
        } else {
            guiGraphics.drawCenteredString(font, getMessage(), centerX, bottom - 15, 0xFFF3F0E0);
        }
    }

    public void renderTooltip(GuiGraphics guiGraphics, Screen screen, int mouseX, int mouseY) {
        if (isHovered()) {
            Minecraft minecraft = Minecraft.getInstance();
            String selected = minecraft.getLanguageManager().getSelected();
            // Use the larger side of the card so long tooltips take fewer lines near the window edge.
            int spaceToLeft = getX();
            int spaceToRight = guiGraphics.guiWidth() - getX() - this.width;
            int maxWidth = Math.max(1, Math.min(320, Math.max(spaceToLeft, spaceToRight) - 20));
            if (!Objects.equals(this.cachedLanguage, selected) || this.cachedTooltipWidth != maxWidth) {
                this.cachedLanguage = selected;
                this.cachedTooltipWidth = maxWidth;
                this.detailedTooltipLines = null;
                this.tooltipLines = null;
            }
            if (InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), 340) || InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), 344)) {
                if (this.detailedTooltipLines == null) {
                    this.detailedTooltipLines = wrapTooltip(minecraft.font, selected, maxWidth, true);
                }
                screen.setTooltipForNextRenderPass(this.detailedTooltipLines);
            } else {
                if (this.tooltipLines == null) {
                    this.tooltipLines = wrapTooltip(minecraft.font, selected, maxWidth, false);
                }
                screen.setTooltipForNextRenderPass(this.tooltipLines);
            }
        }
    }

    private List<FormattedCharSequence> wrapTooltip(Font font, String locale, int maxWidth, boolean advanced) {
        return ModelMetadataPresenter.buildModelTooltip(this.renderContext, locale, this.modelIdHolder.getModelId(), advanced)
                .stream()
                .flatMap(line -> font.split(line, maxWidth).stream())
                .toList();
    }

    public boolean clicked(double mouseX, double mouseY) {
        return !this.isStarred && this.active && this.visible && this.isMouseOver(mouseX, mouseY);
    }
}