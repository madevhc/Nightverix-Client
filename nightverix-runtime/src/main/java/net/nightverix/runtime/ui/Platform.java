package net.nightverix.runtime.ui;

import net.nightverix.runtime.GameNames;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** La ventana, el teclado, el ratón y las consultas a OpenGL que cambian entre LWJGL 3 y LWJGL 2. */
abstract class Platform {
    static final Platform CURRENT = GameNames.current().isLegacy() ? new LegacyPlatform() : new ModernPlatform();

    /** Actualiza las medidas de la ventana; devuelve falso si todavía no se puede dibujar. */
    abstract boolean refresh();

    abstract int width();

    abstract int height();

    abstract float cursorX();

    abstract float cursorY();

    abstract boolean keyDown(int key);

    abstract boolean mouseDown(int button);

    /** Indica si el juego tiene atrapado el cursor, es decir, si se está jugando. */
    abstract boolean cursorCaptured();

    /** En LWJGL 2 es el propio juego quien suelta y atrapa el cursor. */
    void releaseCursor() {
    }

    void captureCursor() {
    }

    /** Solo hace falta donde el teclado y el ratón no avisan por sí mismos. */
    void pollInput() {
    }

    /** El texto que escribe una tecla, o nulo si no escribe nada. */
    abstract String typed(int key, int scancode);

    abstract boolean supportsSamplers();

    abstract boolean isCoreProfile();

    abstract void readIntegers(int parameter, IntBuffer target);

    abstract void readBooleans(int parameter, ByteBuffer target);
}
