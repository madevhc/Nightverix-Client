package net.nightverix.runtime;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.security.cert.Certificate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class ClassArchiveIndex implements AutoCloseable {
    private static final class Archive {
        final JarFile file;
        final ProtectionDomain domain;

        Archive(JarFile file, ProtectionDomain domain) {
            this.file = file;
            this.domain = domain;
        }
    }

    static final class ClassBytes {
        final byte[] bytecode;
        final ProtectionDomain domain;

        ClassBytes(byte[] bytecode, ProtectionDomain domain) {
            this.bytecode = bytecode;
            this.domain = domain;
        }
    }

    private final Map<String, Archive> classes;
    private final List<Archive> archives;

    ClassArchiveIndex(List<Path> paths) {
        archives = paths.parallelStream().map(ClassArchiveIndex::open).collect(Collectors.toList());
        classes = new HashMap<>(65_536);
        for (Archive archive : archives) {
            archive.file.stream()
                    .map(ZipEntry::getName)
                    .filter(name -> name.endsWith(".class") && !name.startsWith("META-INF/"))
                    .forEach(name -> classes.putIfAbsent(name, archive));
        }
    }

    ClassBytes read(String className) throws IOException {
        String entryName = className.replace('.', '/').concat(".class");
        Archive archive = classes.get(entryName);
        if (archive == null) return null;
        try (InputStream stream = archive.file.getInputStream(archive.file.getJarEntry(entryName))) {
            return new ClassBytes(Streams.readAll(stream), archive.domain);
        }
    }

    @Override
    public void close() throws IOException {
        for (Archive archive : archives) archive.file.close();
    }

    private static Archive open(Path path) {
        try {
            JarFile file = openJar(path.toFile());
            CodeSource source = new CodeSource(toUrl(path), (Certificate[]) null);
            return new Archive(file, new ProtectionDomain(source, null));
        } catch (IOException failure) {
            throw new UncheckedIOException("No se pudo abrir " + path, failure);
        }
    }

    /** Desde Java 9 un JAR puede traer clases distintas para cada versión de Java. */
    private static JarFile openJar(File file) throws IOException {
        try {
            Object version = Runtime.class.getMethod("version").invoke(null);
            return JarFile.class.getConstructor(File.class, boolean.class, int.class, version.getClass())
                    .newInstance(file, false, ZipFile.OPEN_READ, version);
        } catch (NoSuchMethodException javaEight) {
            return new JarFile(file, false);
        } catch (InvocationTargetException failure) {
            throw new IOException(failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new IOException(failure);
        }
    }

    static URL toUrl(Path path) {
        try {
            return path.toUri().toURL();
        } catch (MalformedURLException exception) {
            throw new IllegalArgumentException("Classpath inválido: " + path, exception);
        }
    }
}
