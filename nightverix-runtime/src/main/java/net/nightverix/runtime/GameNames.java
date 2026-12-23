package net.nightverix.runtime;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Nombres internos de Minecraft para la versión y el cargador con los que arranca la partida. */
public final class GameNames {
    public enum Loader {
        VANILLA("Vanilla"),
        FABRIC("Fabric"),
        FORGE("Forge"),
        NEOFORGE("NeoForge");

        public final String title;

        Loader(String title) {
            this.title = title;
        }

        /** Forge usó nombres SRG hasta la 1.20.4, y NeoForge solo en su primera versión, la 1.20.1. */
        private int column(String version) {
            switch (this) {
                case VANILLA: return OBFUSCATED;
                case FABRIC: return INTERMEDIARY;
                case FORGE: return version.startsWith("1.21") || version.equals("1.20.6") ? MOJANG : SRG;
                default: return version.equals("1.20.1") ? SRG : MOJANG;
            }
        }
    }

    private static final int MOJANG = 1;
    private static final int OBFUSCATED = 2;
    private static final int INTERMEDIARY = 3;
    private static final int SRG = 4;
    private static final int DESCRIPTOR = 5;
    private static final Pattern CLASS_IN_DESCRIPTOR = Pattern.compile("L[^;]+;");
    private static GameNames current;

    public final Loader loader;
    public final String version;
    private final int column;
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, String> descriptors = new HashMap<>();

    private GameNames(Loader loader, String version) {
        this.loader = loader;
        this.version = version;
        column = loader.column(version);
        InputStream resource = GameNames.class.getResourceAsStream("/nightverix/names/" + version + ".tsv");
        if (resource == null) throw new IllegalArgumentException("Minecraft " + version + " no está soportado");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (!line.startsWith("#")) add(line.split("\t"));
            }
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo leer la tabla de nombres", exception);
        }
    }

    static GameNames use(Loader loader, String version) {
        current = new GameNames(loader, version);
        return current;
    }

    public static GameNames current() {
        return current;
    }

    /** Indica si esta versión del juego tiene esa clase, campo o método. */
    public boolean has(String key) {
        return names.containsKey(key);
    }

    /** Minecraft 1.12.2 y anteriores: otros nombres de clases y LWJGL 2. */
    public boolean isLegacy() {
        return !has("RenderSystem");
    }

    public boolean hasTotems() {
        return !isLegacy() || has("Items.TOTEM_OF_UNDYING");
    }

    public boolean hasAttackCooldown() {
        return !isLegacy() || has("EntityPlayer.getCooledAttackStrength");
    }

    public String name(String key) {
        String name = names.get(key);
        if (name == null) throw new IllegalArgumentException("Nombre sin registrar: " + key);
        return name;
    }

    String internalName(String key) {
        return name(key).replace('.', '/');
    }

    /** En Vanilla muchos métodos se llaman igual y hay que distinguirlos también por sus parámetros. */
    boolean matches(String key, String name, String descriptor) {
        if (!name(key).equals(name)) return false;
        String expected = descriptors.getOrDefault(key, descriptor);
        return column == OBFUSCATED ? expected.equals(descriptor) : shape(expected).equals(shape(descriptor));
    }

    /** El descriptor sin los nombres de las clases, que cambian de un cargador a otro. */
    private static String shape(String descriptor) {
        return CLASS_IN_DESCRIPTOR.matcher(descriptor).replaceAll("L;");
    }

    private void add(String[] row) {
        names.put(row[0], row[column]);
        if (row.length > DESCRIPTOR && !row[DESCRIPTOR].isEmpty()) descriptors.put(row[0], row[DESCRIPTOR]);
    }
}
