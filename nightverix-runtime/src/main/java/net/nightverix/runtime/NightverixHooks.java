package net.nightverix.runtime;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Puente entre las clases modificadas del juego y la interfaz. El juego solo usa tipos de Java para llegar
 * hasta aquí, así funciona igual aunque cada cargador aísle sus clases de una forma distinta.
 */
final class NightverixHooks implements BiFunction<String, Object, Object> {
    static final String PROPERTY = "nightverix.hooks";
    private static final String UI_ENTRY = "net.nightverix.runtime.ui.NightverixUi";
    private static final NightverixHooks INSTANCE = new NightverixHooks();

    private volatile ClassLoader gameLoader;
    private volatile BiFunction<String, Object, Object> ui;
    private Instrumentation instrumentation;
    private boolean failed;

    private NightverixHooks() {
    }

    static void install(Instrumentation instrumentation) {
        INSTANCE.instrumentation = instrumentation;
        System.getProperties().put(PROPERTY, INSTANCE);
    }

    static void useGameLoader(ClassLoader loader) {
        INSTANCE.gameLoader = loader;
    }

    @Override
    public Object apply(String hook, Object argument) {
        if (ui == null && !failed && "render".equals(hook)) start();
        if (ui != null) {
            try {
                return ui.apply(hook, argument);
            } catch (Throwable failure) {
                disable(failure);
            }
        }
        return unchanged(hook, argument);
    }

    @SuppressWarnings("unchecked")
    private void start() {
        try {
            NightverixUiLoader loader = new NightverixUiLoader(gameLoader);
            openGameModule(loader);
            ui = (BiFunction<String, Object, Object>) loader.loadClass(UI_ENTRY).getConstructor().newInstance();
        } catch (Throwable failure) {
            disable(failure);
        }
    }

    /** Los módulos llegaron con Java 9 y este código también arranca con Java 8, así que se usan por reflexión. */
    private void openGameModule(NightverixUiLoader loader) throws ReflectiveOperationException {
        if (instrumentation == null) return;
        Method getModule = Class.class.getMethod("getModule");
        Class<?> moduleType = getModule.getReturnType();
        Object game = getModule.invoke(Class.forName(GameNames.current().name("RenderSystem"), false, gameLoader));
        if (!(boolean) moduleType.getMethod("isNamed").invoke(game)) return;
        Object ui = ClassLoader.class.getMethod("getUnnamedModule").invoke(loader);
        Method isOpen = moduleType.getMethod("isOpen", String.class, moduleType);
        Map<String, Set<Object>> opens = new HashMap<>();
        for (Object packageName : (Set<?>) moduleType.getMethod("getPackages").invoke(game)) {
            if (!(boolean) isOpen.invoke(game, packageName, ui)) opens.put((String) packageName, Collections.singleton(ui));
        }
        if (opens.isEmpty()) return;
        Instrumentation.class
                .getMethod("redefineModule", moduleType, Set.class, Map.class, Map.class, Set.class, Map.class)
                .invoke(instrumentation, game, Collections.emptySet(), Collections.emptyMap(), opens,
                        Collections.emptySet(), Collections.emptyMap());
    }

    private void disable(Throwable failure) {
        failed = true;
        ui = null;
        System.err.println("[nightverix-runtime] interfaz desactivada tras un error: " + failure);
        failure.printStackTrace();
    }

    private static Object unchanged(String hook, Object argument) {
        boolean replacesValue = "fieldOfView".equals(hook) || "brightness".equals(hook) || "chatMessage".equals(hook);
        return replacesValue ? argument : Boolean.FALSE;
    }
}
