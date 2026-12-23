package net.nightverix.runtime.ui;

final class Theme {
    static final int BACKGROUND = 0xE60C0D14;
    static final int SIDEBAR = 0x59050609;
    static final int SURFACE = 0x0FFFFFFF;
    static final int SURFACE_HOVER = 0x1CFFFFFF;
    static final int LINE = 0x17FFFFFF;
    static final int TRACK = 0x26FFFFFF;
    static final int TEXT = 0xFFF3F4F8;
    static final int TEXT_SOFT = 0xFFA5A8B8;
    static final int TEXT_FAINT = 0xFF6E7285;
    static final int WHITE = 0xFFFFFFFF;
    static final int GOOD = 0xFF4ADE97;
    static final int WARNING = 0xFFFFC857;
    static final int DANGER = 0xFFFF6B81;
    static final int CHIP = 0xB30B0C12;

    static final int[] ACCENTS = {0xFF5B7CFF, 0xFF8B6CFF, 0xFFFF6FB1, 0xFFFF7A59, 0xFFFFC145, 0xFF3DD598, 0xFF35C8F0, 0xFFE8EAF2};
    static final int[] ACCENT_PAIRS = {0xFF8A6BFF, 0xFFC26BFF, 0xFFB66BFF, 0xFFFF5B8A, 0xFFFF8F45, 0xFF35C8F0, 0xFF5B7CFF, 0xFFB9BDD0};

    private Theme() {
    }

    static int accent() {
        return ACCENTS[RuntimeModuleRegistry.settings().accent];
    }

    static int accentPair() {
        return ACCENT_PAIRS[RuntimeModuleRegistry.settings().accent];
    }

    static int onAccent() {
        int color = accent();
        float luminance = .299F * (color >> 16 & 255) + .587F * (color >> 8 & 255) + .114F * (color & 255);
        return luminance > 165F ? 0xFF12131A : WHITE;
    }

    static int alpha(int color, float alpha) {
        return color & 0x00FFFFFF | Math.round(Math.max(0F, Math.min(1F, alpha)) * 255F) << 24;
    }

    static int mix(int from, int to, float amount) {
        float t = Math.max(0F, Math.min(1F, amount));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 255;
            int b = to >>> shift & 255;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    static float approach(float current, float target, float delta, float speed) {
        float next = current + (target - current) * (1F - (float) Math.exp(-delta * speed));
        return Math.abs(target - next) < .002F ? target : next;
    }

    static int health(float ratio) {
        return ratio > .5F ? GOOD : ratio > .2F ? WARNING : DANGER;
    }
}
