package net.nightverix.runtime.ui;

/** Coloca los elementos que dibuja Minecraft donde los ha puesto el jugador. */
final class GameElements {
    private static final String CHAT = "chat";

    private final GameBridge game;
    private final HudLayer hud;
    private String current;
    private GameElement element;
    private Object graphics;
    private boolean moved;
    private boolean skipsFill;

    GameElements(GameBridge game, HudLayer hud) {
        this.game = game;
        this.hud = hud;
    }

    /** @return si el juego no debe dibujarlo */
    boolean begin(String id, Object owner, Object newGraphics) {
        finish();
        RuntimeModule module = RuntimeModuleRegistry.get(id);
        if (!module.isActive()) return false;
        if (id.equals(CHAT)) {
            current = id;
            skipsFill = !module.option("background");
            return false;
        }
        if (module.option("hidden")) return true;

        current = id;
        element = (GameElement) hud.widget(module);
        skipsFill = !module.background;
        element.begin(game, owner);
        if (element.isMeasured()) move(module, newGraphics);
        return false;
    }

    void end() {
        if (element != null) element.end();
        finish();
    }

    /** @return si el juego no debe dibujar ese recuadro */
    boolean fill(double x0, double y0, double x1, double y1) {
        if (current == null) return false;
        if (element instanceof GameElement.Scoreboard) element.include((float) x0, (float) y0, (float) x1, (float) y1);
        return skipsFill;
    }

    private void move(RuntimeModule module, Object newGraphics) {
        int width = Platform.CURRENT.width();
        int height = Platform.CURRENT.height();
        float unit = game.interfaceScale;
        float x = hud.left(module, width, height) / unit - element.left() * module.scale;
        float y = hud.top(module, height) / unit - element.top() * module.scale;
        graphics = newGraphics;
        moved = game.pushTransform(graphics, x, y, module.scale);
    }

    private void finish() {
        if (moved) game.popTransform(graphics);
        moved = false;
        graphics = null;
        element = null;
        current = null;
        skipsFill = false;
    }
}
