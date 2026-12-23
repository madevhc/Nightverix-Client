package net.nightverix.runtime.ui;

import net.nightverix.runtime.GameNames;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Los datos de la partida que enseña la interfaz y los ajustes del juego que cambia. */
abstract class GameBridge {
    static final class Effect {
        final String name;
        final int amplifier;
        final int ticks;
        final boolean infinite;
        final boolean beneficial;
        final int color;

        Effect(String name, int amplifier, int ticks, boolean infinite, boolean beneficial, int color) {
            this.name = name;
            this.amplifier = amplifier;
            this.ticks = ticks;
            this.infinite = infinite;
            this.beneficial = beneficial;
            this.color = color;
        }
    }

    static final class Stack {
        static final Stack EMPTY = new Stack("", 0, 0, 0);

        final String name;
        final int count;
        final int damage;
        final int maximumDamage;

        Stack(String name, int count, int damage, int maximumDamage) {
            this.name = name;
            this.count = count;
            this.damage = damage;
            this.maximumDamage = maximumDamage;
        }

        boolean isEmpty() {
            return count == 0;
        }

        boolean isDamageable() {
            return maximumDamage > 0;
        }

        float durability() {
            return maximumDamage == 0 ? 1F : 1F - (float) damage / maximumDamage;
        }
    }

    static final int CHAT_VISIBLE_TICKS = 200;
    static final int CHAT_PADDING = 12;
    static final int CHAT_LINE_HEIGHT = 9;
    private static final long TICKS_PER_DAY = 24_000L;
    private static final long NIGHT_START = 13_000L;
    private static final long NIGHT_END = 23_000L;
    private static final int SAFE_SKY_LIGHT = 7;

    boolean worldLoaded;
    boolean screenOpen;
    boolean chatOpen;
    boolean interfaceHidden;
    boolean hudHidden;
    boolean debugOpen;
    double x;
    double y;
    double z;
    float yaw;
    float pitch;
    int blockLight;
    int skyLight;
    long dayTime;
    String dimension = "";
    String biome = "";
    boolean monstersCanSpawn;
    int ping;
    /** Zona de la pantalla que ocupa el chat, en píxeles de la interfaz de Minecraft. */
    float chatWidth;
    float chatHeight;
    int interfaceScale = 1;
    float attackStrength = 1F;
    boolean dead;
    int totems;
    Stack held = Stack.EMPTY;
    final Stack[] armor = {Stack.EMPTY, Stack.EMPTY, Stack.EMPTY, Stack.EMPTY};
    final List<Effect> effects = new ArrayList<>();
    /** Distancia del último mensaje del chat al borde inferior, en las mismas unidades. */
    int chatBottomMargin = 40;

    final GameNames names = GameNames.current();
    private final Map<String, Object> members = new HashMap<>();
    private final Set<String> reported = new HashSet<>();

    static GameBridge create() {
        return GameNames.current().isLegacy() ? new LegacyGameBridge() : new ModernGameBridge();
    }

    /** Se llama en cada fotograma. */
    abstract void readFrame();

    /** Se llama 20 veces por segundo. */
    abstract void readTick();

    abstract void readChat();

    /** Avisa al juego de que la interfaz va a quedarse con el teclado y el ratón. */
    abstract void releaseInput();

    abstract void captureInput();

    /** Si F3 está abierto ahora mismo, sin esperar al siguiente fotograma. */
    abstract boolean isDebugOpen();

    /** Cuántas barras de jefe va a dibujar el juego. */
    abstract int bossBars(Object overlay);

    /** Une la hora y un mensaje del chat en uno nuevo. */
    abstract Object prepend(String text, Object message) throws ReflectiveOperationException;

    /** Mueve y escala lo que dibuje el juego hasta la siguiente llamada a popTransform. */
    abstract boolean pushTransform(Object graphics, float x, float y, float scale);

    abstract void popTransform(Object graphics);

    /** Los códigos con § son los colores del propio Minecraft. */
    final Object stampTime(Object message) {
        LocalTime now = LocalTime.now();
        try {
            return prepend(String.format(Locale.ROOT, "§7[%02d:%02d]§r ", now.getHour(), now.getMinute()), message);
        } catch (Exception failure) {
            report("hora del chat", failure);
            return message;
        }
    }

    final int interfaceWidth() {
        return (Platform.CURRENT.width() + interfaceScale - 1) / interfaceScale;
    }

    abstract boolean remembersHitboxes();

    abstract void showHitboxes(boolean visible);

    abstract int particles();

    abstract void setParticles(int ordinal);

    final void updateLight(int newBlockLight, int newSkyLight) {
        blockLight = newBlockLight;
        skyLight = newSkyLight;
        long hour = dayTime % TICKS_PER_DAY;
        boolean night = hour >= NIGHT_START && hour <= NIGHT_END;
        monstersCanSpawn = blockLight == 0 && (night || skyLight <= SAFE_SKY_LIGHT);
    }

    final boolean isInstance(Object value, String typeName) throws ClassNotFoundException {
        return type(typeName).isInstance(value);
    }

    final Class<?> type(String key) throws ClassNotFoundException {
        return Class.forName(names.name(key), true, GameBridge.class.getClassLoader());
    }

    private Class<?> ownerOf(String member) throws ClassNotFoundException {
        return type(member.substring(0, member.indexOf('.')));
    }

    final Object field(Object target, String key) throws ReflectiveOperationException {
        Class<?> owner = target.getClass();
        String cacheKey = owner.getName() + '.' + key;
        Field field = (Field) members.get(cacheKey);
        if (field == null) {
            field = findField(ownerOf(key), names.name(key), false);
            members.put(cacheKey, field);
        }
        return field.get(target);
    }

    final void setField(Object target, String key, Object value) throws ReflectiveOperationException {
        findField(ownerOf(key), names.name(key), false).set(target, value);
    }

    final void setStaticField(String key, Object value) throws ReflectiveOperationException {
        findField(ownerOf(key), names.name(key), true).set(null, value);
    }

    final Object staticField(String key) throws ReflectiveOperationException {
        return findField(ownerOf(key), names.name(key), true).get(null);
    }

    final Object call(Object target, String key, Object... arguments) throws ReflectiveOperationException {
        return method(target.getClass(), key, false, arguments).invoke(target, arguments);
    }

    final Object callStatic(String key, Object... arguments) throws ReflectiveOperationException {
        return method(ownerOf(key), key, true, arguments).invoke(null, arguments);
    }

    final Object create(String key, String text) throws ReflectiveOperationException {
        return type(key).getConstructor(String.class).newInstance(text);
    }

    private Method method(Class<?> owner, String key, boolean isStatic, Object[] arguments)
            throws NoSuchMethodException {
        StringBuilder cacheKey = new StringBuilder(owner.getName()).append('#').append(key);
        for (Object argument : arguments) cacheKey.append(',').append(argument.getClass().getName());
        Method method = (Method) members.get(cacheKey.toString());
        if (method == null) {
            method = findMethod(owner, names.name(key), isStatic, arguments);
            members.put(cacheKey.toString(), method);
        }
        return method;
    }

    private static Field findField(Class<?> owner, String name, boolean isStatic) throws NoSuchFieldException {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getName().equals(name) && Modifier.isStatic(field.getModifiers()) == isStatic) {
                    field.setAccessible(true);
                    return field;
                }
            }
        }
        throw new NoSuchFieldException(owner.getName() + '.' + name);
    }

    private static Method findMethod(Class<?> owner, String name, boolean isStatic, Object[] arguments)
            throws NoSuchMethodException {
        Deque<Class<?>> pending = new ArrayDeque<>();
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) pending.add(type);
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) pending.addAll(Arrays.asList(type.getInterfaces()));
        while (!pending.isEmpty()) {
            Class<?> type = pending.poll();
            for (Method method : type.getDeclaredMethods()) {
                if (method.getName().equals(name) && !method.isBridge()
                        && Modifier.isStatic(method.getModifiers()) == isStatic && accepts(method, arguments)) {
                    method.setAccessible(true);
                    return method;
                }
            }
            if (type.isInterface()) pending.addAll(Arrays.asList(type.getInterfaces()));
        }
        throw new NoSuchMethodException(owner.getName() + '.' + name);
    }

    private static boolean accepts(Method method, Object[] arguments) {
        Class<?>[] parameters = method.getParameterTypes();
        if (parameters.length != arguments.length) return false;
        for (int index = 0; index < parameters.length; index++) {
            if (!wrap(parameters[index]).isInstance(arguments[index])) return false;
        }
        return true;
    }

    private static Class<?> wrap(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == float.class) return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == double.class) return Double.class;
        if (type == long.class) return Long.class;
        return type;
    }

    final void read(String topic, Reading reading) {
        try {
            reading.run();
        } catch (Exception failure) {
            report(topic, failure);
        }
    }

    final void report(String topic, Exception failure) {
        if (reported.add(topic)) {
            System.err.println("[nightverix-runtime] dato no disponible (" + topic + "): " + failure);
        }
    }

    @FunctionalInterface
    interface Reading {
        void run() throws ReflectiveOperationException;
    }
}
