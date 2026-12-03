package rip.ysm.gpu;

import com.elfmcys.yesstevemodel.geckolib3.geo.render.built.GeoModel;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class GpuMeshBuilder {
    public static GpuMesh build(GeoModel model) {
        if (model.bakedBones == null || model.bakedBones.isEmpty()) return null;
        RenderSystem.assertOnRenderThread();
        int[] meta = new int[9];
        ByteBuffer modelBuf = model.serializeBakedMesh();
        long handle;
        try {
            handle = GeoModel.nBuildGpuMesh(modelBuf, meta);
        } finally {
            MemoryUtil.memFree(modelBuf);
        }
        if (handle == 0) {
            return null;
        }
        int vertexCount = meta[0];
        int indexCount = meta[1];
        int boneCount = meta[2];

        ByteBuffer vbuf = GeoModel.nGetGpuMeshVertexBuffer(handle);
        ByteBuffer ibuf = GeoModel.nGetGpuMeshIndexBuffer(handle);
        if (vbuf == null || ibuf == null) {
            GeoModel.nFreeGpuMesh(handle);
            return null;
        }
        vbuf.order(ByteOrder.nativeOrder());
        ibuf.order(ByteOrder.nativeOrder());

        int savedVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int savedArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int savedSsbo = GL11.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_BINDING);
        int vao = 0;
        int vbo = 0;
        int ibo = 0;
        int ssbo = 0;
        boolean built = false;
        try {
            vao = GlStateManager._glGenVertexArrays();
            vbo = GlStateManager._glGenBuffers();
            ibo = GlStateManager._glGenBuffers();
            ssbo = GlStateManager._glGenBuffers();
            if (vao == 0 || vbo == 0 || ibo == 0 || ssbo == 0) return null;

            GlStateManager._glBindVertexArray(vao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GlStateManager._glBufferData(GL15.GL_ARRAY_BUFFER, vbuf, GL15.GL_STATIC_DRAW);
            GlStateManager._glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ibo);
            GlStateManager._glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, ibuf, GL15.GL_STATIC_DRAW);

            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 32, 0L);
            GL20.glEnableVertexAttribArray(1);
            GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 32, 12L);
            GL20.glEnableVertexAttribArray(2);
            GL20.glVertexAttribPointer(2, 4, GL33.GL_INT_2_10_10_10_REV, true, 32, 20L);
            GL20.glEnableVertexAttribArray(3);
            GL30.glVertexAttribIPointer(3, 1, GL11.GL_UNSIGNED_SHORT, 32, 24L);
            GL20.glEnableVertexAttribArray(4);
            GL20.glVertexAttribPointer(4, 1, GL11.GL_UNSIGNED_BYTE, false, 32, 27L);

            GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, ssbo);
            GlStateManager._glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, (long) boneCount * 144, GL15.GL_DYNAMIC_DRAW);
            GeoModel.nReleaseGpuMeshScratch(handle);

            GpuMesh mesh = new GpuMesh(handle, vao, vbo, ibo, ssbo, vertexCount, indexCount, boneCount,
                    meta[3], meta[4], meta[5], meta[6], meta[7], meta[8]);
            built = true;
            return mesh;
        } finally {
            GlStateManager._glBindVertexArray(savedVao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, savedArrayBuffer);
            GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, savedSsbo);
            if (!built) {
                if (vao != 0) GlStateManager._glDeleteVertexArrays(vao);
                if (vbo != 0) GlStateManager._glDeleteBuffers(vbo);
                if (ibo != 0) GlStateManager._glDeleteBuffers(ibo);
                if (ssbo != 0) GlStateManager._glDeleteBuffers(ssbo);
                GeoModel.nFreeGpuMesh(handle);
            }
        }
    }
}
