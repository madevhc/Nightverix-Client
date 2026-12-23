package net.nightverix.runtime.ui;

final class GameHooks {
    static final float ZOOM_FACTOR = .25F;
    private static final Double FULL_BRIGHTNESS = 15D;
    private static final Float LEGACY_FULL_BRIGHTNESS = 15F;

    static float zoomProgress;
    static boolean fullBrightness;
    static boolean customCrosshair;
    static boolean customEffects;
    static boolean extendedChatHistory;
    private static boolean worldView;

    private GameHooks() {
    }

    static void beginFieldOfView(boolean isWorldView) {
        worldView = isWorldView;
    }

    static Number fieldOfView(Number original) {
        if (!worldView || zoomProgress <= 0F) return original;
        float factor = 1F + (ZOOM_FACTOR - 1F) * zoomProgress;
        if (original instanceof Double) return original.doubleValue() * factor;
        return original.floatValue() * factor;
    }

    static Object brightness(Object original) {
        if (!fullBrightness) return original;
        if (original instanceof Float) return LEGACY_FULL_BRIGHTNESS;
        return FULL_BRIGHTNESS;
    }
}
