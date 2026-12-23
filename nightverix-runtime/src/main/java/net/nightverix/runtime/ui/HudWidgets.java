package net.nightverix.runtime.ui;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class HudWidgets {
    private static final long MEGABYTE = 1_048_576L;
    private static final long TICKS_PER_DAY = 24_000L;
    private static final float LOW_DURABILITY = .1F;
    private static final String[] DIRECTIONS = {"S", "SO", "O", "NO", "N", "NE", "E", "SE"};

    private HudWidgets() {
    }

    static Map<String, HudWidget> create() {
        Map<String, HudWidget> widgets = new HashMap<>();
        widgets.put("scoreboard", new GameElement.Scoreboard());
        widgets.put("bossbar", new GameElement.BossBar());
        widgets.put("branding", new Branding());
        widgets.put("coords", new Coordinates());
        widgets.put("memory", new Memory());
        widgets.put("cooldown", new Cooldown());
        widgets.put("armor", new Armor());
        widgets.put("potions", new Potions());
        widgets.put("keystrokes", new Keystrokes());
        widgets.put("held_item", new HeldItem());
        widgets.put("fps_graph", new Graph("FPS", 60F));
        widgets.put("ping_graph", new Graph("Ping", 80F));
        widgets.put("fps", new HudWidget.Chip("gauge", (chip, game, meter, preview) -> {
            chip.value = Integer.toString(meter.fps);
            chip.unit = "FPS";
        }));
        widgets.put("dimension", new HudWidget.Chip("globe", (chip, game, meter, preview) ->
                chip.value = dimensionName(game.dimension)));
        widgets.put("biome", new HudWidget.Chip("trees", (chip, game, meter, preview) ->
                chip.value = game.biome.isEmpty() ? "—" : game.biome));
        widgets.put("ping", new HudWidget.Chip("wifi", (chip, game, meter, preview) -> {
            chip.value = Integer.toString(game.ping);
            chip.unit = "ms";
            chip.color = game.ping < 80 ? Theme.GOOD : game.ping < 180 ? Theme.WARNING : Theme.DANGER;
        }));
        widgets.put("cps", new HudWidget.Chip("mouse-pointer-click", (chip, game, meter, preview) -> {
            chip.value = meter.clicksPerSecond(Keys.MOUSE_LEFT) + " · "
                    + meter.clicksPerSecond(Keys.MOUSE_RIGHT);
            chip.unit = "CPS";
        }));
        widgets.put("day_counter", new HudWidget.Chip("calendar-days", (chip, game, meter, preview) -> {
            chip.value = Long.toString(game.dayTime / TICKS_PER_DAY + 1L);
            chip.unit = "días";
            if (chip.value.equals("1")) chip.unit = "día";
        }));
        widgets.put("clock", new HudWidget.Chip("clock", (chip, game, meter, preview) -> {
            LocalTime now = LocalTime.now();
            chip.value = twoDigits(now.getHour()) + ':' + twoDigits(now.getMinute());
        }));
        widgets.put("playtime", new HudWidget.Chip("timer", (chip, game, meter, preview) ->
                chip.value = duration(meter.sessionSeconds())));
        widgets.put("totems", new HudWidget.Chip("heart-pulse", (chip, game, meter, preview) -> {
            chip.value = Integer.toString(game.totems);
            chip.unit = game.totems == 1 ? "tótem" : "tótems";
            chip.color = game.totems == 0 ? Theme.DANGER : Theme.GOOD;
        }));
        widgets.put("light_warning", new HudWidget.Chip("triangle-alert", (chip, game, meter, preview) -> {
            chip.visible = preview || game.monstersCanSpawn;
            chip.value = "Sin luz";
            chip.unit = "pueden aparecer monstruos";
            chip.color = Theme.WARNING;
        }));
        widgets.put("durability", new HudWidget.Chip("hammer", (chip, game, meter, preview) -> {
            boolean low = game.held.isDamageable() && game.held.durability() <= LOW_DURABILITY;
            chip.visible = preview || low;
            chip.value = low ? (game.held.maximumDamage - game.held.damage) + " usos" : "12 usos";
            chip.unit = "tu objeto está a punto de romperse";
            chip.color = Theme.DANGER;
        }));
        widgets.put("death_coords", new DeathCoordinates());
        return widgets;
    }

    static String dimensionName(String path) {
        switch (path) {
            case "overworld": return "Superficie";
            case "the_nether": return "Nether";
            case "the_end": return "El End";
            case "": return "—";
            default: return path.replace('_', ' ');
        }
    }

    private static String twoDigits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }

    private static String duration(long seconds) {
        long hours = seconds / 3600L;
        int minutes = (int) (seconds / 60L % 60L);
        return hours > 0L
                ? hours + " h " + twoDigits(minutes) + " min"
                : minutes + ":" + twoDigits((int) (seconds % 60L));
    }

    private static String effectTime(GameBridge.Effect effect) {
        if (effect.infinite) return "∞";
        int seconds = effect.ticks / 20;
        return seconds / 60 + ":" + twoDigits(seconds % 60);
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static void bar(UiCanvas canvas, float x, float y, float width, float height, float ratio, int color) {
        canvas.fill(x, y, width, height, height * .5F, Theme.TRACK);
        if (ratio > 0F) canvas.fill(x, y, Math.max(height, width * Math.min(1F, ratio)), height, height * .5F, color);
    }

    private static final class Branding extends HudWidget {
        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            width = 33F + canvas.textWidth("Nightverix", 12.5F, UiAtlas.BOLD);
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.logo(5F, 2.5F, 19F);
            canvas.text("Nightverix", 27F, height * .5F, 12.5F, UiAtlas.BOLD, Theme.WHITE);
        }
    }

    private static final class Coordinates extends HudWidget {
        private static final String[] AXES = {"X", "Y", "Z"};
        private final String[] values = {"0", "0", "0"};
        private String direction = "N";

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            values[0] = Integer.toString(floor(game.x));
            values[1] = Integer.toString(floor(game.y));
            values[2] = Integer.toString(floor(game.z));
            direction = DIRECTIONS[Math.floorMod(Math.round(game.yaw / 45F), 8)];
            float total = 9F;
            for (int axis = 0; axis < 3; axis++) total += columnWidth(canvas, axis);
            width = total + canvas.textWidth(direction, 12.5F, UiAtlas.BOLD) + 9F;
        }

        @Override
        void draw(UiCanvas canvas) {
            float cursor = 9F;
            for (int axis = 0; axis < 3; axis++) {
                float next = canvas.text(AXES[axis], cursor, height * .5F, 10.5F, UiAtlas.BOLD, Theme.accent());
                canvas.text(values[axis], next + 4F, height * .5F, 12.5F, UiAtlas.BOLD, Theme.WHITE);
                cursor += columnWidth(canvas, axis);
            }
            canvas.text(direction, cursor, height * .5F, 12.5F, UiAtlas.BOLD, Theme.TEXT_SOFT);
        }

        private float columnWidth(UiCanvas canvas, int axis) {
            return canvas.textWidth(AXES[axis], 10.5F, UiAtlas.BOLD) + 4F
                    + canvas.textWidth(values[axis], 12.5F, UiAtlas.BOLD) + 10F;
        }
    }

    private static final class Memory extends HudWidget {
        private String used = "";
        private String limit = "";
        private float ratio;

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            Runtime runtime = Runtime.getRuntime();
            long usedMegabytes = (runtime.totalMemory() - runtime.freeMemory()) / MEGABYTE;
            long limitMegabytes = runtime.maxMemory() / MEGABYTE;
            ratio = (float) usedMegabytes / limitMegabytes;
            used = gigabytes(usedMegabytes);
            limit = "/ " + gigabytes(limitMegabytes) + " GB";
            width = 118F;
            height = 31F;
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.icon("memory-stick", 8F, 5F, 13F, Theme.accent());
            float cursor = canvas.text(used, 27F, 12F, 12.5F, UiAtlas.BOLD, Theme.WHITE);
            canvas.text(limit, cursor + 4F, 12F, 10.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
            bar(canvas, 9F, 23F, width - 18F, 3F, ratio, ratio > .85F ? Theme.WARNING : Theme.accent());
        }

        private static String gigabytes(long megabytes) {
            long tenths = Math.round(megabytes / 102.4D);
            return tenths / 10L + "," + tenths % 10L;
        }
    }

    private static final class Cooldown extends HudWidget {
        private float progress;

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            progress = preview ? .65F : game.attackStrength;
            visible = preview || progress < 1F;
            width = 54F;
            height = 5F;
        }

        @Override
        boolean drawsOwnBackground() {
            return true;
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.fill(-1F, -1F, width + 2F, height + 2F, 4F, 0x80000000);
            canvas.gradient(0F, 0F, Math.max(height, width * progress), height, height * .5F, Theme.accent(), Theme.accentPair());
        }
    }

    private static final class Armor extends HudWidget {
        private static final String[] ICONS = {"hard-hat", "shirt", "shield", "footprints"};
        private static final float ROW = 21F;
        private final List<Integer> pieces = new ArrayList<>();
        private final float[] ratios = new float[4];

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            pieces.clear();
            for (int index = 0; index < 4; index++) {
                GameBridge.Stack stack = game.armor[index];
                if (stack.isDamageable()) {
                    pieces.add(index);
                    ratios[index] = stack.durability();
                }
            }
            visible = preview || !pieces.isEmpty();
            if (preview && pieces.isEmpty()) {
                for (int index = 0; index < 4; index++) {
                    pieces.add(index);
                    ratios[index] = 1F - index * .24F;
                }
            }
            width = 101F;
            height = pieces.size() * ROW + 7F;
        }

        @Override
        void draw(UiCanvas canvas) {
            float y = 3.5F;
            for (int piece : pieces) {
                float center = y + ROW * .5F;
                int color = Theme.health(ratios[piece]);
                canvas.icon(ICONS[piece], 8F, center - 6.5F, 13F, Theme.TEXT_SOFT);
                bar(canvas, 27F, center - 2F, 26F, 4F, ratios[piece], color);
                canvas.textRight(Math.round(ratios[piece] * 100F) + "%", width - 8F, center, 11F, UiAtlas.BOLD, Theme.WHITE);
                y += ROW;
            }
        }
    }

    private static final class Potions extends HudWidget {
        private static final List<GameBridge.Effect> SAMPLE = Arrays.asList(
                new GameBridge.Effect("Velocidad", 1, 1_760, false, true, 0x33EBFF),
                new GameBridge.Effect("Fuerza", 0, 940, false, true, 0xFFC700));
        private static final float ROW = 20F;
        private List<GameBridge.Effect> effects = Collections.emptyList();

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            effects = preview && game.effects.isEmpty() ? SAMPLE : new ArrayList<>(game.effects);
            visible = !effects.isEmpty();
            float widest = 0F;
            for (GameBridge.Effect effect : effects) {
                widest = Math.max(widest, canvas.textWidth(label(effect), 11.5F, UiAtlas.BOLD)
                        + canvas.textWidth(effectTime(effect), 11F, UiAtlas.MEDIUM));
            }
            width = 20F + widest + 22F;
            height = effects.size() * ROW + 6F;
        }

        @Override
        void draw(UiCanvas canvas) {
            float y = 3F + ROW * .5F;
            for (GameBridge.Effect effect : effects) {
                canvas.fill(9F, y - 3.5F, 7F, 7F, 3.5F, 0xFF000000 | effect.color);
                canvas.text(label(effect), 22F, y, 11.5F, UiAtlas.BOLD, effect.beneficial ? Theme.WHITE : Theme.DANGER);
                canvas.textRight(effectTime(effect), width - 9F, y, 11F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
                y += ROW;
            }
        }

        private static String label(GameBridge.Effect effect) {
            return effect.amplifier == 0 ? effect.name : effect.name + " " + (effect.amplifier + 1);
        }
    }

    private static final class Keystrokes extends HudWidget {
        private static final float KEY = 26F;
        private static final float GAP = 3F;

        private static final class Key {
            final String label;
            final int code;
            final boolean mouse;
            final float x;
            final float y;
            final float width;
            final float height;

            Key(String label, int code, boolean mouse, float x, float y, float width, float height) {
                this.label = label;
                this.code = code;
                this.mouse = mouse;
                this.x = x;
                this.y = y;
                this.width = width;
                this.height = height;
            }
        }

        private static final float FULL = KEY * 3F + GAP * 2F;
        private static final float HALF = (FULL - GAP) * .5F;
        private static final Key[] KEYS = {
                new Key("W", Keys.W, false, KEY + GAP, 0F, KEY, KEY),
                new Key("A", Keys.A, false, 0F, KEY + GAP, KEY, KEY),
                new Key("S", Keys.S, false, KEY + GAP, KEY + GAP, KEY, KEY),
                new Key("D", Keys.D, false, (KEY + GAP) * 2F, KEY + GAP, KEY, KEY),
                new Key("IZQ", Keys.MOUSE_LEFT, true, 0F, (KEY + GAP) * 2F, HALF, 22F),
                new Key("DER", Keys.MOUSE_RIGHT, true, HALF + GAP, (KEY + GAP) * 2F, HALF, 22F),
                new Key("", Keys.SPACE, false, 0F, (KEY + GAP) * 2F + 25F, FULL, 14F)
        };
        private final float[] pressed = new float[KEYS.length];

        @Override
        boolean needsEveryFrame() {
            return true;
        }

        @Override
        boolean drawsOwnBackground() {
            return true;
        }

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            for (int index = 0; index < KEYS.length; index++) {
                Key key = KEYS[index];
                boolean held = key.mouse ? Platform.CURRENT.mouseDown(key.code) : Platform.CURRENT.keyDown(key.code);
                boolean down = !preview && held;
                pressed[index] = Theme.approach(pressed[index], down ? 1F : 0F, meter.delta, down ? 40F : 14F);
            }
            width = FULL;
            height = (KEY + GAP) * 2F + 39F;
        }

        @Override
        void draw(UiCanvas canvas) {
            for (int index = 0; index < KEYS.length; index++) {
                Key key = KEYS[index];
                float amount = pressed[index];
                canvas.fill(key.x, key.y, key.width, key.height, 6F, Theme.mix(Theme.CHIP, Theme.accent(), amount));
                int color = Theme.mix(Theme.WHITE, Theme.onAccent(), amount);
                float centerX = key.x + key.width * .5F;
                float centerY = key.y + key.height * .5F;
                if (key.label.isEmpty()) canvas.fill(centerX - 13F, centerY - 1F, 26F, 2F, 1F, color);
                else canvas.textCentered(key.label, centerX, centerY, key.mouse ? 10F : 13F, UiAtlas.BOLD, color);
            }
        }
    }

    private static final class HeldItem extends HudWidget {
        private GameBridge.Stack stack = GameBridge.Stack.EMPTY;
        private String name = "";
        private String detail = "";

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            stack = preview && game.held.isEmpty() ? new GameBridge.Stack("Espada de diamante", 1, 390, 1_561) : game.held;
            visible = !stack.isEmpty();
            name = stack.name;
            detail = stack.isDamageable()
                    ? (stack.maximumDamage - stack.damage) + " / " + stack.maximumDamage
                    : "×" + stack.count;
            width = 18F + canvas.textWidth(name, 12F, UiAtlas.BOLD) + 8F + canvas.textWidth(detail, 10.5F, UiAtlas.MEDIUM);
            height = stack.isDamageable() ? 30F : HEIGHT;
        }

        @Override
        void draw(UiCanvas canvas) {
            float cursor = canvas.text(name, 9F, 12F, 12F, UiAtlas.BOLD, Theme.WHITE);
            canvas.text(detail, cursor + 8F, 12F, 10.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
            if (stack.isDamageable()) {
                bar(canvas, 9F, 22F, width - 18F, 3F, stack.durability(), Theme.health(stack.durability()));
            }
        }
    }

    private static final class Graph extends HudWidget {
        private final String label;
        private final float minimumPeak;
        private float[] series = new float[0];
        private float peak = 1F;

        Graph(String label, float minimumPeak) {
            this.label = label;
            this.minimumPeak = minimumPeak;
        }

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            series = label.equals("FPS") ? meter.framesPerSecond : meter.ping;
            peak = minimumPeak;
            for (float value : series) peak = Math.max(peak, value);
            width = 138F;
            height = 56F;
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.text(label, 9F, 12F, 10.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
            canvas.textRight(Integer.toString(Math.round(series[series.length - 1])), width - 9F, 12F, 12F, UiAtlas.BOLD, Theme.WHITE);
            float step = (width - 18F) / (series.length - 1);
            float floor = height - 7F;
            float span = height - 30F;
            for (int index = 0; index < series.length; index++) {
                float barHeight = Math.max(1F, series[index] / peak * span);
                canvas.fill(9F + index * step - step * .5F, floor - barHeight, step + .2F, barHeight, 0F,
                        Theme.alpha(Theme.accent(), .2F));
            }
            for (int index = 1; index < series.length; index++) {
                canvas.line(9F + (index - 1) * step, floor - series[index - 1] / peak * span,
                        9F + index * step, floor - series[index] / peak * span, 1.4F, Theme.accent());
            }
        }
    }

    private static final class DeathCoordinates extends HudWidget {
        private boolean wasDead;
        private String position = "";

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            if (game.dead && !wasDead) position = floor(game.x) + "  " + floor(game.y) + "  " + floor(game.z);
            wasDead = game.dead;
            visible = preview || !position.isEmpty();
            String shown = text();
            width = 37F + canvas.textWidth("Muerte", 10.5F, UiAtlas.MEDIUM) + 6F + canvas.textWidth(shown, 12.5F, UiAtlas.BOLD);
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.icon("skull", 8F, 5.5F, 13F, Theme.DANGER);
            float cursor = canvas.text("Muerte", 27F, height * .5F, 10.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
            canvas.text(text(), cursor + 6F, height * .5F, 12.5F, UiAtlas.BOLD, Theme.WHITE);
        }

        private String text() {
            return position.isEmpty() ? "128  64  -40" : position;
        }
    }
}
