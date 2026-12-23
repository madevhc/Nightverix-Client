package net.nightverix.runtime.ui;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;

final class GlState {
    static final boolean HAS_SAMPLERS = Platform.CURRENT.supportsSamplers();

    static final int TEXTURE_UNITS = 3;
    /** LWJGL 2 exige 16 huecos aunque la consulta devuelva menos valores. */
    private static final int STATE_VALUES = 16;

    private static final int GL_ALPHA_TEST = 0x0BC0;
    private static final int[] CORE_CAPABILITIES = {
            GL11.GL_BLEND, GL11.GL_DEPTH_TEST, GL11.GL_SCISSOR_TEST, GL11.GL_CULL_FACE, GL11.GL_STENCIL_TEST
    };
    private static final boolean HAS_ALPHA_TEST = !Platform.CURRENT.isCoreProfile();
    private static final int[] CAPABILITIES = capabilities();
    private static final int[] UNPACK_PARAMETERS = {
            GL11.GL_UNPACK_ALIGNMENT, GL11.GL_UNPACK_ROW_LENGTH, GL11.GL_UNPACK_SKIP_ROWS,
            GL11.GL_UNPACK_SKIP_PIXELS, GL12.GL_UNPACK_SKIP_IMAGES, GL12.GL_UNPACK_IMAGE_HEIGHT
    };

    private final boolean[] enabled = new boolean[CAPABILITIES.length];
    private final int[] textures = new int[TEXTURE_UNITS];
    private final int[] samplers = new int[TEXTURE_UNITS];
    private final int[] unpack = new int[UNPACK_PARAMETERS.length];
    private final IntBuffer viewport = BufferUtils.createIntBuffer(STATE_VALUES);
    private final IntBuffer scissor = BufferUtils.createIntBuffer(STATE_VALUES);
    private final ByteBuffer colorMask = BufferUtils.createByteBuffer(STATE_VALUES);
    private int program;
    private int vertexArray;
    private int arrayBuffer;
    private int unpackBuffer;
    private int drawFramebuffer;
    private int readFramebuffer;
    private int activeTexture;
    private int blendSourceRgb;
    private int blendTargetRgb;
    private int blendSourceAlpha;
    private int blendTargetAlpha;
    private int blendEquationRgb;
    private int blendEquationAlpha;
    private boolean depthMask;

    /** Hasta la 1.16.5 el juego usa un contexto antiguo, donde la prueba alfa puede borrar los bordes suaves. */
    void disableAlphaTest() {
        if (HAS_ALPHA_TEST) GL11.glDisable(GL_ALPHA_TEST);
    }

    private static int[] capabilities() {
        if (!HAS_ALPHA_TEST) return CORE_CAPABILITIES;
        int[] all = Arrays.copyOf(CORE_CAPABILITIES, CORE_CAPABILITIES.length + 1);
        all[CORE_CAPABILITIES.length] = GL_ALPHA_TEST;
        return all;
    }

    void save() {
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        for (int unit = 0; unit < TEXTURE_UNITS; unit++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
            textures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (HAS_SAMPLERS) samplers[unit] = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        }
        for (int index = 0; index < CAPABILITIES.length; index++) enabled[index] = GL11.glIsEnabled(CAPABILITIES[index]);
        blendSourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        blendTargetRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        blendSourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        blendTargetAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        blendEquationRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        blendEquationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        Platform.CURRENT.readBooleans(GL11.GL_COLOR_WRITEMASK, colorMask);
        Platform.CURRENT.readIntegers(GL11.GL_VIEWPORT, viewport);
        Platform.CURRENT.readIntegers(GL11.GL_SCISSOR_BOX, scissor);
    }

    void restore() {
        for (int index = 0; index < CAPABILITIES.length; index++) {
            if (enabled[index]) GL11.glEnable(CAPABILITIES[index]);
            else GL11.glDisable(CAPABILITIES[index]);
        }
        GL14.glBlendFuncSeparate(blendSourceRgb, blendTargetRgb, blendSourceAlpha, blendTargetAlpha);
        GL20.glBlendEquationSeparate(blendEquationRgb, blendEquationAlpha);
        GL11.glDepthMask(depthMask);
        GL11.glColorMask(colorMask.get(0) != 0, colorMask.get(1) != 0, colorMask.get(2) != 0, colorMask.get(3) != 0);
        GL11.glViewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
        GL11.glScissor(scissor.get(0), scissor.get(1), scissor.get(2), scissor.get(3));
        for (int unit = 0; unit < TEXTURE_UNITS; unit++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[unit]);
            if (HAS_SAMPLERS) GL33.glBindSampler(unit, samplers[unit]);
        }
        GL13.glActiveTexture(activeTexture);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
        GL30.glBindVertexArray(vertexArray);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
        GL20.glUseProgram(program);
    }

    void beginUpload() {
        unpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        for (int index = 0; index < UNPACK_PARAMETERS.length; index++) {
            unpack[index] = GL11.glGetInteger(UNPACK_PARAMETERS[index]);
            GL11.glPixelStorei(UNPACK_PARAMETERS[index], index == 0 ? 1 : 0);
        }
    }

    void endUpload() {
        for (int index = 0; index < UNPACK_PARAMETERS.length; index++) {
            GL11.glPixelStorei(UNPACK_PARAMETERS[index], unpack[index]);
        }
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
    }
}
