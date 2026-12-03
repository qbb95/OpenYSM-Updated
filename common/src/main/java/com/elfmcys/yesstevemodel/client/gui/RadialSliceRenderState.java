package com.elfmcys.yesstevemodel.client.gui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

final class RadialSliceRenderState {
    private RadialSliceRenderState() {
    }

    static void appendQuad(VertexConsumer consumer, Matrix4f pose,
                           float x0, float y0, float x1, float y1,
                           float x2, float y2, float x3, float y3, int color) {
        consumer.addVertex(pose, x0, y0, 0.0f).setColor(color);
        consumer.addVertex(pose, x1, y1, 0.0f).setColor(color);
        consumer.addVertex(pose, x2, y2, 0.0f).setColor(color);
        consumer.addVertex(pose, x3, y3, 0.0f).setColor(color);
    }
}
