package com.elfmcys.yesstevemodel.client.renderer;

import net.minecraft.client.renderer.MultiBufferSource;

public final class RenderContext {
    private static final ThreadLocal<MultiBufferSource> BUFFER = new ThreadLocal<>();
    private static final ClassValue<Boolean> REAL_CAMERA_CAPTURE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (type.getName().equals("com.xtracr.realcamera.renderer.MultiVertexCatcher")) {
                return true;
            }
            for (Class<?> implemented : type.getInterfaces()) {
                if (get(implemented)) {
                    return true;
                }
            }
            return type.getSuperclass() != null && get(type.getSuperclass());
        }
    };

    private RenderContext() {
    }

    public static MultiBufferSource enter(MultiBufferSource buffer) {
        MultiBufferSource previous = BUFFER.get();
        BUFFER.set(buffer);
        return previous;
    }

    public static void restore(MultiBufferSource previous) {
        if (previous == null) {
            BUFFER.remove();
        } else {
            BUFFER.set(previous);
        }
    }

    public static boolean isExternalCapture() {
        return isExternalCapture(BUFFER.get());
    }

    public static boolean isExternalCapture(MultiBufferSource buffer) {
        return buffer != null && REAL_CAMERA_CAPTURE.get(buffer.getClass());
    }
}
