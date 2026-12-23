package net.nightverix.runtime.ui;

import net.nightverix.runtime.GameNames;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lo que enseña F3 con el módulo «F3 personalizado»: solo los datos elegidos. */
final class DebugPanel {
    private static final long MEGABYTE = 1_048_576L;
    private static final long TICKS_PER_DAY = 24_000L;
    private static final long TICKS_PER_HOUR = 1_000L;
    private static final int DAWN_HOUR = 6;
    private static final int CHUNK_SIZE = 16;
    private static final int MAXIMUM_GRAPHICS_LENGTH = 48;
    private static final String[] DIRECTIONS = {"sur (+Z)", "oeste (−X)", "norte (−Z)", "este (+X)"};
    private static final float TEXT_SIZE = 12.5F;
    private static final float ROW = 19F;
    private static final float PADDING = 11F;

    private static final class Line {
        final String label;
        final String value;

        Line(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    private final List<Line> lines = new ArrayList<>();
    private String graphicsCard;
    private float labelWidth;
    private float width;

    void update(GameBridge game, FrameMeter meter, UiCanvas canvas) {
        lines.clear();
        int blockX = (int) Math.floor(game.x);
        int blockY = (int) Math.floor(game.y);
        int blockZ = (int) Math.floor(game.z);
        add("fps", "FPS", Integer.toString(meter.fps));
        add("position", "Posición", String.format(Locale.ROOT, "%.3f  %.3f  %.3f", game.x, game.y, game.z));
        add("block", "Bloque", blockX + "  " + blockY + "  " + blockZ);
        add("block", "Chunk", Math.floorDiv(blockX, CHUNK_SIZE) + "  " + Math.floorDiv(blockZ, CHUNK_SIZE)
                + "  (dentro: " + Math.floorMod(blockX, CHUNK_SIZE) + "  " + Math.floorMod(blockZ, CHUNK_SIZE) + ")");
        add("facing", "Dirección", facing(game));
        add("biome", "Bioma", game.biome.isEmpty() ? "—" : game.biome);
        add("dimension", "Dimensión", HudWidgets.dimensionName(game.dimension));
        add("light", "Luz", "bloque " + game.blockLight + " · cielo " + game.skyLight);
        add("time", "Tiempo", "día " + (game.dayTime / TICKS_PER_DAY + 1L) + " · " + clock(game.dayTime));
        add("ping", "Ping", game.ping + " ms");
        add("memory", "Memoria", memory());
        add("graphics", "Gráfica", graphicsCard());
        add("graphics", "Pantalla", Platform.CURRENT.width() + " × " + Platform.CURRENT.height());
        add("version", "Versión", GameNames.current().version + " · " + GameNames.current().loader.title
                + " · Java " + System.getProperty("java.version"));

        labelWidth = 0F;
        float valueWidth = 0F;
        for (Line line : lines) {
            labelWidth = Math.max(labelWidth, canvas.textWidth(line.label, TEXT_SIZE, UiAtlas.MEDIUM));
            valueWidth = Math.max(valueWidth, canvas.textWidth(line.value, TEXT_SIZE, UiAtlas.BOLD));
        }
        width = 2F * PADDING + labelWidth + 14F + valueWidth;
    }

    void draw(UiCanvas canvas) {
        if (lines.isEmpty()) return;
        float height = lines.size() * ROW + 12F;
        canvas.fill(0F, 0F, width, height, HudWidget.RADIUS, Theme.CHIP);
        canvas.border(0F, 0F, width, height, HudWidget.RADIUS, 1F, Theme.LINE);
        float center = 6F + ROW * .5F;
        for (Line line : lines) {
            canvas.text(line.label, PADDING, center, TEXT_SIZE, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
            canvas.text(line.value, PADDING + labelWidth + 14F, center, TEXT_SIZE, UiAtlas.BOLD, Theme.WHITE);
            center += ROW;
        }
    }

    private void add(String option, String label, String value) {
        if (RuntimeModuleRegistry.get("f3").option(option)) lines.add(new Line(label, value));
    }

    private static String facing(GameBridge game) {
        float yaw = (game.yaw % 360F + 360F) % 360F;
        String direction = DIRECTIONS[Math.round(yaw / 90F) % DIRECTIONS.length];
        return direction + String.format(Locale.ROOT, " · %.1f / %.1f", yaw > 180F ? yaw - 360F : yaw, game.pitch);
    }

    /** El día de Minecraft empieza a las seis de la mañana. */
    private static String clock(long dayTime) {
        long time = dayTime % TICKS_PER_DAY;
        long hour = (time / TICKS_PER_HOUR + DAWN_HOUR) % 24L;
        long minute = time % TICKS_PER_HOUR * 60L / TICKS_PER_HOUR;
        return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
    }

    private static String memory() {
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) / MEGABYTE;
        return used + " de " + runtime.maxMemory() / MEGABYTE + " MB";
    }

    private String graphicsCard() {
        if (graphicsCard == null) {
            String name = String.valueOf(GL11.glGetString(GL11.GL_RENDERER));
            graphicsCard = name.length() > MAXIMUM_GRAPHICS_LENGTH ? name.substring(0, MAXIMUM_GRAPHICS_LENGTH) + "…" : name;
        }
        return graphicsCard;
    }
}
