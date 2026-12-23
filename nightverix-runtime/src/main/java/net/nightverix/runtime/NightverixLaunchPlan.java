package net.nightverix.runtime;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class NightverixLaunchPlan {
    private static final String DEFAULT_MAIN = "net.minecraft.client.main.Main";

    final String version;
    final String mainClass;
    final List<Path> classpath;
    final Path cacheDirectory;
    final boolean dryRun;
    final String[] gameArguments;

    private NightverixLaunchPlan(String version, String mainClass, List<Path> classpath, Path cacheDirectory,
                                 boolean dryRun, String[] gameArguments) {
        this.version = version;
        this.mainClass = mainClass;
        this.classpath = classpath;
        this.cacheDirectory = cacheDirectory;
        this.dryRun = dryRun;
        this.gameArguments = gameArguments;
    }

    static NightverixLaunchPlan parse(String[] rawArguments) {
        String version = null;
        String mainClass = DEFAULT_MAIN;
        Path cache = null;
        String rawClasspath = null;
        boolean dryRun = false;
        List<String> gameArguments = new ArrayList<>();
        boolean gameArgumentMode = false;

        for (int i = 0; i < rawArguments.length; i++) {
            String argument = rawArguments[i];
            if (gameArgumentMode) {
                gameArguments.add(argument);
                continue;
            }
            if ("--".equals(argument)) {
                gameArgumentMode = true;
                continue;
            }
            switch (argument) {
                case "--nightverix-version":
                    version = requiredValue(rawArguments, ++i, argument);
                    break;
                case "--nightverix-main":
                    mainClass = requiredValue(rawArguments, ++i, argument);
                    break;
                case "--nightverix-classpath":
                    rawClasspath = requiredValue(rawArguments, ++i, argument);
                    break;
                case "--nightverix-cache":
                    cache = Paths.get(requiredValue(rawArguments, ++i, argument));
                    break;
                case "--nightverix-dry-run":
                    dryRun = true;
                    break;
                default:
                    throw new IllegalArgumentException("Argumento desconocido de Nightverix Runtime: " + argument);
            }
        }

        if (version == null || version.trim().isEmpty()) {
            throw new IllegalArgumentException("Falta --nightverix-version.");
        }
        if (rawClasspath == null || rawClasspath.trim().isEmpty()) {
            throw new IllegalArgumentException("Falta --nightverix-classpath.");
        }
        if (cache == null) {
            throw new IllegalArgumentException("Falta --nightverix-cache.");
        }

        List<Path> entries = Arrays.stream(rawClasspath.split(Pattern.quote(File.pathSeparator)))
                .filter(part -> !part.trim().isEmpty())
                .map(part -> Paths.get(part))
                .map(path -> path.toAbsolutePath().normalize())
                .collect(Collectors.toList());
        if (entries.isEmpty()) throw new IllegalArgumentException("El classpath de Nightverix está vacío.");
        for (Path entry : entries) {
            if (!Files.isRegularFile(entry)) {
                throw new IllegalArgumentException("No existe una biblioteca requerida por Nightverix Runtime: " + entry);
            }
        }

        return new NightverixLaunchPlan(version, mainClass, entries,
                cache.toAbsolutePath().normalize(), dryRun, gameArguments.toArray(new String[0]));
    }

    private static String requiredValue(String[] arguments, int index, String flag) {
        if (index >= arguments.length || arguments[index].startsWith("--nightverix-")) {
            throw new IllegalArgumentException("Falta el valor de " + flag + '.');
        }
        return arguments[index];
    }
}
