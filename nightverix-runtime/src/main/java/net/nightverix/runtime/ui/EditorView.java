package net.nightverix.runtime.ui;

import java.util.List;
import java.util.stream.Collectors;

final class EditorView {
    private static final float SNAP_DISTANCE = 7F;
    private static final float TOOLBAR_WIDTH = 196F;
    private static final float TOOLBAR_HEIGHT = 38F;

    private final UiCanvas canvas;
    private final UiInput input;
    private final UiControls controls;
    private final HudLayer hud;
    private RuntimeModule dragged;
    private RuntimeModule selected;
    private float grabX;
    private float grabY;
    private float guideX = -1F;
    private float guideY = -1F;

    EditorView(UiCanvas canvas, UiInput input, HudLayer hud) {
        this.canvas = canvas;
        this.input = input;
        this.hud = hud;
        this.controls = new UiControls(canvas, input);
    }

    void open() {
        dragged = null;
        selected = null;
    }

    boolean draw(int width, int height) {
        float unit = Math.max(.8F, height / 720F);
        float mouseX = input.x;
        float mouseY = input.y;
        canvas.fill(0F, 0F, width, height, 0F, 0x73050609);
        canvas.fill(Math.round(width * .5F), 0F, 1F, height, 0F, 0x1AFFFFFF);
        canvas.fill(0F, Math.round(height * .5F), width, 1F, 0F, 0x1AFFFFFF);

        boolean finished = banner(width, height, unit);
        boolean toolbarUsed = selected != null && dragged == null && toolbar(width, height, unit);
        input.x = mouseX;
        input.y = mouseY;

        List<RuntimeModule> modules = RuntimeModuleRegistry.ALL.stream()
                .filter(module -> hud.isShown(module, true)).collect(Collectors.toList());
        RuntimeModule hovered = null;
        for (int index = modules.size() - 1; index >= 0 && hovered == null; index--) {
            RuntimeModule module = modules.get(index);
            if (contains(module, width, height)) hovered = module;
        }
        if (input.pressed && !toolbarUsed && !finished) {
            selected = hovered;
            dragged = hovered;
            if (dragged != null) {
                grabX = input.x - hud.left(dragged, width, height);
                grabY = input.y - hud.top(dragged, height);
            }
        }
        guideX = -1F;
        guideY = -1F;
        if (dragged != null) {
            if (input.down) drag(modules, width, height, unit);
            else {
                dragged = null;
                RuntimeModuleRegistry.markDirty();
            }
        }
        if (hovered != null && input.scroll != 0F) {
            resize(hovered, input.scroll * .05F, width, height);
            selected = hovered;
        }

        hud.draw(width, height, true);
        for (RuntimeModule module : modules) outline(module, module == hovered, width, height);
        if (guideX >= 0F) canvas.fill(Math.round(guideX), 0F, 1F, height, 0F, Theme.accent());
        if (guideY >= 0F) canvas.fill(0F, Math.round(guideY), width, 1F, 0F, Theme.accent());
        if (selected != null && dragged == null) toolbarSurface(width, height, unit);
        input.x = mouseX;
        input.y = mouseY;
        return finished;
    }

    private boolean contains(RuntimeModule module, int width, int height) {
        float scale = hud.scale(module, height);
        HudWidget widget = hud.widget(module);
        float slack = 4F;
        return input.inside(hud.left(module, width, height) - slack, hud.top(module, height) - slack,
                widget.width * scale + 2F * slack, widget.height * scale + 2F * slack);
    }

    private void outline(RuntimeModule module, boolean hovered, int width, int height) {
        float scale = hud.scale(module, height);
        HudWidget widget = hud.widget(module);
        boolean active = module == selected || module == dragged;
        int color = active ? Theme.accent() : hovered ? 0x99FFFFFF : 0x40FFFFFF;
        canvas.border(hud.left(module, width, height) - 3F, hud.top(module, height) - 3F,
                widget.width * scale + 6F, widget.height * scale + 6F, 9F * scale, active ? 2F : 1F, color);
    }

    private void drag(List<RuntimeModule> modules, int width, int height, float unit) {
        HudWidget widget = hud.widget(dragged);
        float scale = hud.scale(dragged, height);
        float boxWidth = widget.width * scale;
        float boxHeight = widget.height * scale;
        float x = input.x - grabX;
        float y = input.y - grabY;
        float reach = SNAP_DISTANCE * unit;

        float bestX = reach;
        float bestY = reach;
        float snappedX = x;
        float snappedY = y;
        float[] ownX = {0F, boxWidth * .5F, boxWidth};
        float[] ownY = {0F, boxHeight * .5F, boxHeight};
        for (RuntimeModule other : modules) {
            boolean screen = other == dragged;
            float left = screen ? HudLayer.MARGIN : hud.left(other, width, height);
            float top = screen ? HudLayer.MARGIN : hud.top(other, height);
            float otherWidth = screen ? width - 2F * HudLayer.MARGIN : hud.widget(other).width * hud.scale(other, height);
            float otherHeight = screen ? height - 2F * HudLayer.MARGIN : hud.widget(other).height * hud.scale(other, height);
            for (int edge = 0; edge < 3; edge++) {
                float targetX = left + otherWidth * edge * .5F;
                float targetY = top + otherHeight * edge * .5F;
                float distanceX = Math.abs(x + ownX[edge] - targetX);
                float distanceY = Math.abs(y + ownY[edge] - targetY);
                if (distanceX < bestX) {
                    bestX = distanceX;
                    snappedX = targetX - ownX[edge];
                    guideX = targetX;
                }
                if (distanceY < bestY) {
                    bestY = distanceY;
                    snappedY = targetY - ownY[edge];
                    guideY = targetY;
                }
            }
        }
        place(dragged, snappedX, snappedY, width, height);
    }

    private void place(RuntimeModule module, float left, float top, int width, int height) {
        HudWidget widget = hud.widget(module);
        float scale = hud.scale(module, height);
        module.x = fraction(left, width - 2F * HudLayer.MARGIN - widget.width * scale);
        module.y = fraction(top, height - 2F * HudLayer.MARGIN - widget.height * scale);
    }

    private static float fraction(float position, float free) {
        return free <= 1F ? .5F : Math.max(0F, Math.min(1F, (position - HudLayer.MARGIN) / free));
    }

    private void resize(RuntimeModule module, float amount, int width, int height) {
        HudWidget widget = hud.widget(module);
        float before = hud.scale(module, height);
        float centerX = hud.left(module, width, height) + widget.width * before * .5F;
        float centerY = hud.top(module, height) + widget.height * before * .5F;
        module.scale = Math.max(RuntimeModule.MINIMUM_SCALE, Math.min(RuntimeModule.MAXIMUM_SCALE, module.scale + amount));
        float after = hud.scale(module, height);
        place(module, centerX - widget.width * after * .5F, centerY - widget.height * after * .5F, width, height);
        RuntimeModuleRegistry.markDirty();
    }

    private boolean banner(int width, int height, float unit) {
        float bannerWidth = 440F;
        float bannerHeight = 58F;
        float left = (width - bannerWidth * unit) * .5F;
        float top = height * .64F;
        canvas.transform(unit, left, top);
        input.convert(unit, left, top);
        canvas.shadow(0F, 6F, bannerWidth, bannerHeight, 16F, 22F, 0x80000000);
        canvas.fill(0F, 0F, bannerWidth, bannerHeight, 16F, 0xF0101118);
        canvas.border(0F, 0F, bannerWidth, bannerHeight, 16F, 1F, Theme.LINE);
        canvas.text("Editar HUD", 20F, 22F, 14F, UiAtlas.BOLD, Theme.TEXT);
        canvas.text("Arrastra para mover · Rueda del ratón: tamaño", 20F, 39F, 11.5F, UiAtlas.MEDIUM, Theme.TEXT_SOFT);
        boolean finished = controls.button("done", null, "Listo", bannerWidth - 96F, 11F, 84F, 36F, true);
        canvas.transform(1F, 0F, 0F);
        return finished;
    }

    private float toolbarLeft(int width, int height, float unit) {
        float center = hud.left(selected, width, height) + hud.widget(selected).width * hud.scale(selected, height) * .5F;
        float left = center - TOOLBAR_WIDTH * unit * .5F;
        return Math.max(HudLayer.MARGIN, Math.min(width - TOOLBAR_WIDTH * unit - HudLayer.MARGIN, left));
    }

    private float toolbarTop(int height, float unit) {
        float top = hud.top(selected, height);
        float bottom = top + hud.widget(selected).height * hud.scale(selected, height) + 10F * unit;
        return bottom + TOOLBAR_HEIGHT * unit > height ? top - (TOOLBAR_HEIGHT + 10F) * unit : bottom;
    }

    private boolean toolbar(int width, int height, float unit) {
        float left = toolbarLeft(width, height, unit);
        float top = toolbarTop(height, unit);
        if (!input.pressed || !input.inside(left, top, TOOLBAR_WIDTH * unit, TOOLBAR_HEIGHT * unit)) return false;
        float x = (input.x - left) / unit;
        if (x < 38F) resize(selected, -.1F, width, height);
        else if (x > 82F && x < 120F) resize(selected, .1F, width, height);
        else if (x >= 120F && x < 158F) {
            selected.background = !selected.background;
            RuntimeModuleRegistry.markDirty();
        } else if (x >= 158F) {
            RuntimeModuleRegistry.toggle(selected);
            selected = null;
        }
        return true;
    }

    private void toolbarSurface(int width, int height, float unit) {
        float left = toolbarLeft(width, height, unit);
        float top = toolbarTop(height, unit);
        canvas.transform(unit, left, top);
        input.convert(unit, left, top);
        canvas.shadow(0F, 4F, TOOLBAR_WIDTH, TOOLBAR_HEIGHT, 12F, 14F, 0x80000000);
        canvas.fill(0F, 0F, TOOLBAR_WIDTH, TOOLBAR_HEIGHT, 12F, 0xF5101118);
        canvas.border(0F, 0F, TOOLBAR_WIDTH, TOOLBAR_HEIGHT, 12F, 1F, 0x24FFFFFF);
        highlight(4F);
        canvas.textCentered("–", 19F, 19F, 16F, UiAtlas.BOLD, Theme.TEXT);
        canvas.textCentered(Math.round(selected.scale * 100F) + "%", 60F, 19F, 11.5F, UiAtlas.BOLD, Theme.TEXT);
        highlight(86F);
        canvas.textCentered("+", 101F, 19F, 16F, UiAtlas.BOLD, Theme.TEXT);
        highlight(124F);
        canvas.icon("box", 131.5F, 11.5F, 15F, selected.background ? Theme.accent() : Theme.TEXT_FAINT);
        highlight(162F);
        canvas.icon("x", 169.5F, 11.5F, 15F, Theme.DANGER);
        canvas.transform(1F, 0F, 0F);
    }

    private void highlight(float x) {
        if (input.inside(x, 4F, 30F, 30F)) canvas.fill(x, 4F, 30F, 30F, 8F, Theme.SURFACE_HOVER);
    }
}
