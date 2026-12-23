package net.nightverix.runtime.ui;

/** Un elemento de la interfaz de Minecraft que se puede mover, como el marcador o la barra de jefe. */
abstract class GameElement extends HudWidget {
    private static final long RECENT_NANOS = 500_000_000L;

    private final float sampleWidth;
    private final float sampleHeight;
    /** Zona que ocuparía sin moverlo, en píxeles de la interfaz de Minecraft. */
    private float left;
    private float top;
    private float right;
    private float bottom;
    private float nextLeft;
    private float nextTop;
    private float nextRight;
    private float nextBottom;
    private boolean measured;
    private long lastDrawn;

    GameElement(float sampleWidth, float sampleHeight) {
        this.sampleWidth = sampleWidth;
        this.sampleHeight = sampleHeight;
        width = sampleWidth;
        height = sampleHeight;
    }

    abstract void measure(GameBridge game, Object owner);

    @Override
    boolean isDrawnByGame() {
        return true;
    }

    @Override
    void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
        if (isOnScreen()) return;
        width = sampleWidth;
        height = sampleHeight;
    }

    final boolean isOnScreen() {
        return measured && System.nanoTime() - lastDrawn < RECENT_NANOS;
    }

    final boolean isMeasured() {
        return measured;
    }

    final float left() {
        return left;
    }

    final float top() {
        return top;
    }

    final void begin(GameBridge game, Object owner) {
        nextLeft = Float.MAX_VALUE;
        nextTop = Float.MAX_VALUE;
        nextRight = -Float.MAX_VALUE;
        nextBottom = -Float.MAX_VALUE;
        measure(game, owner);
    }

    final void include(float x0, float y0, float x1, float y1) {
        nextLeft = Math.min(nextLeft, Math.min(x0, x1));
        nextTop = Math.min(nextTop, Math.min(y0, y1));
        nextRight = Math.max(nextRight, Math.max(x0, x1));
        nextBottom = Math.max(nextBottom, Math.max(y0, y1));
    }

    final void end() {
        if (nextRight <= nextLeft) return;
        left = nextLeft;
        top = nextTop;
        right = nextRight;
        bottom = nextBottom;
        width = right - left;
        height = bottom - top;
        measured = true;
        lastDrawn = System.nanoTime();
    }

    /** Su tamaño se deduce de los recuadros que dibuja el juego. */
    static final class Scoreboard extends GameElement {
        private static final String[] SAMPLE = {"Jugadores", "Monedas", "Nivel", "Equipo", "Mapa"};
        private static final float ROW = 9F;
        private static final int SHADE = 0x4D000000;
        private static final int HEADER_SHADE = 0x66000000;
        private static final int SCORE = 0xFFFF5555;

        Scoreboard() {
            super(96F, (SAMPLE.length + 1) * ROW);
        }

        @Override
        void measure(GameBridge game, Object owner) {
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.fill(0F, 0F, width, ROW, 0F, HEADER_SHADE);
            canvas.fill(0F, ROW, width, height - ROW, 0F, SHADE);
            canvas.textCentered("Marcador", width * .5F, ROW * .5F, 7.5F, UiAtlas.BOLD, Theme.WHITE);
            for (int index = 0; index < SAMPLE.length && (index + 2) * ROW <= height + .5F; index++) {
                float center = (index + 1.5F) * ROW;
                canvas.text(SAMPLE[index], 3F, center, 7.5F, UiAtlas.MEDIUM, Theme.WHITE);
                canvas.textRight(Integer.toString(SAMPLE.length - index), width - 3F, center, 7.5F, UiAtlas.MEDIUM, SCORE);
            }
        }
    }

    static final class BossBar extends GameElement {
        private static final float WIDTH = 182F;
        private static final float HEIGHT = 14F;
        private static final float SPACING = 19F;
        private static final int BAR = 0xFFEC00B8;
        private static final int BAR_SHADE = 0xFF5C0048;

        BossBar() {
            super(WIDTH, HEIGHT);
        }

        @Override
        void measure(GameBridge game, Object owner) {
            int bars = game.bossBars(owner);
            if (bars == 0) return;
            float x = Math.max(0F, (float) Math.floor((game.interfaceWidth() - WIDTH) * .5F));
            include(x, 3F, x + WIDTH, 3F + HEIGHT + (bars - 1) * SPACING);
        }

        @Override
        void draw(UiCanvas canvas) {
            canvas.textCentered("Dragón del End", width * .5F, 4F, 8F, UiAtlas.BOLD, Theme.WHITE);
            canvas.fill(0F, 9F, width, 5F, 0F, BAR_SHADE);
            canvas.fill(0F, 9F, width * .7F, 5F, 0F, BAR);
        }
    }
}
