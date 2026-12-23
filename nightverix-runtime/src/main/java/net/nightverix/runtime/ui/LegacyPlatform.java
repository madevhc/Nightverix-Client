package net.nightverix.runtime.ui;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** Minecraft 1.12.2 y anteriores: LWJGL 2, donde el teclado y el ratón se consultan en vez de avisar. */
final class LegacyPlatform extends Platform {
    private static final int WHEEL_STEP = 120;

    private final boolean[] buttons = new boolean[2];
    private boolean menuKeyDown;
    private char typed;

    /**
     * Con la interfaz cerrada solo vigila la tecla del menú y los clics. Con ella abierta se queda con todos los
     * eventos antes de que los lea el juego.
     */
    @Override
    void pollInput() {
        if (NightverixOverlay.consumesInput()) {
            readEvents();
        } else {
            watchKeys();
        }
        menuKeyDown = Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
    }

    private void readEvents() {
        while (Keyboard.next()) {
            typed = Keyboard.getEventCharacter();
            int action = Keyboard.getEventKeyState() ? Keys.PRESS : Keys.RELEASE;
            NightverixOverlay.onKey(fromLwjgl(Keyboard.getEventKey()), 0, action);
            if (!NightverixOverlay.consumesInput()) return;
        }
        while (Mouse.next()) {
            int button = Mouse.getEventButton();
            if (button >= 0) NightverixOverlay.onMouseButton(button, Mouse.getEventButtonState() ? Keys.PRESS : Keys.RELEASE);
            int wheel = Mouse.getEventDWheel();
            if (wheel != 0) NightverixOverlay.onScroll((double) wheel / WHEEL_STEP);
        }
    }

    private void watchKeys() {
        for (int button = 0; button < buttons.length; button++) {
            boolean down = Mouse.isButtonDown(button);
            if (down && !buttons[button] && cursorCaptured()) NightverixOverlay.onMouseButton(button, Keys.PRESS);
            buttons[button] = down;
        }
        if (menuKeyDown || !Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)) return;
        if (NightverixOverlay.onKey(Keys.RIGHT_SHIFT, 0, Keys.PRESS)) discardEvents();
    }

    private static void discardEvents() {
        while (Keyboard.next()) continue;
        while (Mouse.next()) continue;
    }

    @Override
    boolean refresh() {
        return Display.isCreated() && width() > 0 && height() > 0;
    }

    @Override
    int width() {
        return Display.getWidth();
    }

    @Override
    int height() {
        return Display.getHeight();
    }

    @Override
    float cursorX() {
        return Mouse.getX();
    }

    @Override
    float cursorY() {
        return height() - 1F - Mouse.getY();
    }

    @Override
    boolean keyDown(int key) {
        int code = toLwjgl(key);
        return code != Keyboard.KEY_NONE && Keyboard.isKeyDown(code);
    }

    @Override
    boolean mouseDown(int button) {
        return Mouse.isButtonDown(button);
    }

    @Override
    boolean cursorCaptured() {
        return Mouse.isGrabbed();
    }

    @Override
    String typed(int key, int scancode) {
        return Character.isLetterOrDigit(typed) ? String.valueOf(typed) : null;
    }

    @Override
    boolean supportsSamplers() {
        return GLContext.getCapabilities().OpenGL33;
    }

    @Override
    boolean isCoreProfile() {
        return false;
    }

    @Override
    void readIntegers(int parameter, IntBuffer target) {
        GL11.glGetInteger(parameter, target);
    }

    @Override
    void readBooleans(int parameter, ByteBuffer target) {
        GL11.glGetBoolean(parameter, target);
    }

    private static int fromLwjgl(int code) {
        switch (code) {
            case Keyboard.KEY_ESCAPE: return Keys.ESCAPE;
            case Keyboard.KEY_BACK: return Keys.BACKSPACE;
            case Keyboard.KEY_RSHIFT: return Keys.RIGHT_SHIFT;
            case Keyboard.KEY_SPACE: return Keys.SPACE;
            default: return -code;
        }
    }

    private static int toLwjgl(int key) {
        switch (key) {
            case Keys.W: return Keyboard.KEY_W;
            case Keys.A: return Keyboard.KEY_A;
            case Keys.S: return Keyboard.KEY_S;
            case Keys.D: return Keyboard.KEY_D;
            case Keys.C: return Keyboard.KEY_C;
            case Keys.SPACE: return Keyboard.KEY_SPACE;
            default: return Keyboard.KEY_NONE;
        }
    }
}
