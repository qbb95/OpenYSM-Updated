package com.elfmcys.yesstevemodel.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Preserves alpha blending for textures drawn directly by GuiGraphics in 1.21.1. */
public final class GuiTextureBlit {
    private GuiTextureBlit() {
    }

    public static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                            float u, float v, int width, int height, int textureWidth, int textureHeight) {
        blit(graphics, texture, x, y, width, height, u, v, width, height, textureWidth, textureHeight);
    }

    public static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                            int width, int height, float u, float v, int sourceWidth, int sourceHeight,
                            int textureWidth, int textureHeight) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            graphics.blit(texture, x, y, width, height, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
        } finally {
            RenderSystem.disableBlend();
        }
    }
}
