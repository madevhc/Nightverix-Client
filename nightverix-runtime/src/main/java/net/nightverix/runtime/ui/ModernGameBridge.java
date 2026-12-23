package net.nightverix.runtime.ui;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Minecraft 1.16.5 y posteriores. */
final class ModernGameBridge extends GameBridge {
    private static final String[] ARMOR_SLOTS = {
            "EquipmentSlot.HEAD", "EquipmentSlot.CHEST", "EquipmentSlot.LEGS", "EquipmentSlot.FEET"};

    private final Map<String, String> translations = new HashMap<>();
    private final Map<String, Object> lightLayers = new HashMap<>();
    private Object minecraft;
    private Object totemItem;
    private Object[] armorSlots;

    @Override
    void readFrame() {
        try {
            Object game = minecraft();
            Object screen = field(game, "Minecraft.screen");
            screenOpen = screen != null;
            chatOpen = screen != null && isInstance(screen, "ChatScreen");
            worldLoaded = field(game, "Minecraft.level") != null && field(game, "Minecraft.player") != null;
            hudHidden = (boolean) field(field(game, "Minecraft.options"), "Options.hideGui");
        } catch (Exception failure) {
            report("estado", failure);
            worldLoaded = false;
        }
        debugOpen = isDebugOpen();
        interfaceHidden = hudHidden || debugOpen;
    }

    @Override
    boolean isDebugOpen() {
        try {
            return debugScreenOpen();
        } catch (Exception failure) {
            report("pantalla F3", failure);
            return false;
        }
    }

    @Override
    int bossBars(Object overlay) {
        try {
            return ((Map<?, ?>) field(overlay, "BossHealthOverlay.events")).size();
        } catch (Exception failure) {
            report("barra de jefe", failure);
            return 0;
        }
    }

    @Override
    Object prepend(String text, Object message) throws ReflectiveOperationException {
        Object prefix = names.has("Component.literal") ? callStatic("Component.literal", text) : create("TextComponent", text);
        return call(prefix, "MutableComponent.append", message);
    }

    /** Hasta la 1.21.5 el juego usa su PoseStack; después, una matriz de la biblioteca JOML. */
    @Override
    boolean pushTransform(Object graphics, float x, float y, float scale) {
        try {
            Object pose = pose(graphics);
            if (isJomlMatrix(pose)) {
                pose.getClass().getMethod("pushMatrix").invoke(pose);
                pose.getClass().getMethod("translate", float.class, float.class).invoke(pose, x, y);
                pose.getClass().getMethod("scale", float.class, float.class).invoke(pose, scale, scale);
            } else {
                call(pose, "PoseStack.pushPose");
                call(pose, "PoseStack.translate", (double) x, (double) y, 0D);
                call(pose, "PoseStack.scale", scale, scale, 1F);
            }
            return true;
        } catch (Exception failure) {
            report("posición de un elemento", failure);
            return false;
        }
    }

    @Override
    void popTransform(Object graphics) {
        read("posición de un elemento", () -> {
            Object pose = pose(graphics);
            if (isJomlMatrix(pose)) pose.getClass().getMethod("popMatrix").invoke(pose);
            else call(pose, "PoseStack.popPose");
        });
    }

    private Object pose(Object graphics) throws ReflectiveOperationException {
        return names.has("GuiGraphics.pose") ? call(graphics, "GuiGraphics.pose") : graphics;
    }

    private static boolean isJomlMatrix(Object pose) {
        return pose.getClass().getName().startsWith("org.joml.");
    }

    private boolean debugScreenOpen() throws ReflectiveOperationException {
        if (names.has("Minecraft.debugEntries")) {
            return (boolean) call(field(minecraft(), "Minecraft.debugEntries"), "DebugEntryList.isOverlayVisible");
        }
        if (names.has("Options.renderDebug")) {
            return (boolean) field(field(minecraft(), "Minecraft.options"), "Options.renderDebug");
        }
        return (boolean) call(call(minecraft(), "Minecraft.getDebugOverlay"), "DebugOverlay.showDebugScreen");
    }

    @Override
    void readTick() {
        if (!worldLoaded) return;
        Object player;
        Object level;
        try {
            player = field(minecraft(), "Minecraft.player");
            level = field(minecraft(), "Minecraft.level");
        } catch (Exception failure) {
            report("jugador", failure);
            return;
        }
        read("posición", () -> {
            x = (double) call(player, "Entity.getX");
            y = (double) call(player, "Entity.getY");
            z = (double) call(player, "Entity.getZ");
            yaw = (float) read(player, "Entity.getYRot", "Entity.yRot");
            pitch = (float) read(player, "Entity.getXRot", "Entity.xRot");
            dead = (boolean) call(player, "LivingEntity.isDeadOrDying");
            attackStrength = (float) call(player, "Player.getAttackStrengthScale", 0F);
            dayTime = (long) call(level, "Level.getDayTime");
        });
        read("dimensión", () -> dimension = path(call(level, "Level.dimension")));
        read("bioma", () -> {
            Object position = call(player, "Entity.blockPosition");
            Object key = biomeKey(level, position);
            biome = key == null ? "" : translate("biome", key);
            updateLight((int) call(level, "BlockAndTintGetter.getBrightness", lightLayer("LightLayer.BLOCK"), position),
                    (int) call(level, "BlockAndTintGetter.getBrightness", lightLayer("LightLayer.SKY"), position));
        });
        read("ping", () -> {
            Object connection = call(minecraft(), "Minecraft.getConnection");
            Object info = connection == null ? null : call(connection, "ClientPacketListener.getPlayerInfo",
                    (UUID) call(player, "UniquelyIdentifyable.getUUID"));
            ping = info == null ? 0 : (int) call(info, "PlayerInfo.getLatency");
        });
        read("inventario", () -> {
            held = stack(call(player, "LivingEntity.getMainHandItem"));
            for (int index = 0; index < armor.length; index++) {
                armor[index] = stack(call(player, "LivingEntity.getItemBySlot", armorSlots()[index]));
            }
            Object inventory = read(player, "Player.getInventory", "Player.inventory");
            int size = (int) call(inventory, "Container.getContainerSize");
            int count = 0;
            for (int slot = 0; slot < size; slot++) {
                Object item = call(inventory, "Container.getItem", slot);
                if (!(boolean) call(item, "ItemStack.isEmpty") && call(item, "ItemStack.getItem") == totemItem()) {
                    count += (int) call(item, "ItemStack.getCount");
                }
            }
            totems = count;
        });
        read("efectos", () -> {
            effects.clear();
            for (Object instance : (Collection<?>) call(player, "LivingEntity.getActiveEffects")) {
                Object effect = value(call(instance, "MobEffectInstance.getEffect"));
                effects.add(new Effect(
                        string(call(effect, "MobEffect.getDisplayName")),
                        (int) call(instance, "MobEffectInstance.getAmplifier"),
                        (int) call(instance, "MobEffectInstance.getDuration"),
                        names.has("MobEffectInstance.isInfiniteDuration")
                                && (boolean) call(instance, "MobEffectInstance.isInfiniteDuration"),
                        (boolean) call(effect, "MobEffect.isBeneficial"),
                        (int) call(effect, "MobEffect.getColor")));
            }
        });
    }

    @Override
    void readChat() {
        chatWidth = 0F;
        chatHeight = 0F;
        read("chat", () -> {
            interfaceScale = Math.max(1,
                    ((Number) call(call(minecraft(), "Minecraft.getWindow"), "Window.getGuiScale")).intValue());
            Object gui = field(minecraft(), "Minecraft.gui");
            Object chat = call(gui, "Gui.getChat");
            if ((boolean) call(chat, "ChatComponent.isChatHidden")) return;
            List<?> lines = (List<?>) field(chat, "ChatComponent.trimmedMessages");
            int limit = Math.min(lines.size(), (int) call(chat, "ChatComponent.getLinesPerPage"));
            int visible = 0;
            int now = (int) call(gui, "Gui.getGuiTicks");
            while (visible < limit && (chatOpen
                    || now - (int) call(lines.get(visible), "ChatLine.addedTime") < CHAT_VISIBLE_TICKS)) visible++;
            if (visible == 0) return;
            float scale = (float) (double) call(chat, "ChatComponent.getScale");
            chatWidth = (int) call(chat, "ChatComponent.getWidth") + CHAT_PADDING * scale;
            chatHeight = visible * chatLineHeight(chat) * scale;
        });
    }

    private int chatLineHeight(Object chat) throws ReflectiveOperationException {
        if (!names.has("ChatComponent.getLineHeight")) return CHAT_LINE_HEIGHT;
        return (int) call(chat, "ChatComponent.getLineHeight");
    }

    @Override
    void releaseInput() {
    }

    @Override
    void captureInput() {
        read("ratón", () -> call(field(minecraft(), "Minecraft.mouseHandler"), "MouseHandler.setIgnoreFirstMove"));
    }

    /** Desde la 1.21.9 el propio juego guarda si las hitboxes están activadas. */
    @Override
    boolean remembersHitboxes() {
        return names.has("DebugEntries.ENTITY_HITBOXES");
    }

    @Override
    void showHitboxes(boolean visible) {
        if (!remembersHitboxes()) {
            read("hitboxes", () -> call(call(minecraft(), "Minecraft.getEntityRenderDispatcher"),
                    "EntityRenderDispatcher.setRenderHitBoxes", visible));
            return;
        }
        read("hitboxes", () -> call(
                field(minecraft(), "Minecraft.debugEntries"), "DebugEntryList.setStatus",
                staticField("DebugEntries.ENTITY_HITBOXES"),
                staticField(visible ? "DebugStatus.ALWAYS_ON" : "DebugStatus.NEVER")));
    }

    @Override
    int particles() {
        try {
            return particleSetting().ordinal();
        } catch (Exception failure) {
            report("partículas", failure);
            return 0;
        }
    }

    @Override
    void setParticles(int ordinal) {
        read("partículas", () -> {
            Object choice = particleSetting().getDeclaringClass().getEnumConstants()[ordinal];
            if (names.has("Options.particles")) {
                call(particleOption(), "OptionInstance.set", choice);
            } else {
                setField(field(minecraft(), "Minecraft.options"), "Options.particlesValue", choice);
            }
        });
    }

    private Object minecraft() throws ReflectiveOperationException {
        if (minecraft == null) minecraft = callStatic("Minecraft.getInstance");
        return minecraft;
    }

    /** Algunos datos eran campos públicos antes de tener su propio método. */
    private Object read(Object target, String method, String field) throws ReflectiveOperationException {
        return names.has(method) ? call(target, method) : field(target, field);
    }

    private Object particleOption() throws ReflectiveOperationException {
        return call(field(minecraft(), "Minecraft.options"), "Options.particles");
    }

    private Enum<?> particleSetting() throws ReflectiveOperationException {
        if (names.has("Options.particles")) return (Enum<?>) call(particleOption(), "OptionInstance.get");
        return (Enum<?>) field(field(minecraft(), "Minecraft.options"), "Options.particlesValue");
    }

    private Object biomeKey(Object level, Object position) throws ReflectiveOperationException {
        Object found = names.has("LevelReader.getBiomeName")
                ? call(level, "LevelReader.getBiomeName", position)
                : call(call(level, "LevelReader.getBiome", position), "Holder.unwrapKey");
        return ((Optional<?>) found).orElse(null);
    }

    /** Desde la 1.20.5 los efectos llegan envueltos en un Holder. */
    private Object value(Object effect) throws ReflectiveOperationException {
        return names.has("Holder") && isInstance(effect, "Holder") ? call(effect, "Holder.value") : effect;
    }

    private Object totemItem() throws ReflectiveOperationException {
        if (totemItem == null) totemItem = staticField("Items.TOTEM_OF_UNDYING");
        return totemItem;
    }

    private Object lightLayer(String name) throws ReflectiveOperationException {
        Object layer = lightLayers.get(name);
        if (layer == null) {
            layer = staticField(name);
            lightLayers.put(name, layer);
        }
        return layer;
    }

    private Object[] armorSlots() throws ReflectiveOperationException {
        if (armorSlots == null) {
            armorSlots = new Object[ARMOR_SLOTS.length];
            for (int index = 0; index < ARMOR_SLOTS.length; index++) {
                armorSlots[index] = staticField(ARMOR_SLOTS[index]);
            }
        }
        return armorSlots;
    }

    private Stack stack(Object item) throws ReflectiveOperationException {
        if (item == null || (boolean) call(item, "ItemStack.isEmpty")) return Stack.EMPTY;
        boolean damageable = (boolean) call(item, "ItemStack.isDamageableItem");
        return new Stack(string(call(item, "ItemStack.getHoverName")), (int) call(item, "ItemStack.getCount"),
                damageable ? (int) call(item, "ItemStack.getDamageValue") : 0,
                damageable ? (int) call(item, "ItemStack.getMaxDamage") : 0);
    }

    private String path(Object resourceKey) throws ReflectiveOperationException {
        return (String) call(call(resourceKey, "ResourceKey.identifier"), "Identifier.getPath");
    }

    private String translate(String prefix, Object resourceKey) throws ReflectiveOperationException {
        Object identifier = call(resourceKey, "ResourceKey.identifier");
        String key = prefix + '.' + call(identifier, "Identifier.getNamespace") + '.' + call(identifier, "Identifier.getPath");
        String cached = translations.get(key);
        if (cached == null) {
            cached = string(translatable(key));
            translations.put(key, cached);
        }
        return cached;
    }

    private Object translatable(String key) throws ReflectiveOperationException {
        if (names.has("Component.translatable")) return callStatic("Component.translatable", key);
        return type("TranslatableComponent").getConstructor(String.class).newInstance(key);
    }

    private String string(Object component) throws ReflectiveOperationException {
        return (String) call(component, "Component.getString");
    }
}
