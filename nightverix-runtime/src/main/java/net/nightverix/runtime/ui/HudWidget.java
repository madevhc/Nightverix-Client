package net.nightverix.runtime.ui;

abstract class HudWidget {
    static final float HEIGHT = 24F;
    static final float RADIUS = 7F;

    float width = 60F;
    float height = HEIGHT;
    boolean visible = true;
    float lift;
    float presence = 1F;

    abstract void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview);

    abstract void draw(UiCanvas canvas);

    boolean needsEveryFrame() {
        return false;
    }

    boolean drawsOwnBackground() {
        return false;
    }

    /** Los dibuja el propio juego: la interfaz solo decide dónde y de qué tamaño. */
    boolean isDrawnByGame() {
        return false;
    }

    static final class Chip extends HudWidget {
        interface Source {
            void fill(Chip chip, GameBridge game, FrameMeter meter, boolean preview);
        }

        private static final float TEXT_SIZE = 12.5F;
        private static final float UNIT_SIZE = 10.5F;

        private final String icon;
        private final Source source;
        String value = "";
        String unit = "";
        int color;

        Chip(String icon, Source source) {
            this.icon = icon;
            this.source = source;
        }

        @Override
        void update(GameBridge game, FrameMeter meter, UiCanvas canvas, boolean preview) {
            visible = true;
            unit = "";
            color = 0;
            source.fill(this, game, meter, preview);
            width = 28F + canvas.textWidth(value, TEXT_SIZE, UiAtlas.BOLD)
                    + (unit.isEmpty() ? 0F : 4F + canvas.textWidth(unit, UNIT_SIZE, UiAtlas.MEDIUM)) + 9F;
        }

        @Override
        void draw(UiCanvas canvas) {
            int tint = color == 0 ? Theme.accent() : color;
            canvas.icon(icon, 8F, 5.5F, 13F, tint);
            float cursor = canvas.text(value, 27F, height * .5F, TEXT_SIZE, UiAtlas.BOLD, Theme.WHITE);
            if (!unit.isEmpty()) canvas.text(unit, cursor + 4F, height * .5F, UNIT_SIZE, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
        }
    }
}
