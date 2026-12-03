package rip.ysm.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL33;

import java.util.ArrayList;
import java.util.List;

public final class BlurStack {
    private static final List<Region> regions = new ArrayList<>();
    private static final Matrix4f mvpScratch = new Matrix4f();
    private static final float[] mvpFloats = new float[16];
    private static long frameCounter = 0L;

    private BlurStack() {
    }

    public static void pushBlur(float x, float y, float w, float h, float cornerRadius, float blurRadius) {
        pushBlur(x, y, w, h, cornerRadius, blurRadius, 0xFFFFFFFF);
    }

    public static void pushBlur(float x, float y, float w, float h, float cornerRadius, float blurRadius, int tintRgba) {
        Region r = new Region();
        r.isPie = false;
        r.x = x;
        r.y = y;
        r.w = w;
        r.h = h;
        r.cornerRadius = cornerRadius;
        r.blurRadius = blurRadius;
        r.tintRgba = tintRgba;
        regions.add(r);
    }

    public static void pushBlurPie(float centerX, float centerY, float innerRadius, float outerRadius, float startAngle, float endAngle, float blurRadius) {
        pushBlurPie(centerX, centerY, innerRadius, outerRadius, startAngle, endAngle, blurRadius, 0xFFFFFFFF);
    }

    public static void pushBlurPie(float centerX, float centerY, float innerRadius, float outerRadius, float startAngle, float endAngle, float blurRadius, int tintRgba) {
        float pad = 1.0f;
        Region r = new Region();
        r.isPie = true;
        r.x = centerX - outerRadius - pad;
        r.y = centerY - outerRadius - pad;
        r.w = (outerRadius + pad) * 2.0f;
        r.h = (outerRadius + pad) * 2.0f;
        r.pieCenterX = centerX;
        r.pieCenterY = centerY;
        r.pieInner = innerRadius;
        r.pieOuter = outerRadius;
        r.pieStart = startAngle;
        r.pieEnd = endAngle;
        r.blurRadius = blurRadius;
        r.tintRgba = tintRgba;
        regions.add(r);
    }

    public static void popBlur() {
        if (!regions.isEmpty()) regions.remove(regions.size() - 1);
    }

    public static void clear() {
        regions.clear();
    }

    public static boolean isEmpty() {
        return regions.isEmpty();
    }

    public static void flush(GuiGraphics graphics) {
        if (regions.isEmpty()) return;
        if (!BlurShader.ensureCompiled()) {
            regions.clear();
            return;
        }

        graphics.flush();
        if (!BlurShader.captureScreen(++frameCounter)) {
            regions.clear();
            return;
        }

        mvpScratch.set(RenderSystem.getProjectionMatrix());
        mvpScratch.mul(RenderSystem.getModelViewMatrix());
        mvpScratch.mul(graphics.pose().last().pose());
        mvpScratch.get(mvpFloats);

        ShaderUtil.DrawState drawState = new ShaderUtil.DrawState();
        int savedActiveTexture = GlStateManager._getActiveTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int savedTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GLCapabilities caps = GL.getCapabilities();
        boolean hasSamplers = caps.OpenGL33 || caps.GL_ARB_sampler_objects;
        int savedSampler = hasSamplers ? GL11.glGetInteger(GL33.GL_SAMPLER_BINDING) : 0;
        try {
            if (savedSampler != 0) GL33.glBindSampler(0, 0);
            GlStateManager._enableBlend();
            GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager._disableCull();
            GlStateManager._disableDepthTest();

            GlStateManager._bindTexture(BlurShader.captureTextureId());
            GlStateManager._glUseProgram(BlurShader.program());

            if (BlurShader.locProj() >= 0) GL20.glUniformMatrix4fv(BlurShader.locProj(), false, mvpFloats);
            if (BlurShader.locScreenSize() >= 0)
                GL20.glUniform2f(BlurShader.locScreenSize(), BlurShader.captureWidth(), BlurShader.captureHeight());
            if (BlurShader.locGamma() >= 0) GL20.glUniform1f(BlurShader.locGamma(), 6.0f);

            GlStateManager._glBindVertexArray(BlurShader.dummyVao());

            for (Region r : regions) {
                float tr = ((r.tintRgba >> 16) & 0xFF) / 255.0f;
                float tg = ((r.tintRgba >> 8) & 0xFF) / 255.0f;
                float tb = (r.tintRgba & 0xFF) / 255.0f;
                float ta = ((r.tintRgba >> 24) & 0xFF) / 255.0f;
                if (BlurShader.locRect() >= 0) GL20.glUniform4f(BlurShader.locRect(), r.x, r.y, r.w, r.h);
                if (BlurShader.locRectSize() >= 0) GL20.glUniform2f(BlurShader.locRectSize(), r.w, r.h);
                if (BlurShader.locBlurRadius() >= 0)
                    GL20.glUniform1f(BlurShader.locBlurRadius(), Math.max(1.0f, r.blurRadius));
                if (BlurShader.locTint() >= 0) GL20.glUniform4f(BlurShader.locTint(), tr, tg, tb, ta);
                if (r.isPie) {
                    if (BlurShader.locMode() >= 0) GL20.glUniform1i(BlurShader.locMode(), 1);
                    if (BlurShader.locPieCenter() >= 0)
                        GL20.glUniform2f(BlurShader.locPieCenter(), r.pieCenterX, r.pieCenterY);
                    if (BlurShader.locPieInner() >= 0) GL20.glUniform1f(BlurShader.locPieInner(), r.pieInner);
                    if (BlurShader.locPieOuter() >= 0) GL20.glUniform1f(BlurShader.locPieOuter(), r.pieOuter);
                    if (BlurShader.locPieStart() >= 0) GL20.glUniform1f(BlurShader.locPieStart(), r.pieStart);
                    if (BlurShader.locPieEnd() >= 0) GL20.glUniform1f(BlurShader.locPieEnd(), r.pieEnd);
                    if (BlurShader.locPieFeather() >= 0) GL20.glUniform1f(BlurShader.locPieFeather(), 1.0f);
                } else {
                    if (BlurShader.locMode() >= 0) GL20.glUniform1i(BlurShader.locMode(), 0);
                    if (BlurShader.locRadius() >= 0) GL20.glUniform1f(BlurShader.locRadius(), r.cornerRadius);
                    if (BlurShader.locCorner() >= 0) GL20.glUniform4f(BlurShader.locCorner(), 1.0f, 1.0f, 1.0f, 1.0f);
                }
                GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
            }
        } finally {
            if (savedSampler != 0) GL33.glBindSampler(0, savedSampler);
            GlStateManager._bindTexture(savedTexture);
            GlStateManager._activeTexture(savedActiveTexture);
            regions.clear();
            drawState.restore();
        }
    }

    private static final class Region {
        boolean isPie;
        float x;
        float y;
        float w;
        float h;
        float cornerRadius;
        float pieCenterX;
        float pieCenterY;
        float pieInner;
        float pieOuter;
        float pieStart;
        float pieEnd;
        float blurRadius;
        int tintRgba;
    }
}
