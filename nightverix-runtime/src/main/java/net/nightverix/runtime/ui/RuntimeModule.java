package net.nightverix.runtime.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RuntimeModule {
    enum Category {
        HUD("HUD", "monitor"),
        COMBAT("Combate", "swords"),
        VISUAL("Visual", "eye"),
        GAME("Juego", "gamepad-2");

        final String label;
        final String icon;

        Category(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    static final float MINIMUM_SCALE = .6F;
    static final float MAXIMUM_SCALE = 2F;

    public final String id;
    public final String name;
    final String description;
    final String icon;
    final Category category;
    final boolean available;
    final boolean positionable;
    final float defaultX;
    final float defaultY;
    final List<ModuleOption> options = new ArrayList<>();
    public boolean enabled;
    float x;
    float y;
    float scale = 1F;
    boolean background = true;
    float toggleProgress;
    float hoverProgress;

    RuntimeModule(String id, String name, String description, String icon, Category category,
                  boolean available, boolean enabled, float defaultX, float defaultY) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.category = category;
        this.available = available;
        this.enabled = enabled;
        this.positionable = defaultX >= 0F;
        this.defaultX = defaultX;
        this.defaultY = defaultY;
        resetAppearance();
    }

    RuntimeModule with(ModuleOption... added) {
        options.addAll(Arrays.asList(added));
        return this;
    }

    boolean option(String optionId) {
        for (ModuleOption option : options) {
            if (option.id.equals(optionId)) return option.enabled;
        }
        throw new IllegalArgumentException(id + " no tiene la opción " + optionId);
    }

    boolean isActive() {
        return enabled && available;
    }

    void resetAppearance() {
        x = defaultX;
        y = defaultY;
        scale = 1F;
        background = true;
    }

    void resetOptions() {
        options.forEach(ModuleOption::reset);
    }

    float legacyX() {
        return .12F + ((id.hashCode() & 0x7fffffff) % 72) / 100F;
    }

    float legacyY() {
        return .14F + (((id.hashCode() & 0x7fffffff) / 79) % 66) / 100F;
    }
}
