package net.nightverix.runtime;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class NightverixRuntimeCache {
    private final Path directory;

    NightverixRuntimeCache(Path directory) {
        this.directory = directory;
    }

    String record(NightverixLaunchPlan plan) throws IOException {
        String fingerprint = fingerprint(plan);
        Path target = directory.resolve(plan.version).resolve(fingerprint);
        Files.createDirectories(target);
        String manifest = "version=" + plan.version + '\n'
                + "mainClass=" + plan.mainClass + '\n'
                + "classpathEntries=" + plan.classpath.size() + '\n'
                + "fingerprint=" + fingerprint + '\n';
        Files.write(target.resolve("runtime.properties"), manifest.getBytes(StandardCharsets.UTF_8));
        return fingerprint;
    }

    private static String fingerprint(NightverixLaunchPlan plan) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(plan.version.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(plan.mainClass.getBytes(StandardCharsets.UTF_8));
            for (Path entry : plan.classpath) {
                digest.update((byte) 0);
                digest.update(entry.toString().getBytes(StandardCharsets.UTF_8));
                digest.update(Long.toString(Files.size(entry)).getBytes(StandardCharsets.UTF_8));
                digest.update(Long.toString(Files.getLastModifiedTime(entry).toMillis()).getBytes(StandardCharsets.UTF_8));
            }
            StringBuilder value = new StringBuilder(64);
            for (byte b : digest.digest()) value.append(String.format("%02x", b));
            return value.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Java no incluye SHA-256", impossible);
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo leer el classpath de Nightverix Runtime", exception);
        }
    }
}
