package net.nightverix.runtime.ui;

/** Un ajuste de sí o no dentro de un módulo. */
final class ModuleOption {
    final String id;
    final String label;
    final String hint;
    private final boolean enabledByDefault;
    boolean enabled;

    ModuleOption(String id, String label, String hint, boolean enabledByDefault) {
        this.id = id;
        this.label = label;
        this.hint = hint;
        this.enabledByDefault = enabledByDefault;
        enabled = enabledByDefault;
    }

    void reset() {
        enabled = enabledByDefault;
    }
}
