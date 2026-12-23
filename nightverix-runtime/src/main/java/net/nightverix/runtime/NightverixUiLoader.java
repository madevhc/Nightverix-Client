package net.nightverix.runtime;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

/** Carga la interfaz por encima de las clases del juego para que vea Minecraft y LWJGL con cualquier cargador. */
final class NightverixUiLoader extends ClassLoader {
    private static final String RUNTIME_PACKAGE = "net.nightverix.runtime.";
    private static final String UI_PACKAGE = RUNTIME_PACKAGE + "ui.";
    private static final ClassLoader RUNTIME_LOADER = NightverixUiLoader.class.getClassLoader();

    static {
        registerAsParallelCapable();
    }

    NightverixUiLoader(ClassLoader gameLoader) {
        super(gameLoader);
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!name.startsWith(RUNTIME_PACKAGE)) return super.loadClass(name, resolve);
        if (!name.startsWith(UI_PACKAGE)) return RUNTIME_LOADER.loadClass(name);
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            return loaded != null ? loaded : defineUiClass(name);
        }
    }

    @Override
    public URL getResource(String name) {
        URL own = RUNTIME_LOADER.getResource(name);
        return own != null ? own : super.getResource(name);
    }

    private Class<?> defineUiClass(String name) throws ClassNotFoundException {
        try (InputStream resource = RUNTIME_LOADER.getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (resource == null) throw new ClassNotFoundException(name);
            byte[] bytecode = Streams.readAll(resource);
            return defineClass(name, bytecode, 0, bytecode.length);
        } catch (IOException exception) {
            throw new ClassNotFoundException(name, exception);
        }
    }
}
