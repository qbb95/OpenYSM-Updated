package rip.ysm.gpu;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.util.log.ChatLogger;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL20;

public final class BoneSkinShader {
    public static final int ssbo = 0;
    private static int program = 0;
    private static int locProj = -1;
    private static int locModelView = -1;
    private static int locLight0 = -1;
    private static int locLight1 = -1;
    private static int locColor = -1;
    private static int locOverlay = -1;
    private static int locFogStart = -1;
    private static int locFogEnd = -1;
    private static int locFogColor = -1;
    private static int locFogShape = -1;
    private static int locAlphaMode = -1;
    private static boolean failed = false;

    public static synchronized boolean ensureCompiled() {
        if (program != 0) return true;
        if (failed) return false;
        RenderSystem.assertOnRenderThread();

        try {
            int vs = ShaderUtil.compileShaderFromResource(GL20.GL_VERTEX_SHADER, "/bone_skin.vsh");
            int fs = ShaderUtil.compileShaderFromResource(GL20.GL_FRAGMENT_SHADER, "/bone_skin.fsh");
            int prog = ShaderUtil.linkProgramWith(p -> {
                GL20.glBindAttribLocation(p, 0, "a_position");
                GL20.glBindAttribLocation(p, 1, "a_uv");
                GL20.glBindAttribLocation(p, 2, "a_normal");
                GL20.glBindAttribLocation(p, 3, "a_boneId");
                GL20.glBindAttribLocation(p, 4, "a_cullable");
            }, vs, fs);

            locProj = GL20.glGetUniformLocation(prog, "u_proj");
            locModelView = GL20.glGetUniformLocation(prog, "u_modelView");
            locLight0 = GL20.glGetUniformLocation(prog, "u_light0");
            locLight1 = GL20.glGetUniformLocation(prog, "u_light1");
            locColor = GL20.glGetUniformLocation(prog, "u_color");
            locOverlay = GL20.glGetUniformLocation(prog, "u_packedOverlay");
            locFogStart = GL20.glGetUniformLocation(prog, "u_fogStart");
            locFogEnd = GL20.glGetUniformLocation(prog, "u_fogEnd");
            locFogColor = GL20.glGetUniformLocation(prog, "u_fogColor");
            locFogShape = GL20.glGetUniformLocation(prog, "u_fogShape");
            locAlphaMode = GL20.glGetUniformLocation(prog, "u_alphaMode");

            program = prog;
            return true;
        } catch (Throwable t) {
            ChatLogger.INSTANCE.logFormatted("Failed to compile shader program, please check the log");
            YesSteveModel.LOGGER.error("Failed to compile shader program.", t);
            failed = true;
            return false;
        }
    }

    public static int program() {
        return program;
    }

    public static int locProj() {
        return locProj;
    }

    public static int locLight0() {
        return locLight0;
    }

    public static int locLight1() {
        return locLight1;
    }

    public static int locModelView() {
        return locModelView;
    }

    public static int locColor() {
        return locColor;
    }

    public static int locOverlay() {
        return locOverlay;
    }

    public static int locFogStart() {
        return locFogStart;
    }

    public static int locFogEnd() {
        return locFogEnd;
    }

    public static int locFogColor() {
        return locFogColor;
    }

    public static int locFogShape() {
        return locFogShape;
    }

    public static int locAlphaMode() {
        return locAlphaMode;
    }

}
