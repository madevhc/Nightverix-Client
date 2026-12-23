package net.nightverix.runtime.ui;

final class UiInput {
    float x;
    float y;
    float delta;
    boolean down;
    boolean pressed;
    boolean released;
    float scroll;

    private boolean pendingPress;
    private boolean pendingRelease;
    private float pendingScroll;

    void queueButton(int button, int action) {
        if (button != Keys.MOUSE_LEFT) return;
        if (action == Keys.PRESS) pendingPress = true;
        else pendingRelease = true;
    }

    void queueScroll(double amount) {
        pendingScroll += (float) amount;
    }

    void beginFrame(float mouseX, float mouseY, float frameDelta) {
        x = mouseX;
        y = mouseY;
        delta = frameDelta;
        pressed = pendingPress;
        released = pendingRelease;
        scroll = pendingScroll;
        if (pressed) down = true;
        if (released) down = false;
        pendingPress = false;
        pendingRelease = false;
        pendingScroll = 0F;
    }

    void reset() {
        down = false;
        pressed = false;
        released = false;
        pendingPress = false;
        pendingRelease = false;
        pendingScroll = 0F;
    }

    void convert(float scale, float originX, float originY) {
        x = (x - originX) / scale;
        y = (y - originY) / scale;
    }

    boolean inside(float left, float top, float width, float height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    boolean clicked(float left, float top, float width, float height) {
        return pressed && inside(left, top, width, height);
    }
}
