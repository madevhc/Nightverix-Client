package net.nightverix.runtime.ui;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL32;

import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.IntBuffer;

/** Minecraft 1.16.5 y posteriores: LWJGL 3 con GLFW. */
final class ModernPlatform extends Platform {
    private final IntBuffer first = BufferUtils.createIntBuffer(1);
    private final IntBuffer second = BufferUtils.createIntBuffer(1);
    private final DoubleBuffer cursorX = BufferUtils.createDoubleBuffer(1);
    private final DoubleBuffer cursorY = BufferUtils.createDoubleBuffer(1);
    private int width;
    private int height;
    private double capturedX;
    private double capturedY;

    @Override
    boolean refresh() {
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0L) return false;
        GLFW.glfwGetFramebufferSize(window, first, second);
        width = first.get(0);
        height = second.get(0);
        return width > 0 && height > 0;
    }

    @Override
    int width() {
        return width;
    }

    @Override
    int height() {
        return height;
    }

    @Override
    float cursorX() {
        readCursor();
        return (float) (cursorX.get(0) * width / Math.max(1, first.get(0)));
    }

    @Override
    float cursorY() {
        readCursor();
        return (float) (cursorY.get(0) * height / Math.max(1, second.get(0)));
    }

    @Override
    boolean keyDown(int key) {
        return GLFW.glfwGetKey(GLFW.glfwGetCurrentContext(), key) == GLFW.GLFW_PRESS;
    }

    @Override
    boolean mouseDown(int button) {
        return GLFW.glfwGetMouseButton(GLFW.glfwGetCurrentContext(), button) == GLFW.GLFW_PRESS;
    }

    @Override
    boolean cursorCaptured() {
        return GLFW.glfwGetInputMode(GLFW.glfwGetCurrentContext(), GLFW.GLFW_CURSOR) == GLFW.GLFW_CURSOR_DISABLED;
    }

    @Override
    void releaseCursor() {
        long window = GLFW.glfwGetCurrentContext();
        readCursor();
        capturedX = cursorX.get(0);
        capturedY = cursorY.get(0);
        GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        GLFW.glfwSetCursorPos(window, first.get(0) * .5D, second.get(0) * .5D);
    }

    @Override
    void captureCursor() {
        long window = GLFW.glfwGetCurrentContext();
        GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
        GLFW.glfwSetCursorPos(window, capturedX, capturedY);
    }

    @Override
    String typed(int key, int scancode) {
        return GLFW.glfwGetKeyName(key, scancode);
    }

    @Override
    boolean supportsSamplers() {
        return GL.getCapabilities().OpenGL33;
    }

    @Override
    boolean isCoreProfile() {
        return GL.getCapabilities().OpenGL32
                && (GL11C.glGetInteger(GL32.GL_CONTEXT_PROFILE_MASK) & GL32.GL_CONTEXT_CORE_PROFILE_BIT) != 0;
    }

    @Override
    void readIntegers(int parameter, IntBuffer target) {
        GL11C.glGetIntegerv(parameter, target);
    }

    @Override
    void readBooleans(int parameter, ByteBuffer target) {
        GL11C.glGetBooleanv(parameter, target);
    }

    private void readCursor() {
        long window = GLFW.glfwGetCurrentContext();
        GLFW.glfwGetWindowSize(window, first, second);
        GLFW.glfwGetCursorPos(window, cursorX, cursorY);
    }
}
