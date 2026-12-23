package net.nightverix.runtime.ui;

import net.nightverix.runtime.GameNames;
import net.nightverix.runtime.ui.RuntimeModule.Category;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class MenuView {
    enum Result { STAY, CLOSE, EDIT }

    private static final float PANEL_WIDTH = 940F;
    private static final float PANEL_HEIGHT = 580F;
    private static final float PANEL_RADIUS = 20F;
    private static final float SIDEBAR_WIDTH = 200F;
    private static final float CONTENT_LEFT = SIDEBAR_WIDTH + 24F;
    private static final float CONTENT_WIDTH = PANEL_WIDTH - CONTENT_LEFT - 24F;
    private static final float LIST_TOP = 82F;
    private static final float LIST_HEIGHT = PANEL_HEIGHT - LIST_TOP;
    private static final int COLUMNS = 3;
    private static final float CARD_GAP = 12F;
    private static final float CARD_WIDTH = (CONTENT_WIDTH - CARD_GAP * (COLUMNS - 1)) / COLUMNS;
    private static final float CARD_HEIGHT = 124F;
    private static final float ROW_HEIGHT = 56F;
    private static final float ROW_GAP = 8F;
    private static final float ROW_STEP = ROW_HEIGHT + ROW_GAP;
    private static final int ACTIVE_TAB = Category.values().length + 1;
    private static final int SETTINGS_TAB = ACTIVE_TAB + 1;
    private static final int SEARCH_LIMIT = 24;

    private final String subtitle = GameNames.current().loader.title + " " + GameNames.current().version;
    private final UiCanvas canvas;
    private final UiInput input;
    private final UiControls controls;
    private final HudLayer hud;
    private int tab;
    private RuntimeModule selected;
    private String query = "";
    private boolean searching;
    private float scroll;
    private float scrollTarget;
    private float progress;
    private float tabPosition;
    private float caretClock;

    MenuView(UiCanvas canvas, UiInput input, HudLayer hud) {
        this.canvas = canvas;
        this.input = input;
        this.hud = hud;
        this.controls = new UiControls(canvas, input);
    }

    void open() {
        progress = 0F;
        controls.release();
    }

    void show(RuntimeModule module) {
        selected = module;
    }

    boolean goBack() {
        if (selected != null) {
            selected = null;
            return true;
        }
        if (!query.isEmpty()) {
            query = "";
            searching = false;
            scrollTarget = 0F;
            return true;
        }
        return false;
    }

    void key(int key, int scancode) {
        if (selected != null || tab == SETTINGS_TAB) return;
        if (key == Keys.BACKSPACE) {
            if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
        } else if (query.length() < SEARCH_LIMIT) {
            String typed = key == Keys.SPACE ? " " : Platform.CURRENT.typed(key, scancode);
            if (typed == null || typed.length() != 1 || query.isEmpty() && typed.trim().isEmpty()) return;
            query += typed;
            searching = true;
        }
        scrollTarget = 0F;
    }

    Result draw(int width, int height) {
        progress = Theme.approach(progress, 1F, input.delta, 14F);
        canvas.opacity(progress);
        canvas.glass(0F, 0F, width, height, 0F, 0x8C05060B);

        float fit = Math.min(width / 1_010F, height / 640F);
        float scale = (fit > 1F ? 1F + (fit - 1F) * .6F : fit) * (.965F + .035F * progress);
        float left = Math.round((width - PANEL_WIDTH * scale) * .5F);
        float top = Math.round((height - PANEL_HEIGHT * scale) * .5F);
        canvas.transform(scale, left, top);
        input.convert(scale, left, top);

        canvas.shadow(0F, 14F, PANEL_WIDTH, PANEL_HEIGHT, PANEL_RADIUS, 44F, 0x8C000000);
        canvas.glass(0F, 0F, PANEL_WIDTH, PANEL_HEIGHT, PANEL_RADIUS, Theme.BACKGROUND);
        canvas.clip(0F, 0F, SIDEBAR_WIDTH, PANEL_HEIGHT);
        canvas.fill(0F, 0F, SIDEBAR_WIDTH + 40F, PANEL_HEIGHT, PANEL_RADIUS, Theme.SIDEBAR);
        canvas.clearClip();
        canvas.fill(SIDEBAR_WIDTH, 0F, 1F, PANEL_HEIGHT, 0F, Theme.LINE);

        Result result = sidebar();
        if (selected != null) result = combine(result, details());
        else if (tab == SETTINGS_TAB) result = combine(result, settings());
        else result = combine(result, catalogue());
        canvas.border(0F, 0F, PANEL_WIDTH, PANEL_HEIGHT, PANEL_RADIUS, 1F, 0x21FFFFFF);
        return result;
    }

    private static Result combine(Result first, Result second) {
        return first == Result.STAY ? second : first;
    }

    private Result sidebar() {
        canvas.logo(16F, 18F, 40F);
        canvas.text("Nightverix", 62F, 31F, 16F, UiAtlas.BOLD, Theme.TEXT);
        canvas.text(subtitle, 62F, 48F, 10.5F, UiAtlas.MEDIUM, Theme.TEXT_FAINT);

        float target = tab;
        tabPosition = Theme.approach(tabPosition, target, input.delta, 18F);
        float highlight = tabTop(0) + tabPosition * 40F + (tabPosition > ACTIVE_TAB ? (tabPosition - ACTIVE_TAB) * 13F : 0F);
        canvas.fill(12F, highlight, SIDEBAR_WIDTH - 24F, 36F, 10F, Theme.alpha(Theme.accent(), .17F));
        canvas.fill(12F, highlight + 10F, 3F, 16F, 1.5F, Theme.accent());

        tabItem(0, "Todos", "layout-grid", RuntimeModuleRegistry.ALL.size());
        for (Category category : Category.values()) {
            int count = (int) RuntimeModuleRegistry.ALL.stream().filter(module -> module.category == category).count();
            tabItem(category.ordinal() + 1, category.label, category.icon, count);
        }
        tabItem(ACTIVE_TAB, "Activos", "circle-check", activeCount());
        canvas.fill(24F, tabTop(SETTINGS_TAB) - 9F, SIDEBAR_WIDTH - 48F, 1F, 0F, Theme.LINE);
        tabItem(SETTINGS_TAB, "Ajustes", "settings-2", -1);

        return controls.button("edit", "move", "Editar HUD", 16F, PANEL_HEIGHT - 56F, SIDEBAR_WIDTH - 32F, 40F, true)
                ? Result.EDIT : Result.STAY;
    }

    private static float tabTop(int index) {
        return 84F + index * 40F + (index == SETTINGS_TAB ? 13F : 0F);
    }

    private void tabItem(int index, String label, String icon, int count) {
        float top = tabTop(index);
        boolean inside = input.inside(12F, top, SIDEBAR_WIDTH - 24F, 36F);
        float amount = controls.hover("tab" + index, inside && tab != index);
        if (amount > 0F) canvas.fill(12F, top, SIDEBAR_WIDTH - 24F, 36F, 10F, Theme.alpha(Theme.WHITE, .06F * amount));
        boolean current = tab == index;
        canvas.icon(icon, 26F, top + 10F, 16F, current ? Theme.accent() : Theme.TEXT_SOFT);
        canvas.text(label, 54F, top + 18F, 13F, current ? UiAtlas.BOLD : UiAtlas.MEDIUM, current ? Theme.TEXT : Theme.TEXT_SOFT);
        if (count >= 0) canvas.textRight(Integer.toString(count), SIDEBAR_WIDTH - 24F, top + 18F, 11F, UiAtlas.MEDIUM, Theme.TEXT_FAINT);
        if (inside && input.pressed) {
            tab = index;
            selected = null;
            query = "";
            searching = false;
            scroll = 0F;
            scrollTarget = 0F;
        }
    }

    private static int activeCount() {
        return (int) RuntimeModuleRegistry.ALL.stream().filter(RuntimeModule::isActive).count();
    }

    private Result catalogue() {
        header(tab == 0 ? "Módulos" : tab == ACTIVE_TAB ? "Activos" : Category.values()[tab - 1].label);
        int active = activeCount();
        canvas.text(active == 1 ? "1 módulo activo" : active + " módulos activos", CONTENT_LEFT, 57F, 11.5F, UiAtlas.MEDIUM, Theme.TEXT_FAINT);
        searchBox();
        Result result = closeButton();

        List<RuntimeModule> modules = visibleModules();
        int rows = (modules.size() + COLUMNS - 1) / COLUMNS;
        float contentHeight = rows * (CARD_HEIGHT + CARD_GAP) + 12F;
        float limit = Math.max(0F, contentHeight - LIST_HEIGHT);
        scrollTarget = Math.max(0F, Math.min(limit, scrollTarget - input.scroll * 68F));
        scroll = Theme.approach(scroll, scrollTarget, input.delta, 18F);

        canvas.clip(SIDEBAR_WIDTH + 1F, LIST_TOP, PANEL_WIDTH - SIDEBAR_WIDTH - 2F, LIST_HEIGHT - 1F);
        for (int index = 0; index < modules.size(); index++) {
            float x = CONTENT_LEFT + index % COLUMNS * (CARD_WIDTH + CARD_GAP);
            float y = LIST_TOP + 2F + index / COLUMNS * (CARD_HEIGHT + CARD_GAP) - scroll;
            if (y + CARD_HEIGHT < LIST_TOP || y > PANEL_HEIGHT) continue;
            card(modules.get(index), x, y);
        }
        if (modules.isEmpty()) emptyState();
        canvas.clearClip();

        if (limit > 0F) {
            float track = LIST_HEIGHT - 28F;
            float thumb = Math.max(36F, track * LIST_HEIGHT / contentHeight);
            canvas.fill(PANEL_WIDTH - 12F, LIST_TOP + 4F + (track - thumb) * scroll / limit, 4F, thumb, 2F, 0x33FFFFFF);
        }
        return result;
    }

    private void header(String title) {
        canvas.text(title, CONTENT_LEFT, 34F, 21F, UiAtlas.BOLD, Theme.TEXT);
    }

    private Result closeButton() {
        return controls.iconButton("close", "x", PANEL_WIDTH - 24F - 34F, 24F, 34F) ? Result.CLOSE : Result.STAY;
    }

    private void searchBox() {
        float boxWidth = 214F;
        float x = PANEL_WIDTH - 24F - 34F - 10F - boxWidth;
        boolean inside = input.inside(x, 24F, boxWidth, 34F);
        if (input.pressed) searching = inside;
        float amount = controls.hover("search", inside || searching);
        canvas.fill(x, 24F, boxWidth, 34F, 10F, Theme.mix(Theme.SURFACE, Theme.SURFACE_HOVER, amount * .6F));
        canvas.border(x, 24F, boxWidth, 34F, 10F, 1F, searching ? Theme.alpha(Theme.accent(), .75F) : Theme.LINE);
        canvas.icon("search", x + 11F, 33.5F, 15F, Theme.TEXT_SOFT);
        caretClock = (caretClock + input.delta) % 1.1F;
        float end = x + 34F;
        if (query.isEmpty()) canvas.text("Buscar módulo", end, 41F, 12.5F, UiAtlas.MEDIUM, Theme.TEXT_FAINT);
        else end = canvas.text(query, end, 41F, 12.5F, UiAtlas.MEDIUM, Theme.TEXT);
        if (searching && caretClock < .6F) canvas.fill(end + 1F, 34F, 1.5F, 14F, .7F, Theme.accent());
    }

    private void emptyState() {
        float center = CONTENT_LEFT + CONTENT_WIDTH * .5F;
        canvas.icon(query.isEmpty() ? "moon" : "search", center - 17F, 250F, 34F, Theme.TEXT_FAINT);
        canvas.textCentered(query.isEmpty() ? "Todavía no has activado ningún módulo" : "No hay ningún módulo con ese nombre",
                center, 306F, 14F, UiAtlas.BOLD, Theme.TEXT_SOFT);
    }

    private void card(RuntimeModule module, float x, float y) {
        boolean reachable = input.y > LIST_TOP;
        boolean inside = reachable && input.inside(x, y, CARD_WIDTH, CARD_HEIGHT);
        module.hoverProgress = Theme.approach(module.hoverProgress, inside && module.available ? 1F : 0F, input.delta, 16F);
        module.toggleProgress = Theme.approach(module.toggleProgress, module.isActive() ? 1F : 0F, input.delta, 16F);
        float on = module.toggleProgress;
        float hovered = module.hoverProgress;
        float fade = module.available ? 1F : .45F;

        canvas.fill(x, y, CARD_WIDTH, CARD_HEIGHT, 14F, Theme.mix(Theme.SURFACE, Theme.SURFACE_HOVER, hovered * .7F));
        if (on > 0F) {
            canvas.gradient(x, y, CARD_WIDTH, CARD_HEIGHT, 14F, Theme.alpha(Theme.accent(), .16F * on), Theme.alpha(Theme.accentPair(), .07F * on));
        }
        canvas.border(x, y, CARD_WIDTH, CARD_HEIGHT, 14F, 1F,
                Theme.mix(Theme.mix(Theme.LINE, 0x30FFFFFF, hovered), Theme.alpha(Theme.accent(), .5F), on));

        canvas.gradient(x + 14F, y + 14F, 34F, 34F, 10F,
                Theme.mix(0xFF232530, Theme.accent(), on), Theme.mix(0xFF232530, Theme.accentPair(), on));
        canvas.icon(module.icon, x + 22.5F, y + 22.5F, 17F,
                Theme.alpha(Theme.mix(Theme.TEXT_SOFT, Theme.onAccent(), on), fade));
        canvas.text(canvas.fit(module.name, CARD_WIDTH - 28F, 13.5F, UiAtlas.BOLD), x + 14F, y + 66F, 13.5F, UiAtlas.BOLD,
                Theme.alpha(Theme.TEXT, fade));
        controls.paragraph(module.description, x + 14F, y + 86F, CARD_WIDTH - 28F, 11.5F, 15F, Theme.alpha(Theme.TEXT_SOFT, fade));

        if (!module.available) {
            canvas.fill(x + CARD_WIDTH - 62F, y + 20F, 48F, 20F, 10F, 0x14FFFFFF);
            canvas.textCentered("Pronto", x + CARD_WIDTH - 38F, y + 30F, 10.5F, UiAtlas.BOLD, Theme.TEXT_SOFT);
            return;
        }
        float toggleX = x + CARD_WIDTH - 14F - UiControls.TOGGLE_WIDTH;
        controls.toggle(toggleX, y + 21F, on);
        boolean gear = false;
        if (module.positionable || !module.options.isEmpty()) {
            float gearX = toggleX - 32F;
            gear = inside && input.inside(gearX, y + 18F, 26F, 26F);
            if (gear) canvas.fill(gearX, y + 18F, 26F, 26F, 8F, Theme.SURFACE_HOVER);
            canvas.icon("sliders-horizontal", gearX + 6F, y + 24F, 14F, gear ? Theme.WHITE : Theme.TEXT_FAINT);
        }
        if (inside && input.pressed) {
            if (gear) selected = module;
            else RuntimeModuleRegistry.toggle(module);
        }
    }

    private List<RuntimeModule> visibleModules() {
        List<RuntimeModule> result = new ArrayList<>();
        String needle = searchable(query);
        for (RuntimeModule module : RuntimeModuleRegistry.ALL) {
            boolean inTab = !needle.isEmpty() || tab == 0
                    || tab == ACTIVE_TAB && module.isActive()
                    || tab <= Category.values().length && tab > 0 && module.category.ordinal() == tab - 1;
            if (inTab && searchable(module.name + ' ' + module.description).contains(needle)) result.add(module);
        }
        result.sort((a, b) -> Boolean.compare(b.available, a.available));
        return result;
    }

    private static String searchable(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    private Result details() {
        if (controls.iconButton("back", "arrow-left", CONTENT_LEFT, 24F, 34F)) {
            selected = null;
            return Result.STAY;
        }
        RuntimeModule module = selected;
        canvas.text(module.name, CONTENT_LEFT + 48F, 33F, 18F, UiAtlas.BOLD, Theme.TEXT);
        canvas.text(module.description, CONTENT_LEFT + 48F, 52F, 11.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
        Result result = closeButton();

        float y = 84F;
        if (module.positionable) {
            float previewHeight = module.options.isEmpty() ? 180F : 114F;
            preview(module, CONTENT_LEFT, y, CONTENT_WIDTH, previewHeight);
            y += previewHeight + (module.options.isEmpty() ? 20F : ROW_GAP);
        }
        module.toggleProgress = Theme.approach(module.toggleProgress, module.isActive() ? 1F : 0F, input.delta, 16F);
        String hint = module.positionable ? "Se muestra mientras juegas" : "Se aplica mientras juegas";
        if (toggleRow("Activado", hint, y, module.toggleProgress)) RuntimeModuleRegistry.toggle(module);
        y += ROW_STEP;
        if (module.positionable) y = appearance(module, y);
        options(module, y);

        float buttonWidth = (CONTENT_WIDTH - CARD_GAP) * .5F;
        float resetX = CONTENT_LEFT;
        if (module.positionable) {
            if (controls.button("module-move", "move", "Moverlo en pantalla", CONTENT_LEFT, PANEL_HEIGHT - 58F, buttonWidth, 40F, true)) {
                if (!module.enabled) RuntimeModuleRegistry.toggle(module);
                if (hud.widget(module).isDrawnByGame()) module.resetOptions();
                return Result.EDIT;
            }
            resetX += buttonWidth + CARD_GAP;
        }
        if (controls.button("module-reset", "rotate-ccw", "Restablecer", resetX, PANEL_HEIGHT - 58F, buttonWidth, 40F, false)) {
            module.resetAppearance();
            module.resetOptions();
            RuntimeModuleRegistry.markDirty();
        }
        return result;
    }

    private float appearance(RuntimeModule module, float y) {
        float scale = sliderRow("module-scale", "Tamaño", y, module.scale, RuntimeModule.MINIMUM_SCALE, RuntimeModule.MAXIMUM_SCALE);
        if (scale != module.scale) {
            module.scale = scale;
            RuntimeModuleRegistry.markDirty();
        }
        y += ROW_STEP;
        if (module.id.equals("bossbar")) return y;
        if (toggleRow("Fondo", "Un recuadro oscuro para leerlo mejor", y, controls.hover("module-background", module.background))) {
            module.background = !module.background;
            RuntimeModuleRegistry.markDirty();
        }
        return y + ROW_STEP;
    }

    /** Con muchas opciones se reparten en dos columnas. */
    private void options(RuntimeModule module, float top) {
        int columns = module.options.size() > 4 ? 2 : 1;
        float width = (CONTENT_WIDTH - CARD_GAP * (columns - 1)) / columns;
        float step = columns == 1 ? ROW_STEP : 57F;
        for (int index = 0; index < module.options.size(); index++) {
            ModuleOption option = module.options.get(index);
            float x = CONTENT_LEFT + index % columns * (width + CARD_GAP);
            float y = top + index / columns * step;
            float height = columns == 1 ? ROW_HEIGHT : 51F;
            float state = controls.hover(module.id + '.' + option.id, option.enabled);
            if (!toggleRow(option.label, option.hint, x, y, width, height, state)) continue;
            option.enabled = !option.enabled;
            RuntimeModuleRegistry.markDirty();
        }
    }

    private void preview(RuntimeModule module, float x, float y, float width, float height) {
        canvas.gradient(x, y, width, height, 14F, Theme.alpha(Theme.accent(), .13F), Theme.alpha(Theme.accentPair(), .05F));
        canvas.border(x, y, width, height, 14F, 1F, Theme.LINE);
        HudWidget widget = hud.widget(module);
        if (widget == null) return;
        float scale = Math.min(2F * module.scale, Math.min((width - 40F) / widget.width, (height - 24F) / widget.height));
        canvas.nested(scale, x + (width - widget.width * scale) * .5F, y + (height - widget.height * scale) * .5F, () -> {
            if (module.background && !widget.drawsOwnBackground() && !widget.isDrawnByGame()) {
                canvas.fill(0F, 0F, widget.width, widget.height, HudWidget.RADIUS, Theme.CHIP);
                canvas.border(0F, 0F, widget.width, widget.height, HudWidget.RADIUS, 1F, Theme.LINE);
            }
            widget.draw(canvas);
        });
    }

    private void row(String label, String hint, float y) {
        row(label, hint, CONTENT_LEFT, y, CONTENT_WIDTH, ROW_HEIGHT);
    }

    private void row(String label, String hint, float x, float y, float width, float height) {
        float center = y + height * .5F;
        canvas.fill(x, y, width, height, 13F, Theme.SURFACE);
        canvas.text(label, x + 18F, hint == null ? center : center - 7.5F, 13.5F, UiAtlas.BOLD, Theme.TEXT);
        if (hint != null) canvas.text(hint, x + 18F, center + 9.5F, 11.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
    }

    private boolean toggleRow(String label, String hint, float y, float state) {
        return toggleRow(label, hint, CONTENT_LEFT, y, CONTENT_WIDTH, ROW_HEIGHT, state);
    }

    private boolean toggleRow(String label, String hint, float x, float y, float width, float height, float state) {
        row(label, hint, x, y, width, height);
        controls.toggle(x + width - 18F - UiControls.TOGGLE_WIDTH, y + (height - UiControls.TOGGLE_HEIGHT) * .5F, state);
        return input.clicked(x, y, width, height);
    }

    private float sliderRow(String id, String label, float y, float value, float minimum, float maximum) {
        row(label, null, y);
        float sliderWidth = 270F;
        float right = CONTENT_LEFT + CONTENT_WIDTH - 18F;
        canvas.textRight(Math.round(value * 100F) + " %", right, y + 28F, 12.5F, UiAtlas.BOLD, Theme.TEXT);
        return controls.slider(id, right - 58F - sliderWidth, y + 16F, sliderWidth, value, minimum, maximum);
    }

    private Result settings() {
        header("Ajustes");
        canvas.text("Se aplican a toda la interfaz del juego", CONTENT_LEFT, 57F, 11.5F, UiAtlas.MEDIUM, Theme.TEXT_FAINT);
        Result result = closeButton();
        RuntimeModuleRegistry.Settings settings = RuntimeModuleRegistry.settings();

        float y = 84F;
        row("Color", "El tono del menú y del HUD", y);
        float swatch = CONTENT_LEFT + CONTENT_WIDTH - 18F - Theme.ACCENTS.length * 34F + 8F;
        for (int index = 0; index < Theme.ACCENTS.length; index++) {
            float x = swatch + index * 34F;
            float amount = controls.hover("accent" + index, settings.accent == index || input.inside(x, y + 15F, 26F, 26F));
            if (settings.accent == index) canvas.border(x - 3F, y + 12F, 32F, 32F, 16F, 2F, Theme.WHITE);
            float grow = amount * 1F;
            canvas.gradient(x - grow, y + 15F - grow, 26F + grow * 2F, 26F + grow * 2F, 14F, Theme.ACCENTS[index], Theme.ACCENT_PAIRS[index]);
            if (input.clicked(x - 4F, y + 11F, 34F, 34F)) {
                settings.accent = index;
                RuntimeModuleRegistry.markDirty();
            }
        }
        y += 66F;
        float scale = sliderRow("hud-scale", "Tamaño del HUD", y, settings.hudScale, RuntimeModule.MINIMUM_SCALE, RuntimeModule.MAXIMUM_SCALE);
        y += 66F;
        float opacity = sliderRow("hud-opacity", "Opacidad del HUD", y, settings.hudOpacity, .2F, 1F);
        if (scale != settings.hudScale || opacity != settings.hudOpacity) {
            settings.hudScale = scale;
            settings.hudOpacity = opacity;
            RuntimeModuleRegistry.markDirty();
        }
        y += 66F;
        row("Abrir y cerrar este menú", null, y);
        float keyWidth = 116F;
        float keyX = CONTENT_LEFT + CONTENT_WIDTH - 18F - keyWidth;
        canvas.fill(keyX, y + 14F, keyWidth, 28F, 8F, 0x1FFFFFFF);
        canvas.textCentered("Mayús derecha", keyX + keyWidth * .5F, y + 28F, 11.5F, UiAtlas.BOLD, Theme.TEXT);

        if (controls.button("reset-all", "rotate-ccw", "Restablecer posiciones", CONTENT_LEFT, PANEL_HEIGHT - 64F, 230F, 40F, false)) {
            RuntimeModuleRegistry.ALL.forEach(RuntimeModule::resetAppearance);
            RuntimeModuleRegistry.markDirty();
        }
        return result;
    }
}
