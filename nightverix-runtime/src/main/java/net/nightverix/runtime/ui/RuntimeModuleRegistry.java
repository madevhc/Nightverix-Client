package net.nightverix.runtime.ui;

import net.nightverix.runtime.GameNames;
import net.nightverix.runtime.ui.RuntimeModule.Category;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public final class RuntimeModuleRegistry {
    static final class Settings {
        int accent;
        float hudScale = 1F;
        float hudOpacity = 1F;
        int previousParticles = -1;
        boolean hitboxesShown;
    }

    private static final int CONFIG_VERSION = 2;
    private static final float LEGACY_EDGE = .05F;
    private static final Path CONFIG_FILE =
            Paths.get(System.getProperty("user.dir"), "config", "nightverix-runtime.properties");
    private static final Settings SETTINGS = new Settings();
    private static boolean dirty;

    public static final List<RuntimeModule> ALL = supported(
            hud("branding", "Marca Nightverix", "El logotipo del cliente en pantalla", "moon", true, 0F, 0F),
            hud("fps", "FPS", "Fotogramas por segundo en tiempo real", "gauge", true, 0F, .055F),
            hud("coords", "Coordenadas", "Tu posición exacta y hacia dónde miras", "map-pin", true, 0F, .11F),
            hud("dimension", "Dimensión", "En qué dimensión te encuentras", "globe", false, 0F, .165F),
            hud("biome", "Bioma", "El bioma que estás pisando", "trees", false, 0F, .22F),
            hud("day_counter", "Contador de días", "Días que han pasado en el mundo", "calendar-days", false, 0F, .275F),
            hud("light_warning", "Aviso de luz", "Avisa donde pueden aparecer monstruos", "triangle-alert", false, 0F, .33F),
            hud("death_coords", "Coordenadas de muerte", "Recuerda dónde perdiste tus cosas", "skull", false, 0F, .385F),
            hud("clock", "Reloj", "La hora real, sin salir del juego", "clock", false, 1F, 0F),
            hud("playtime", "Tiempo de juego", "Cuánto llevas en esta sesión", "timer", false, 1F, .055F),
            hud("ping", "Ping", "Tu latencia con el servidor", "wifi", false, 1F, .11F),
            hud("memory", "RAM", "Memoria que está usando el juego", "memory-stick", false, 1F, .165F),
            hud("fps_graph", "Gráfico de FPS", "La evolución de tus FPS", "chart-line", false, 1F, .31F),
            hud("ping_graph", "Gráfico de ping", "La evolución de tu latencia", "activity", false, 1F, .425F),
            hud("potions", "Efectos", "Pociones activas y cuánto les queda", "flask-conical", false, 1F, .57F),
            hud("keystrokes", "Teclas", "Muestra las teclas que pulsas", "keyboard", false, 0F, .8F),
            hud("held_item", "Objeto en mano", "Nombre, cantidad y durabilidad", "hand", false, .5F, .8F),
            combat("cps", "CPS", "Clics por segundo de cada botón", "mouse-pointer-click", true, 1F, .235F),
            combat("cooldown", "Enfriamiento", "Cuándo tu golpe hace todo el daño", "swords", true, .5F, .56F),
            combat("armor", "Armadura", "La durabilidad de cada pieza", "shield", true, .985F, .97F),
            combat("totems", "Contador de tótems", "Tótems que te quedan en el inventario", "heart-pulse", true, .8F, 1F),
            combat("durability", "Durabilidad baja", "Avisa antes de que se rompa tu objeto", "hammer", true, .5F, .2F),
            combat("hitbox", "Hitboxes", "Muestra el contorno de las entidades", "box", true, -1F, -1F),
            visual("zoom", "Zoom", "Mantén pulsada la tecla C para acercar", "zoom-in", true, -1F),
            visual("fullbright", "Fullbright", "Ve con claridad en la oscuridad", "sun", true, -1F),
            visual("pointer", "Puntero", "Una mira más limpia y con tu color", "crosshair", true, -1F),
            visual("particles", "Menos partículas", "Reduce las partículas y gana FPS", "sparkles", true, -1F),
            element("bossbar", "Barra de jefe", "Mueve y agranda la barra de los jefes", "crown", .5F, 0F).with(
                    option("hidden", "Ocultar", "No enseña la barra de los jefes", false)),
            element("scoreboard", "Marcador", "Mueve o esconde el marcador", "list-ordered", 1F, .36F).with(
                    option("hidden", "Ocultar", "No enseña el marcador del servidor", false)),
            visual("nametags", "Nombres", "Mejora los nombres sobre los jugadores", "tag", false, -1F),
            game("chat", "Chat", "Hora, fondo e historial a tu gusto", "message-square", true).with(
                    option("time", "Hora de los mensajes", "La añade delante de cada mensaje nuevo", true),
                    option("background", "Fondo oscuro", "El recuadro de Minecraft detrás del texto", true),
                    option("history", "Historial largo", "Guarda 1000 mensajes en vez de 100", true)),
            game("f3", "F3 personalizado", "Elige qué datos enseña F3", "bug", true).with(
                    option("fps", "FPS", "Fotogramas por segundo", true),
                    option("position", "Posición", "Tus coordenadas exactas", true),
                    option("block", "Bloque y chunk", "Dónde estás dentro del mapa", true),
                    option("facing", "Dirección", "Hacia dónde miras", true),
                    option("biome", "Bioma", "El bioma que pisas", true),
                    option("dimension", "Dimensión", "Superficie, Nether o El End", false),
                    option("light", "Luz", "La del bloque y la del cielo", true),
                    option("time", "Día y hora", "El tiempo del mundo", true),
                    option("ping", "Ping", "Tu latencia", false),
                    option("memory", "Memoria", "La que usa el juego", true),
                    option("graphics", "Gráfica", "Tu tarjeta y la resolución", false),
                    option("version", "Versión", "Minecraft, cargador y Java", true)),
            game("afk", "Protección AFK", "Te cuida mientras no estás", "power", false),
            game("reconnect", "Reconexión", "Vuelve al servidor si se cae", "plug", false)
    );

    private static final Map<String, RuntimeModule> BY_ID = new LinkedHashMap<>();

    static {
        for (RuntimeModule module : ALL) BY_ID.put(module.id, module);
        load();
        for (RuntimeModule module : ALL) module.toggleProgress = module.isActive() ? 1F : 0F;
    }

    private RuntimeModuleRegistry() {
    }

    /** Deja fuera los módulos sobre cosas que la versión del juego todavía no tiene. */
    private static List<RuntimeModule> supported(RuntimeModule... modules) {
        GameNames names = GameNames.current();
        List<RuntimeModule> found = new ArrayList<>();
        for (RuntimeModule module : modules) {
            boolean missingTotems = module.id.contains("totem") && !names.hasTotems();
            boolean missingCooldown = module.id.equals("cooldown") && !names.hasAttackCooldown();
            if (!missingTotems && !missingCooldown) found.add(module);
        }
        return Collections.unmodifiableList(found);
    }

    static Settings settings() {
        return SETTINGS;
    }

    static RuntimeModule get(String id) {
        return BY_ID.get(id);
    }

    static boolean isActive(String id) {
        return BY_ID.get(id).isActive();
    }

    static void toggle(RuntimeModule module) {
        if (!module.available) return;
        module.enabled = !module.enabled;
        markDirty();
    }

    static void markDirty() {
        dirty = true;
    }

    static void saveIfDirty() {
        if (!dirty) return;
        dirty = false;
        Properties properties = new Properties();
        properties.setProperty("version", Integer.toString(CONFIG_VERSION));
        properties.setProperty("accent", Integer.toString(SETTINGS.accent));
        properties.setProperty("hud.scale", Float.toString(SETTINGS.hudScale));
        properties.setProperty("hud.opacity", Float.toString(SETTINGS.hudOpacity));
        properties.setProperty("particles.previous", Integer.toString(SETTINGS.previousParticles));
        properties.setProperty("hitboxes.shown", Boolean.toString(SETTINGS.hitboxesShown));
        for (RuntimeModule module : ALL) {
            properties.setProperty(module.id + ".enabled", Boolean.toString(module.enabled));
            for (ModuleOption option : module.options) {
                properties.setProperty(optionKey(module, option), Boolean.toString(option.enabled));
            }
            if (!module.positionable) continue;
            properties.setProperty(module.id + ".x", Float.toString(module.x));
            properties.setProperty(module.id + ".y", Float.toString(module.y));
            properties.setProperty(module.id + ".scale", Float.toString(module.scale));
            properties.setProperty(module.id + ".background", Boolean.toString(module.background));
        }
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            try (OutputStream output = Files.newOutputStream(CONFIG_FILE)) {
                properties.store(output, "Nightverix Runtime");
            }
        } catch (Exception failure) {
            System.err.println("[nightverix-runtime] no se pudo guardar la configuración: " + failure.getMessage());
        }
    }

    private static void load() {
        if (!Files.isRegularFile(CONFIG_FILE)) return;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(CONFIG_FILE)) {
            properties.load(input);
        } catch (Exception failure) {
            System.err.println("[nightverix-runtime] no se pudo leer la configuración: " + failure.getMessage());
            return;
        }
        boolean legacy = number(properties, "version", 1F, 1F, 99F) < 2F;
        SETTINGS.accent = (int) number(properties, "accent", 0F, 0F, Theme.ACCENTS.length - 1F);
        SETTINGS.hudScale = number(properties, "hud.scale", 1F, RuntimeModule.MINIMUM_SCALE, RuntimeModule.MAXIMUM_SCALE);
        SETTINGS.hudOpacity = number(properties, "hud.opacity", 1F, .2F, 1F);
        SETTINGS.previousParticles = (int) number(properties, "particles.previous", -1F, -1F, 2F);
        SETTINGS.hitboxesShown = Boolean.parseBoolean(properties.getProperty("hitboxes.shown"));
        for (RuntimeModule module : ALL) {
            module.enabled = Boolean.parseBoolean(
                    properties.getProperty(module.id + ".enabled", Boolean.toString(module.enabled)));
            for (ModuleOption option : module.options) {
                option.enabled = Boolean.parseBoolean(
                        properties.getProperty(optionKey(module, option), Boolean.toString(option.enabled)));
            }
            if (!module.positionable) continue;
            module.scale = number(properties, module.id + ".scale", 1F, RuntimeModule.MINIMUM_SCALE, RuntimeModule.MAXIMUM_SCALE);
            module.background = Boolean.parseBoolean(properties.getProperty(module.id + ".background", "true"));
            float x = number(properties, module.id + ".x", module.x, 0F, 1F);
            float y = number(properties, module.id + ".y", module.y, 0F, 1F);
            if (!legacy) {
                module.x = x;
                module.y = y;
            } else if (Math.abs(x - module.legacyX()) > .001F || Math.abs(y - module.legacyY()) > .001F) {
                module.x = fromLegacy(x);
                module.y = fromLegacy(y);
            }
        }
    }

    private static String optionKey(RuntimeModule module, ModuleOption option) {
        return module.id + ".option." + option.id;
    }

    private static float fromLegacy(float center) {
        return Math.max(0F, Math.min(1F, (center - LEGACY_EDGE) / (1F - 2F * LEGACY_EDGE)));
    }

    private static float number(Properties properties, String key, float fallback, float minimum, float maximum) {
        try {
            float value = Float.parseFloat(properties.getProperty(key));
            return Float.isFinite(value) ? Math.max(minimum, Math.min(maximum, value)) : fallback;
        } catch (NullPointerException | NumberFormatException missing) {
            return fallback;
        }
    }

    private static RuntimeModule hud(String id, String name, String description, String icon,
                                     boolean enabled, float x, float y) {
        return new RuntimeModule(id, name, description, icon, Category.HUD, true, enabled, x, y);
    }

    private static RuntimeModule combat(String id, String name, String description, String icon,
                                        boolean available, float x, float y) {
        return new RuntimeModule(id, name, description, icon, Category.COMBAT, available, false, x, y);
    }

    private static RuntimeModule visual(String id, String name, String description, String icon,
                                        boolean available, float x) {
        return new RuntimeModule(id, name, description, icon, Category.VISUAL, available, false, x, x);
    }

    private static RuntimeModule element(String id, String name, String description, String icon, float x, float y) {
        return new RuntimeModule(id, name, description, icon, Category.VISUAL, true, false, x, y);
    }

    private static RuntimeModule game(String id, String name, String description, String icon, boolean available) {
        return new RuntimeModule(id, name, description, icon, Category.GAME, available, false, -1F, -1F);
    }

    private static ModuleOption option(String id, String label, String hint, boolean enabled) {
        return new ModuleOption(id, label, hint, enabled);
    }
}
