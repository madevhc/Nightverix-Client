package net.nightverix.runtime.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Aparta los módulos del chat: suben por encima de los mensajes y vuelven a su sitio al desaparecer. */
final class ChatClearance {
    private static final float GAP = 6F;
    private static final float SHIFT = GAP + 1F;
    private static final float SPEED = 14F;
    private static final int INPUT_BAR_HEIGHT = 16;

    private static final class Area {
        final float left;
        final float top;
        final float right;
        final float bottom;

        Area(float left, float top, float right, float bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        boolean touches(Area other) {
            return left < other.right + GAP && right + GAP > other.left
                    && top < other.bottom + GAP && bottom + GAP > other.top;
        }

        Area above(Area other) {
            return new Area(left, other.top - SHIFT - (bottom - top), right, other.top - SHIFT);
        }
    }

    private static final class Placed {
        final HudWidget widget;
        final Area area;

        Placed(HudWidget widget, Area area) {
            this.widget = widget;
            this.area = area;
        }
    }

    private final HudLayer hud;

    ChatClearance(HudLayer hud) {
        this.hud = hud;
    }

    void update(GameBridge game, float delta, int width, int height) {
        List<Area> blocked = chatAreas(game, width, height);
        List<Area> occupied = new ArrayList<>(blocked);
        for (Placed placed : widgetsFromBottom(width, height)) {
            Area original = placed.area;
            Area target = touchesAny(original, blocked) ? moveUp(original, occupied) : original;
            boolean fits = target.top >= 0F;
            if (target != original && fits) blocked.add(target);
            if (fits) occupied.add(target);

            HudWidget widget = placed.widget;
            widget.lift = Theme.approach(widget.lift, fits ? original.top - target.top : 0F, delta, SPEED);
            widget.presence = Theme.approach(widget.presence, fits ? 1F : 0F, delta, SPEED);
        }
    }

    private static List<Area> chatAreas(GameBridge game, int width, int height) {
        List<Area> areas = new ArrayList<>();
        int scale = game.interfaceScale;
        if (game.chatHeight > 0F) {
            float bottom = height - game.chatBottomMargin * scale;
            areas.add(new Area(0F, bottom - game.chatHeight * scale, game.chatWidth * scale, bottom));
        }
        if (game.chatOpen) areas.add(new Area(0F, height - INPUT_BAR_HEIGHT * scale, width, height));
        return areas;
    }

    private List<Placed> widgetsFromBottom(int width, int height) {
        List<Placed> placed = new ArrayList<>();
        for (RuntimeModule module : RuntimeModuleRegistry.ALL) {
            if (!hud.isShown(module, false)) continue;
            HudWidget widget = hud.widget(module);
            if (widget.isDrawnByGame()) continue;
            float scale = hud.scale(module, height);
            float left = hud.left(module, width, height);
            float top = hud.top(module, height);
            placed.add(new Placed(widget, new Area(left, top, left + widget.width * scale, top + widget.height * scale)));
        }
        placed.sort(Comparator.comparingDouble((Placed item) -> item.area.bottom).reversed());
        return placed;
    }

    private static Area moveUp(Area area, List<Area> occupied) {
        Area moved = area;
        for (int index = 0; index < occupied.size(); index++) {
            Area other = occupied.get(index);
            if (!moved.touches(other)) continue;
            moved = moved.above(other);
            index = -1;
        }
        return moved;
    }

    private static boolean touchesAny(Area area, List<Area> others) {
        for (Area other : others) {
            if (area.touches(other)) return true;
        }
        return false;
    }
}
