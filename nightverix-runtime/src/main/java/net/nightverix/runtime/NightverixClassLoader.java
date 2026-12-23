package net.nightverix.runtime;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.List;

final class NightverixClassLoader extends URLClassLoader {
    /** Parece de Java, pero llega con las bibliotecas de Minecraft 1.7.10. */
    private static final String BUNDLED_JAVAX_PACKAGE = "javax.vecmath.";

    static {
        registerAsParallelCapable();
    }

    private final NightverixTransformPipeline transforms;
    private final ClassArchiveIndex archives;

    NightverixClassLoader(List<Path> entries, NightverixTransformPipeline transforms, ClassLoader parent) {
        super(entries.stream().map(ClassArchiveIndex::toUrl).toArray(URL[]::new), parent);
        this.transforms = transforms;
        archives = new ClassArchiveIndex(entries);
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) loaded = shouldDelegate(name) ? getParent().loadClass(name) : findOwnClass(name);
            if (loaded == null) loaded = getParent().loadClass(name);
            if (resolve) resolveClass(loaded);
            return loaded;
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        Class<?> found = findOwnClass(name);
        if (found == null) throw new ClassNotFoundException(name);
        return found;
    }

    @Override
    public void close() throws IOException {
        archives.close();
        super.close();
    }

    private Class<?> findOwnClass(String name) throws ClassNotFoundException {
        try {
            ClassArchiveIndex.ClassBytes found = archives.read(name);
            if (found == null) return null;
            byte[] bytecode = transforms.apply(name, found.bytecode, this);
            return defineClass(name, bytecode, 0, bytecode.length, found.domain);
        } catch (IOException exception) {
            throw new ClassNotFoundException("No se pudo leer " + name, exception);
        }
    }

    private static boolean shouldDelegate(String name) {
        return name.startsWith("java.") || name.startsWith("jdk.") || name.startsWith("sun.")
                || name.startsWith("javax.") && !name.startsWith(BUNDLED_JAVAX_PACKAGE)
                || name.startsWith("net.nightverix.runtime.");
    }
}
