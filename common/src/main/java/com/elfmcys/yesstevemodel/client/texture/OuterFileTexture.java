package com.elfmcys.yesstevemodel.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import rip.ysm.compat.oculus.ShadersTextureType;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceMaps;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;

public class OuterFileTexture extends AbstractTexture implements ITextureMap {
    private final byte[] data;
    private boolean uploaded;

    private Map<ShadersTextureType, OuterFileTexture> suffixTextures = Reference2ReferenceMaps.emptyMap();

    public OuterFileTexture(byte[] data) {
        this.data = data;
    }

    @Override
    public void load(ResourceManager resourceManager) {
        load();
    }

    public void load() {
        if (RenderSystem.isOnRenderThreadOrInit()) {
            doLoad();
        } else {
            RenderSystem.recordRenderCall(this::doLoad);
        }
    }

    public void doLoad() {
        RenderSystem.assertOnRenderThreadOrInit();
        // Keep the encoded bytes for reloading after the GL texture ID is released.
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(data))) {
            int width = image.getWidth();
            int height = image.getHeight();
            TextureUtil.prepareImage(getId(), 0, width, height);
            image.upload(0, 0, 0, 0, 0, width, height, false, false, false, false);
            this.uploaded = true;
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void close() {
        this.uploaded = false;
        releaseId();
    }

    public boolean isUploaded() {
        return this.uploaded;
    }

    public void setSuffixTextures(Map<ShadersTextureType, OuterFileTexture> map) {
        this.suffixTextures = Reference2ReferenceMaps.unmodifiable(new Reference2ReferenceOpenHashMap<>(map));
    }

    public Map<ShadersTextureType, ? extends AbstractTexture> getSuffixTextures() {
        return this.suffixTextures;
    }
}
