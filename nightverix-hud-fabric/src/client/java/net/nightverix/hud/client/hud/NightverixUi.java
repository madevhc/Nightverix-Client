package net.nightverix.hud.client.hud;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class NightverixUi {
    private static final Map<String, Motion> MOTION = new HashMap<>();
    private static long lastFrameNanos;

    private NightverixUi() {}

    public static void beginFrame() {
        long now = System.nanoTime();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
            return;
        }
        if (MOTION.size() > 240) {
            Iterator<Map.Entry<String, Motion>> iterator = MOTION.entrySet().iterator();
            while (iterator.hasNext()) {
                Motion motion = iterator.next().getValue();
                if (now - motion.lastTouched > 8_000_000_000L) iterator.remove();
            }
        }
        lastFrameNanos = now;
    }

    public static float animate(String id, boolean target) {
        long now = System.nanoTime();
        Motion motion = MOTION.computeIfAbsent(id, ignored -> new Motion(target ? 1.0F : 0.0F, now));
        float elapsedMs = Math.min(80.0F, (now - motion.lastTouched) / 1_000_000.0F);
        float speed = Math.min(1.0F, elapsedMs / 130.0F);
        motion.value += ((target ? 1.0F : 0.0F) - motion.value) * speed;
        motion.lastTouched = now;
        return motion.value;
    }

    public static float easeOut(float progress) {
        float p = Math.max(0.0F, Math.min(1.0F, progress));
        float inverse = 1.0F - p;
        return 1.0F - inverse * inverse * inverse;
    }

    public static int blend(int from, int to, float progress) {
        float p = Math.max(0.0F, Math.min(1.0F, progress));
        int a = Math.round(((from >>> 24) + ((to >>> 24) - (from >>> 24)) * p));
        int r = Math.round((((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * p));
        int g = Math.round((((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * p));
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * p);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void backdrop(DrawContext c, int width, int height) {
        c.fill(0, 0, width, height, 0x4E03040B);
        c.fillGradient(0, 0, width, height / 2, 0x160D0B20, 0x061C1736);
        c.fillGradient(0, height / 2, width, height, 0x081C1736, 0x3804030A);
    }
    public static void panel(DrawContext c, int x, int y, int w, int h) {
        HudStyle.fillRounded(c, x - 3, y + 5, w + 6, h + 3, 11, 0x42000000);
        NightverixSurface.draw(c, NightverixSurface.Kind.PANEL, x, y, w, h);
    }
    public static void text(DrawContext c, TextRenderer r, Object value, int x, int y, int color) {
        String s=value instanceof Text t ? t.getString() : String.valueOf(value);
        c.drawText(r,NightverixFonts.semibold(s),x,y,color,false);
    }
    public static void center(DrawContext c, TextRenderer r, Object value, int x, int y, int color) {
        String s=value instanceof Text t ? t.getString() : String.valueOf(value);
        Text t=NightverixFonts.semibold(s);
        c.drawText(r,t,x-r.getWidth(t)/2,y,color,false);
    }
    public static void button(DrawContext c, int x, int y, int w, int h, boolean hover, boolean primary) {
        float progress = animate("button:" + x + ':' + y + ':' + w + ':' + h + ':' + primary, hover);
        HudStyle.fillRounded(c, x + 1, y + 2, w, h, 6, 0x30000000);
        NightverixSurface.draw(c, primary ? NightverixSurface.Kind.PRIMARY_BUTTON : NightverixSurface.Kind.BUTTON, x, y, w, h);
        if (progress > 0.02F) {
            HudStyle.drawBorderRounded(c, x + 1, y + 1, w - 2, h - 2, 5,
                    blend(0x00FFFFFF, primary ? 0x32FFFFFF : 0x22A99DFF, progress));
        }
    }
    public static void card(DrawContext c, int x, int y, int w, int h, boolean active, boolean hover) {
        float progress = animate("card:" + x + ':' + y, hover);
        HudStyle.fillRounded(c, x, y + 2, w, h, 7, 0x2A000000);
        NightverixSurface.draw(c, NightverixSurface.Kind.CARD, x, y, w, h);
        if (progress > 0.02F) {
            HudStyle.drawBorderRounded(c, x + 1, y + 1, w - 2, h - 2, 6,
                    blend(0x00000000, 0x5E8170D0, progress));
        }
        if (active) c.fill(x + 12, y + 2, x + w - 12, y + 3, 0x4C9B89FF);
    }
    public static void switchControl(DrawContext c, int x, int y, int w, int h, boolean enabled, boolean hover) {
        float progress = animate("switch:" + x + ':' + y, hover);
        HudStyle.fillRounded(c,x,y,w,h,h/2,enabled ? blend(0xFF5E50B8, 0xFF7564DF, progress) : blend(0xFF2A2835, 0xFF373444, progress));
        HudStyle.drawBorderRounded(c,x,y,w,h,h/2,enabled ? blend(0xFF8176D5, 0xFFB0A6FF, progress) : 0xFF454153);
        int knob = h - 4;
        int knobX = enabled ? x + w - knob - 2 : x + 2;
        HudStyle.fillRounded(c,knobX,y+2,knob,knob,knob/2,enabled ? 0xFFFFFFFF : 0xFFAAA4B8);
    }
    public static void sectionRule(DrawContext c, int x, int y, int width) {
        c.fill(x,y,x+width,y+1,0x383F3B50);
    }

    private static final class Motion {
        float value;
        long lastTouched;

        Motion(float value, long lastTouched) {
            this.value = value;
            this.lastTouched = lastTouched;
        }
    }
    public static void icon(DrawContext c, String id, int x, int y, int color) {
        if (id.contains("fps") || id.contains("ping") || id.contains("cps")) {
            for(int i=0;i<3;i++) c.fill(x+i*5,y+12-i*4,x+i*5+3,y+16,color);
        } else if(id.contains("pointer") || id.contains("hitbox")) {
            c.fill(x+7,y,x+9,y+6,color);c.fill(x+7,y+10,x+9,y+16,color);
            c.fill(x,y+7,x+6,y+9,color);c.fill(x+10,y+7,x+16,y+9,color);
        } else if(id.contains("clock") || id.contains("cooldown")) {
            HudStyle.drawBorderRounded(c,x,y,16,16,7,color);c.fill(x+7,y+3,x+9,y+9,color);c.fill(x+8,y+8,x+13,y+10,color);
        } else if(id.contains("chat") || id.contains("scoreboard")) {
            HudStyle.drawBorderRounded(c,x,y+1,16,12,3,color);c.fill(x+3,y+12,x+5,y+16,color);
            c.fill(x+4,y+5,x+12,y+6,color);c.fill(x+4,y+8,x+10,y+9,color);
        } else if(id.contains("key")) {
            HudStyle.drawBorderRounded(c,x+5,y,6,6,2,color);
            for(int i=0;i<3;i++) HudStyle.drawBorderRounded(c,x+i*6,y+8,5,6,1,color);
        } else {
            HudStyle.drawBorderRounded(c,x+1,y+1,14,14,4,color);
            c.fill(x+5,y+5,x+11,y+7,color);c.fill(x+7,y+5,x+9,y+11,color);
        }
    }
}
