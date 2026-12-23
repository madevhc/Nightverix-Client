package net.nightverix.runtime.ui;

import java.util.Map;

final class HudLayer {
    static final float MARGIN = 8F;
    private static final long UPDATE_NANOS = 50_000_000L;
    private static final int PING_SAMPLE_TICKS = 10;
    private static final float REFERENCE_HEIGHT = 640F;

    private final GameBridge game;
    private final FrameMeter meter;
    private final UiCanvas canvas;
    private final Map<String, HudWidget> widgets = HudWidgets.create();
    private final ChatClearance chatClearance = new ChatClearance(this);
    private final DebugPanel debugPanel = new DebugPanel();
    private long lastUpdate;
    private int ticks;

    HudLayer(GameBridge game, FrameMeter meter, UiCanvas canvas) {
        this.game = game;
        this.meter = meter;
        this.canvas = canvas;
    }

    HudWidget widget(RuntimeModule module) {
        return widgets.get(module.id);
    }

    boolean hasContent() {
        for (RuntimeModule module : RuntimeModuleRegistry.ALL) {
            boolean drawn = module.positionable && !widget(module).isDrawnByGame() || module.id.equals("pointer");
            if (drawn && module.isActive()) return true;
        }
        return false;
    }

    boolean movesGameElements() {
        return RuntimeModuleRegistry.isActive("scoreboard") || RuntimeModuleRegistry.isActive("bossbar");
    }

    void drawDebugPanel(int height) {
        canvas.transform(baseScale(height), MARGIN, MARGIN);
        debugPanel.draw(canvas);
        canvas.transform(1F, 0F, 0F);
    }

    void update(long now, boolean preview) {
        boolean due = now - lastUpdate >= UPDATE_NANOS;
        if (due) {
            lastUpdate = now;
            game.readTick();
            game.readChat();
            if (++ticks % PING_SAMPLE_TICKS == 0) meter.recordPing(game.ping);
        }
        if (due && game.debugOpen && RuntimeModuleRegistry.isActive("f3")) debugPanel.update(game, meter, canvas);
        for (RuntimeModule module : RuntimeModuleRegistry.ALL) {
            HudWidget widget = widgets.get(module.id);
            if (widget != null && (preview || module.isActive()) && (due || widget.needsEveryFrame())) {
                widget.update(game, meter, canvas, preview);
            }
        }
    }

    void refresh() {
        lastUpdate = 0L;
    }

    void draw(int width, int height, boolean preview) {
        if (RuntimeModuleRegistry.isActive("pointer") && !preview) drawPointer(width, height);
        if (!preview) chatClearance.update(game, meter.delta, width, height);
        for (RuntimeModule module : RuntimeModuleRegistry.ALL) {
            if (isShown(module, preview)) drawWidget(module, widget(module), width, height, preview);
        }
        canvas.transform(1F, 0F, 0F);
        canvas.opacity(1F);
    }

    boolean isShown(RuntimeModule module, boolean preview) {
        HudWidget widget = widget(module);
        if (widget == null || !module.isActive()) return false;
        if (widget.isDrawnByGame() && module.option("hidden")) return false;
        return widget.visible || preview;
    }

    float scale(RuntimeModule module, int height) {
        if (widget(module).isDrawnByGame()) return game.interfaceScale * module.scale;
        return baseScale(height) * module.scale;
    }

    private static float baseScale(int height) {
        return Math.max(.75F, height / REFERENCE_HEIGHT * .72F + .28F) * RuntimeModuleRegistry.settings().hudScale;
    }

    float left(RuntimeModule module, int width, int height) {
        float free = width - 2F * MARGIN - widget(module).width * scale(module, height);
        return Math.round(MARGIN + module.x * Math.max(0F, free));
    }

    float top(RuntimeModule module, int height) {
        float free = height - 2F * MARGIN - widget(module).height * scale(module, height);
        return Math.round(MARGIN + module.y * Math.max(0F, free));
    }

    private void drawWidget(RuntimeModule module, HudWidget widget, int width, int height, boolean preview) {
        if (widget.isDrawnByGame() && (!preview || ((GameElement) widget).isOnScreen())) return;
        float lift = preview ? 0F : widget.lift;
        float presence = preview ? 1F : widget.presence;
        if (presence <= 0F) return;
        canvas.transform(scale(module, height), left(module, width, height), top(module, height) - Math.round(lift));
        canvas.opacity(RuntimeModuleRegistry.settings().hudOpacity * presence);
        if (module.background && !widget.drawsOwnBackground() && !widget.isDrawnByGame()) {
            canvas.fill(0F, 0F, widget.width, widget.height, HudWidget.RADIUS, Theme.CHIP);
            canvas.border(0F, 0F, widget.width, widget.height, HudWidget.RADIUS, 1F, Theme.LINE);
        }
        widget.draw(canvas);
    }

    private void drawPointer(int width, int height) {
        float unit = Math.max(1F, Math.round(height / 540F));
        canvas.transform(unit, width * .5F, height * .5F);
        int shade = 0x99000000;
        canvas.fill(-7F, -1.5F, 5F, 3F, 1F, shade);
        canvas.fill(2F, -1.5F, 5F, 3F, 1F, shade);
        canvas.fill(-1.5F, -7F, 3F, 5F, 1F, shade);
        canvas.fill(-1.5F, 2F, 3F, 5F, 1F, shade);
        int color = Theme.accent();
        canvas.fill(-6.5F, -1F, 4F, 2F, .5F, color);
        canvas.fill(2.5F, -1F, 4F, 2F, .5F, color);
        canvas.fill(-1F, -6.5F, 2F, 4F, .5F, color);
        canvas.fill(-1F, 2.5F, 2F, 4F, .5F, color);
    }
}
