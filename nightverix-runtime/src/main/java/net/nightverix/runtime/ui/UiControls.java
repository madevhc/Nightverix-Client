package net.nightverix.runtime.ui;

import java.util.HashMap;
import java.util.Map;

final class UiControls {
    static final float TOGGLE_WIDTH = 34F;
    static final float TOGGLE_HEIGHT = 20F;

    private final UiCanvas canvas;
    private final UiInput input;
    private final Map<String, Float> hover = new HashMap<>();
    private String draggedSlider;

    UiControls(UiCanvas canvas, UiInput input) {
        this.canvas = canvas;
        this.input = input;
    }

    float hover(String id, boolean active) {
        float value = Theme.approach(hover.getOrDefault(id, 0F), active ? 1F : 0F, input.delta, 16F);
        hover.put(id, value);
        return value;
    }

    void toggle(float x, float y, float progress) {
        canvas.gradient(x, y, TOGGLE_WIDTH, TOGGLE_HEIGHT, TOGGLE_HEIGHT * .5F,
                Theme.mix(0xFF2A2C38, Theme.accent(), progress), Theme.mix(0xFF2A2C38, Theme.accentPair(), progress));
        float knob = 14F;
        float knobX = x + 3F + progress * (TOGGLE_WIDTH - knob - 6F);
        canvas.shadow(knobX, y + 4F, knob, knob, knob * .5F, 3F, 0x40000000);
        canvas.fill(knobX, y + 3F, knob, knob, knob * .5F, Theme.mix(0xFF9094A6, Theme.onAccent(), progress));
    }

    boolean button(String id, String icon, String label, float x, float y, float width, float height, boolean primary) {
        boolean inside = input.inside(x, y, width, height);
        float amount = hover(id, inside);
        if (primary) {
            canvas.shadow(x, y + 3F, width, height, 10F, 12F, Theme.alpha(Theme.accent(), .22F + .16F * amount));
            canvas.gradient(x, y, width, height, 10F, Theme.mix(Theme.accent(), Theme.WHITE, amount * .1F),
                    Theme.mix(Theme.accentPair(), Theme.WHITE, amount * .1F));
        } else {
            canvas.fill(x, y, width, height, 10F, Theme.mix(Theme.SURFACE, Theme.SURFACE_HOVER, amount));
            canvas.border(x, y, width, height, 10F, 1F, Theme.LINE);
        }
        int color = primary ? Theme.onAccent() : Theme.TEXT;
        float textWidth = canvas.textWidth(label, 13F, UiAtlas.BOLD);
        float iconSpace = icon == null ? 0F : 23F;
        float start = x + (width - textWidth - iconSpace) * .5F;
        if (icon != null) canvas.icon(icon, start, y + height * .5F - 7.5F, 15F, color);
        canvas.text(label, start + iconSpace, y + height * .5F, 13F, UiAtlas.BOLD, color);
        return inside && input.pressed;
    }

    boolean iconButton(String id, String icon, float x, float y, float size) {
        boolean inside = input.inside(x, y, size, size);
        float amount = hover(id, inside);
        canvas.fill(x, y, size, size, 9F, Theme.mix(Theme.SURFACE, Theme.SURFACE_HOVER, amount));
        float iconSize = size * .5F;
        canvas.icon(icon, x + (size - iconSize) * .5F, y + (size - iconSize) * .5F, iconSize,
                Theme.mix(Theme.TEXT_SOFT, Theme.WHITE, amount));
        return inside && input.pressed;
    }

    float slider(String id, float x, float y, float width, float value, float minimum, float maximum) {
        float height = 24F;
        boolean inside = input.inside(x - 8F, y, width + 16F, height);
        if (inside && input.pressed) draggedSlider = id;
        boolean dragging = id.equals(draggedSlider);
        if (dragging) {
            float ratio = Math.max(0F, Math.min(1F, (input.x - x) / width));
            value = minimum + Math.round(ratio * (maximum - minimum) * 20F) / 20F;
            if (!input.down) draggedSlider = null;
        }
        float amount = hover(id, inside || dragging);
        float ratio = (value - minimum) / (maximum - minimum);
        float center = y + height * .5F;
        canvas.fill(x, center - 2.5F, width, 5F, 2.5F, Theme.TRACK);
        canvas.gradient(x, center - 2.5F, Math.max(5F, width * ratio), 5F, 2.5F, Theme.accent(), Theme.accentPair());
        float knob = 14F + amount * 2F;
        canvas.shadow(x + width * ratio - knob * .5F, center - knob * .5F + 1F, knob, knob, knob * .5F, 4F, 0x66000000);
        canvas.fill(x + width * ratio - knob * .5F, center - knob * .5F, knob, knob, knob * .5F, Theme.WHITE);
        return value;
    }

    void release() {
        draggedSlider = null;
    }

    float paragraph(String text, float x, float firstCenter, float width, float size, float lineHeight, int color) {
        float center = firstCenter;
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && canvas.textWidth(candidate, size, UiAtlas.MEDIUM) > width) {
                canvas.text(line.toString(), x, center, size, UiAtlas.MEDIUM, color);
                center += lineHeight;
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(candidate);
            }
        }
        canvas.text(line.toString(), x, center, size, UiAtlas.MEDIUM, color);
        return center;
    }
}
