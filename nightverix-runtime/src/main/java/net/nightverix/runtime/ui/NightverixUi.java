package net.nightverix.runtime.ui;

import java.util.function.BiFunction;

/** Recibe las llamadas del juego y las reparte a la interfaz. */
public final class NightverixUi implements BiFunction<String, Object, Object> {
    @Override
    public Object apply(String hook, Object argument) {
        switch (hook) {
            case "render":
                NightverixOverlay.render();
                return Boolean.FALSE;
            case "tick":
                NightverixOverlay.pollInput();
                return Boolean.FALSE;
            case "beginFieldOfView":
                GameHooks.beginFieldOfView(number(argument, 0) != 0D);
                return Boolean.FALSE;
            case "fieldOfView":
                return GameHooks.fieldOfView((Number) argument);
            case "brightness":
                return GameHooks.brightness(argument);
            case "hidesCrosshair":
                return GameHooks.customCrosshair;
            case "hidesEffects":
                return GameHooks.customEffects;
            case "hidesDebug":
                return NightverixOverlay.hidesDebug();
            case "extendsChatHistory":
                return GameHooks.extendedChatHistory;
            case "chatMessage":
                return NightverixOverlay.chatMessage(argument);
            case "beginElement":
                return NightverixOverlay.beginElement((Object[]) argument);
            case "endElement":
                NightverixOverlay.endElement();
                return Boolean.FALSE;
            case "fill":
                return NightverixOverlay.skipsFill((double[]) argument);
            case "consumesInput":
                return NightverixOverlay.consumesInput();
            case "mouseButton":
                return NightverixOverlay.onMouseButton((int) number(argument, 0), (int) number(argument, 1));
            case "scroll":
                return NightverixOverlay.onScroll(number(argument, 0));
            case "key":
                return NightverixOverlay.onKey((int) number(argument, 0), (int) number(argument, 1), (int) number(argument, 2));
            default:
                throw new IllegalArgumentException("Enganche desconocido: " + hook);
        }
    }

    private static double number(Object argument, int index) {
        return ((double[]) argument)[index];
    }
}
