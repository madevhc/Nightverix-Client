package net.nightverix.runtime.ui;

import org.lwjgl.opengl.GL11;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Minecraft 1.12.2, 1.8.9 y 1.7.10. */
final class LegacyGameBridge extends GameBridge {
    private static final int ARMOR_PIECES = 4;
    private static final int MINIMUM_WIDTH = 320;
    private static final int MINIMUM_HEIGHT = 240;
    private static final int OLD_CHAT_BOTTOM_MARGIN = 28;
    /** La 1.7.10 guarda la altura de los ojos y no la de los pies. */
    private static final double EYE_HEIGHT = 1.62D;

    private final boolean usesBlockPositions = names.has("Entity.getPosition");
    private Object minecraft;
    private Object[] lightLayers;

    LegacyGameBridge() {
        if (!names.has("ItemStack.isEmpty")) chatBottomMargin = OLD_CHAT_BOTTOM_MARGIN;
    }

    @Override
    void readFrame() {
        try {
            Object game = minecraft();
            Object screen = field(game, "Minecraft.currentScreen");
            screenOpen = screen != null;
            chatOpen = screen != null && isInstance(screen, "GuiChat");
            worldLoaded = field(game, "Minecraft.theWorld") != null && field(game, "Minecraft.thePlayer") != null;
            Object settings = settings();
            hudHidden = (boolean) field(settings, "GameSettings.hideGUI");
            debugOpen = (boolean) field(settings, "GameSettings.showDebugInfo");
            interfaceHidden = hudHidden || debugOpen;
        } catch (Exception failure) {
            report("estado", failure);
            worldLoaded = false;
        }
    }

    @Override
    boolean isDebugOpen() {
        try {
            return (boolean) field(settings(), "GameSettings.showDebugInfo");
        } catch (Exception failure) {
            report("pantalla F3", failure);
            return false;
        }
    }

    /** Antes de la 1.9 solo podía haber una barra a la vez. */
    @Override
    int bossBars(Object overlay) {
        try {
            if (names.has("GuiBossOverlay.mapBossInfos")) return ((Map<?, ?>) field(overlay, "GuiBossOverlay.mapBossInfos")).size();
            boolean shown = staticField("BossStatus.bossName") != null && (int) staticField("BossStatus.statusBarTime") > 0;
            return shown ? 1 : 0;
        } catch (Exception failure) {
            report("barra de jefe", failure);
            return 0;
        }
    }

    @Override
    Object prepend(String text, Object message) throws ReflectiveOperationException {
        return call(create("ChatComponentText", text), "IChatComponent.appendSibling", message);
    }

    @Override
    boolean pushTransform(Object graphics, float x, float y, float scale) {
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0F);
        GL11.glScalef(scale, scale, 1F);
        return true;
    }

    @Override
    void popTransform(Object graphics) {
        GL11.glPopMatrix();
    }

    @Override
    void readTick() {
        if (!worldLoaded) return;
        Object player;
        Object world;
        try {
            player = field(minecraft(), "Minecraft.thePlayer");
            world = field(minecraft(), "Minecraft.theWorld");
        } catch (Exception failure) {
            report("jugador", failure);
            return;
        }
        read("posición", () -> {
            x = (double) field(player, "Entity.posX");
            y = (double) field(player, "Entity.posY") - (usesBlockPositions ? 0D : EYE_HEIGHT);
            z = (double) field(player, "Entity.posZ");
            yaw = (float) field(player, "Entity.rotationYaw");
            pitch = (float) field(player, "Entity.rotationPitch");
            dead = (float) call(player, "EntityLivingBase.getHealth") <= 0F;
            dayTime = (long) call(world, "World.getWorldTime");
            dimension = dimensionName((int) field(player, "Entity.dimension"));
        });
        if (names.has("EntityPlayer.getCooledAttackStrength")) {
            read("enfriamiento", () -> attackStrength = (float) call(player, "EntityPlayer.getCooledAttackStrength", 0F));
        }
        read("bioma", () -> readSurroundings(player, world));
        read("ping", () -> ping = readPing(player));
        read("inventario", () -> readInventory(player));
        read("efectos", () -> readEffects(player));
    }

    @Override
    void readChat() {
        chatWidth = 0F;
        chatHeight = 0F;
        read("chat", () -> {
            interfaceScale = readInterfaceScale();
            Object gui = field(minecraft(), "Minecraft.ingameGUI");
            Object chat = call(gui, "GuiIngame.getChatGUI");
            List<?> lines = (List<?>) field(chat, "GuiNewChat.drawnChatLines");
            int limit = Math.min(lines.size(), (int) call(chat, "GuiNewChat.getLineCount"));
            int now = (int) call(gui, "GuiIngame.getUpdateCounter");
            int visible = 0;
            while (visible < limit && (chatOpen
                    || now - (int) call(lines.get(visible), "ChatLine.getUpdatedCounter") < CHAT_VISIBLE_TICKS)) visible++;
            if (visible == 0) return;
            float scale = (float) call(chat, "GuiNewChat.getChatScale");
            chatWidth = (int) call(chat, "GuiNewChat.getChatWidth") + CHAT_PADDING * scale;
            chatHeight = visible * CHAT_LINE_HEIGHT * scale;
        });
    }

    @Override
    void releaseInput() {
        read("ratón", () -> call(minecraft(), "Minecraft.setIngameNotInFocus"));
    }

    @Override
    void captureInput() {
        read("ratón", () -> call(minecraft(), "Minecraft.setIngameFocus"));
    }

    @Override
    boolean remembersHitboxes() {
        return false;
    }

    @Override
    void showHitboxes(boolean visible) {
        read("hitboxes", () -> {
            if (names.has("RenderManager.setDebugBoundingBox")) {
                call(call(minecraft(), "Minecraft.getRenderManager"), "RenderManager.setDebugBoundingBox", visible);
            } else {
                setStaticField("RenderManager.debugBoundingBox", visible);
            }
        });
    }

    @Override
    int particles() {
        try {
            return (int) field(settings(), "GameSettings.particleSetting");
        } catch (Exception failure) {
            report("partículas", failure);
            return 0;
        }
    }

    @Override
    void setParticles(int ordinal) {
        read("partículas", () -> setField(settings(), "GameSettings.particleSetting", ordinal));
    }

    private Object minecraft() throws ReflectiveOperationException {
        if (minecraft == null) minecraft = callStatic("Minecraft.getMinecraft");
        return minecraft;
    }

    private Object settings() throws ReflectiveOperationException {
        return field(minecraft(), "Minecraft.gameSettings");
    }

    private static String dimensionName(int id) {
        switch (id) {
            case 0: return "overworld";
            case -1: return "the_nether";
            case 1: return "the_end";
            default: return "dimensión " + id;
        }
    }

    private void readSurroundings(Object player, Object world) throws ReflectiveOperationException {
        Object[] layers = lightLayers();
        int skyLight;
        int blockLight;
        Object found;
        if (usesBlockPositions) {
            Object position = call(player, "Entity.getPosition");
            found = call(world, "World.getBiome", position);
            skyLight = (int) call(world, "World.getLightFor", layers[0], position);
            blockLight = (int) call(world, "World.getLightFor", layers[1], position);
        } else {
            int blockX = (int) Math.floor(x);
            int blockY = (int) Math.floor(y);
            int blockZ = (int) Math.floor(z);
            found = call(world, "World.getBiomeGenForCoords", blockX, blockZ);
            skyLight = (int) call(world, "World.getSavedLightValue", layers[0], blockX, blockY, blockZ);
            blockLight = (int) call(world, "World.getSavedLightValue", layers[1], blockX, blockY, blockZ);
        }
        biome = (String) (names.has("Biome.getBiomeName") ? call(found, "Biome.getBiomeName") : field(found, "Biome.biomeName"));
        updateLight(blockLight, skyLight);
    }

    private Object[] lightLayers() throws ReflectiveOperationException {
        if (lightLayers == null) lightLayers = type("EnumSkyBlock").getEnumConstants();
        return lightLayers;
    }

    private int readPing(Object player) throws ReflectiveOperationException {
        Object connection = call(minecraft(), "Minecraft.getNetHandler");
        if (connection == null) return 0;
        if (names.has("NetHandlerPlayClient.getPlayerInfo")) {
            Object info = call(connection, "NetHandlerPlayClient.getPlayerInfo", (UUID) call(player, "Entity.getUniqueID"));
            return info == null ? 0 : (int) call(info, "NetworkPlayerInfo.getResponseTime");
        }
        Object info = ((Map<?, ?>) field(connection, "NetHandlerPlayClient.playerInfoMap"))
                .get(call(player, "Entity.getCommandSenderName"));
        return info == null ? 0 : (int) field(info, "NetworkPlayerInfo.responseTime");
    }

    private void readInventory(Object player) throws ReflectiveOperationException {
        held = stack(call(player, "EntityLivingBase.getHeldItem"));
        Object inventory = field(player, "EntityPlayer.inventory");
        for (int index = 0; index < ARMOR_PIECES; index++) {
            armor[index] = stack(call(inventory, "InventoryPlayer.armorItemInSlot", ARMOR_PIECES - 1 - index));
        }
        if (!names.has("Items.TOTEM_OF_UNDYING")) return;
        Object totem = staticField("Items.TOTEM_OF_UNDYING");
        int size = (int) call(inventory, "InventoryPlayer.getSizeInventory");
        int count = 0;
        for (int slot = 0; slot < size; slot++) {
            Object item = call(inventory, "InventoryPlayer.getStackInSlot", slot);
            if (!isEmpty(item) && call(item, "ItemStack.getItem") == totem) count += count(item);
        }
        totems = count;
    }

    private void readEffects(Object player) throws ReflectiveOperationException {
        effects.clear();
        for (Object instance : (Collection<?>) call(player, "EntityLivingBase.getActivePotionEffects")) {
            Object potion = names.has("PotionEffect.getPotion")
                    ? call(instance, "PotionEffect.getPotion")
                    : ((Object[]) staticField("Potion.potionTypes"))[(int) call(instance, "PotionEffect.getPotionID")];
            effects.add(new Effect(
                    translate((String) call(instance, "PotionEffect.getEffectName")),
                    (int) call(instance, "PotionEffect.getAmplifier"),
                    (int) call(instance, "PotionEffect.getDuration"),
                    false,
                    !(boolean) call(potion, "Potion.isBadEffect"),
                    (int) call(potion, "Potion.getLiquidColor")));
        }
    }

    private String translate(String key) throws ReflectiveOperationException {
        return (String) callStatic("I18n.format", key, new Object[0]);
    }

    private Stack stack(Object item) throws ReflectiveOperationException {
        if (isEmpty(item)) return Stack.EMPTY;
        boolean damageable = (boolean) call(item, "ItemStack.isItemStackDamageable");
        return new Stack((String) call(item, "ItemStack.getDisplayName"), count(item),
                damageable ? (int) call(item, "ItemStack.getItemDamage") : 0,
                damageable ? (int) call(item, "ItemStack.getMaxDamage") : 0);
    }

    private boolean isEmpty(Object item) throws ReflectiveOperationException {
        return item == null || names.has("ItemStack.isEmpty") && (boolean) call(item, "ItemStack.isEmpty");
    }

    private int count(Object item) throws ReflectiveOperationException {
        return (int) (names.has("ItemStack.getCount") ? call(item, "ItemStack.getCount") : field(item, "ItemStack.stackSize"));
    }

    /** El mismo cálculo que hace el juego para el tamaño de su interfaz. */
    private int readInterfaceScale() throws ReflectiveOperationException {
        int limit = (int) field(settings(), "GameSettings.guiScale");
        if (limit == 0) limit = Integer.MAX_VALUE;
        int width = Platform.CURRENT.width();
        int height = Platform.CURRENT.height();
        int scale = 1;
        while (scale < limit && width / (scale + 1) >= MINIMUM_WIDTH && height / (scale + 1) >= MINIMUM_HEIGHT) scale++;
        boolean unicode = (boolean) call(minecraft(), "Minecraft.isUnicode");
        return unicode && scale % 2 != 0 && scale != 1 ? scale - 1 : scale;
    }
}
