package rip.ysm.gpu;

import com.elfmcys.yesstevemodel.geckolib3.geo.render.built.GeoModel;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class GpuRenderPath {
    private static final float[] rootPoseScratch = new float[16];
    private static final float[] rootNormalScratch = new float[9];
    private static final float[] modelViewScratch = new float[16];
    private static final float[] projectionScratch = new float[16];
    private static final int[] savedTextures = new int[3];
    private static final int[] savedSamplers = new int[3];
    private static final ConcurrentHashMap<Long, GpuMesh> meshMap = new ConcurrentHashMap<>();
    private static final AtomicLong ref = new AtomicLong(1);
    private static final Matrix4f pivotAbsScratchMat = new Matrix4f();
    private static int[] pivotAbsPathScratch = new int[64];

    public static boolean tryRender(
            GeoModel model,
            PoseStack.Pose pose,
            float[] boneParams,
            float[] stateBuffer,
            int renderPartMask,
            int packedLight,
            int packedOverlay,
            float r, float g, float b, float a,
            ResourceLocation textureLocation
    ) {
        if (!GpuCapability.isAvailable()) return false;
        if (!BoneSkinShader.ensureCompiled()) return false;
        if (model.bakedBones == null || model.bakedBones.isEmpty()) return false;

        ShaderInstance lightingShader = GameRenderer.getRendertypeEntityCutoutShader();
        if (lightingShader == null || lightingShader.LIGHT0_DIRECTION == null || lightingShader.LIGHT1_DIRECTION == null) {
            return false;
        }
        RenderSystem.setupShaderLights(lightingShader);

        GpuMesh mesh = getOrBuildMesh(model);
        if (mesh == null) return false;

        pose.pose().get(rootPoseScratch);
        pose.normal().get(rootNormalScratch);
        RenderSystem.getModelViewMatrix().get(modelViewScratch);
        RenderSystem.getProjectionMatrix().get(projectionScratch);

        ByteBuffer boneBuf = mesh.perFrameBoneBuffer;
        boneBuf.clear();
        updatePivotAbsStateBuffer(model, boneParams, stateBuffer);
        GeoModel.nComputeBoneMatrices(mesh.pointer, rootPoseScratch, rootNormalScratch, boneParams, packedLight, boneBuf);
        boneBuf.position(0);
        boneBuf.limit(mesh.boneCount * 144);

        int drawCount = mesh.indexDrawCount(renderPartMask);
        if (drawCount <= 0) return true;

        // 1.21.1 binds the destination framebuffer and viewport before issuing draws.
        // Keep the caller's target, including any model-preview or mod-owned target.
        Minecraft mc = Minecraft.getInstance();
        ShaderUtil.DrawState drawState = new ShaderUtil.DrawState();
        int savedDepthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean savedDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int savedSsbo = GL11.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_BINDING);
        int savedBoneSsbo = GL30.glGetIntegeri(GL43.GL_SHADER_STORAGE_BUFFER_BINDING, BoneSkinShader.ssbo);
        long savedBoneStart = GL32.glGetInteger64i(GL43.GL_SHADER_STORAGE_BUFFER_START, BoneSkinShader.ssbo);
        long savedBoneSize = GL32.glGetInteger64i(GL43.GL_SHADER_STORAGE_BUFFER_SIZE, BoneSkinShader.ssbo);
        int savedActiveTexture = GlStateManager._getActiveTexture();
        int savedOverlay = RenderSystem.getShaderTexture(1);
        int savedLight = RenderSystem.getShaderTexture(2);
        for (int unit = 0; unit < savedTextures.length; unit++) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
            savedTextures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            savedSamplers[unit] = GL30.glGetIntegeri(GL33.GL_SAMPLER_BINDING, unit);
        }

        try {
            mc.gameRenderer.lightTexture().turnOnLightLayer();
            mc.gameRenderer.overlayTexture().setupOverlayColor();
            int lightTexId = RenderSystem.getShaderTexture(2);
            int overlayTexId = RenderSystem.getShaderTexture(1);
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            int modelTexId = mc.getTextureManager().getTexture(textureLocation).getId();
            if (modelTexId <= 0 || lightTexId <= 0 || overlayTexId <= 0) return false;
            bindTexture(2, lightTexId);
            bindTexture(1, overlayTexId);
            bindTexture(0, modelTexId);

            GlStateManager._disableCull();
            GlStateManager._enableDepthTest();
            GlStateManager._depthFunc(GL11.GL_LEQUAL);
            GlStateManager._depthMask(true);
            GlStateManager._disableBlend();

            GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, mesh.boneSsbo);
            GL15.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0L, boneBuf);
            GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, BoneSkinShader.ssbo, mesh.boneSsbo);

            GlStateManager._glUseProgram(BoneSkinShader.program());
            GL20.glUniformMatrix4fv(BoneSkinShader.locProj(), false, projectionScratch);
            GL20.glUniformMatrix4fv(BoneSkinShader.locModelView(), false, modelViewScratch);
            GL20.glUniform3fv(BoneSkinShader.locLight0(), lightingShader.LIGHT0_DIRECTION.getFloatBuffer());
            GL20.glUniform3fv(BoneSkinShader.locLight1(), lightingShader.LIGHT1_DIRECTION.getFloatBuffer());
            GL20.glUniform4f(BoneSkinShader.locColor(), r, g, b, a);
            GL20.glUniform1i(BoneSkinShader.locOverlay(), packedOverlay);
            GL20.glUniform1f(BoneSkinShader.locFogStart(), RenderSystem.getShaderFogStart());
            GL20.glUniform1f(BoneSkinShader.locFogEnd(), RenderSystem.getShaderFogEnd());
            GL20.glUniform4fv(BoneSkinShader.locFogColor(), RenderSystem.getShaderFogColor());
            GL20.glUniform1i(BoneSkinShader.locFogShape(), RenderSystem.getShaderFogShape().getIndex());

            GlStateManager._glBindVertexArray(mesh.vao);
            int offsetBytes = mesh.indexOffsetBytes(renderPartMask);
            GL20.glUniform1i(BoneSkinShader.locAlphaMode(), 1);
            GL11.glDrawElements(GL11.GL_TRIANGLES, drawCount, GL11.GL_UNSIGNED_INT, offsetBytes);

            GlStateManager._enableBlend();
            GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL20.glUniform1i(BoneSkinShader.locAlphaMode(), 2);
            GL11.glDrawElements(GL11.GL_TRIANGLES, drawCount, GL11.GL_UNSIGNED_INT, offsetBytes);
            return true;
        } finally {
            if (savedBoneSsbo != 0 && savedBoneSize > 0) {
                GL30.glBindBufferRange(GL43.GL_SHADER_STORAGE_BUFFER, BoneSkinShader.ssbo, savedBoneSsbo, savedBoneStart, savedBoneSize);
            } else {
                GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, BoneSkinShader.ssbo, savedBoneSsbo);
            }
            GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, savedSsbo);
            RenderSystem.setShaderTexture(1, savedOverlay);
            RenderSystem.setShaderTexture(2, savedLight);
            for (int unit = 0; unit < savedTextures.length; unit++) {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
                GL33.glBindSampler(unit, savedSamplers[unit]);
                GlStateManager._bindTexture(savedTextures[unit]);
            }
            GlStateManager._activeTexture(savedActiveTexture);
            GlStateManager._depthFunc(savedDepthFunc);
            GlStateManager._depthMask(savedDepthMask);
            drawState.restore();
        }
    }

    private static void bindTexture(int unit, int id) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GL33.glBindSampler(unit, 0);
        GlStateManager._bindTexture(id);
    }

    public static void disposeMesh(GeoModel model) {
        if (model.gpuMeshHandle == 0) return;
        GpuMesh mesh = meshMap.remove(model.gpuMeshHandle);
        if (mesh != null) mesh.dispose();
        model.gpuMeshHandle = 0;
    }

    public static GpuMesh getOrBuildMesh(GeoModel model) {
        if (model.gpuMeshHandle == 0) {
            GpuMesh mesh = GpuMeshBuilder.build(model);
            if (mesh == null) return null;
            model.gpuMeshHandle = encodeMeshRef(mesh);
        }
        return decodeMeshRef(model.gpuMeshHandle);
    }

    private static long encodeMeshRef(GpuMesh mesh) {
        long ref = GpuRenderPath.ref.getAndIncrement();
        meshMap.put(ref, mesh);
        return ref;
    }

    private static GpuMesh decodeMeshRef(long ref) {
        return meshMap.get(ref);
    }

    private static void updatePivotAbsStateBuffer(GeoModel model, float[] boneParams, float[] stateBuffer) {
        if (stateBuffer == null || boneParams == null) return;
        if (model.bakedBones == null || model.bakedBones.isEmpty()) return;

        int boneCount = model.bakedBones.size();

        for (int i = 0; i < boneCount; i++) {
            int pOffset = i * 12;
            if (pOffset + 11 >= boneParams.length) break;

            float unk3 = boneParams[pOffset + 11];
            if (unk3 != 1.0f) continue;

            int sOffset = i * 4;
            if (sOffset + 2 >= stateBuffer.length) continue;

            computeOnePivotAbs(i, model.bakedBones, boneParams, stateBuffer, sOffset);
        }
    }

    private static void computeOnePivotAbs(int targetIdx, List<GeoModel.BakedBone> bones, float[] boneParams, float[] stateBuffer, int stateOffset) {
        int depth = 0;
        int idx = targetIdx;

        while (idx != -1) {
            if (depth >= pivotAbsPathScratch.length) {
                int[] newPath = new int[pivotAbsPathScratch.length * 2];
                System.arraycopy(pivotAbsPathScratch, 0, newPath, 0, pivotAbsPathScratch.length);
                pivotAbsPathScratch = newPath;
            }

            pivotAbsPathScratch[depth++] = idx;
            idx = bones.get(idx).parentIdx;
        }

        Matrix4f localMat = pivotAbsScratchMat.identity();
        boolean isVisible = true;

        for (int p = depth - 1; p >= 0; p--) {
            int boneIdx = pivotAbsPathScratch[p];
            GeoModel.BakedBone bone = bones.get(boneIdx);

            int pOffset = boneIdx * 12;
            if (pOffset + 11 >= boneParams.length) return;

            float animRx = boneParams[pOffset];
            float animRy = boneParams[pOffset + 1];
            float animRz = boneParams[pOffset + 2];
            float animTx = boneParams[pOffset + 3];
            float animTy = boneParams[pOffset + 4];
            float animTz = boneParams[pOffset + 5];
            float animSx = boneParams[pOffset + 6];
            float animSy = boneParams[pOffset + 7];
            float animSz = boneParams[pOffset + 8];

            if (animSx == 0.0f && animSy == 0.0f && animSz == 0.0f) {
                isVisible = false;
            }

            if (!isVisible) {
                return;
            }

            localMat.translate((bone.pivotX - animTx) * 0.0625f, (bone.pivotY + animTy) * 0.0625f, (bone.pivotZ + animTz) * 0.0625f);

            localMat.rotateZ(animRz);
            localMat.rotateY(animRy);
            localMat.rotateX(animRx);

            if (animSx != 1.0f || animSy != 1.0f || animSz != 1.0f) {
                localMat.scale(animSx, animSy, animSz);
            }

            if (boneIdx == targetIdx) {
                stateBuffer[stateOffset] = -localMat.m30() * 16.0f;
                stateBuffer[stateOffset + 1] = localMat.m31() * 16.0f;
                stateBuffer[stateOffset + 2] = localMat.m32() * 16.0f;
                return;
            }

            localMat.translate(-bone.pivotX / 16.0f, -bone.pivotY / 16.0f, -bone.pivotZ / 16.0f);
        }
    }
}
