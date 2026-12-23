package net.nightverix.hud.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

public final class NightverixSurface {
    private static final Identifier ATLAS = Identifier.of("nightverix-hud", "dynamic/ui_surfaces");
    private static final int TILE = 32;
    private static final int SLICE = 8;
    private static final int ATLAS_WIDTH = TILE * Kind.values().length;
    private static boolean registered;

    private NightverixSurface() {
    }

    public enum Kind {
        PANEL,
        CARD,
        BUTTON,
        PRIMARY_BUTTON
    }

    public static void draw(DrawContext context, Kind kind, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        ensureRegistered();

        if (width < SLICE * 2 || height < SLICE * 2) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, 0.0F, 0.0F,
                    width, height, TILE, TILE, ATLAS_WIDTH, TILE, -1);
            return;
        }

        int u = kind.ordinal() * TILE;
        int middleWidth = width - SLICE * 2;
        int middleHeight = height - SLICE * 2;

        piece(context, x, y, u, 0, SLICE, SLICE);
        piece(context, x + SLICE, y, u + SLICE, 0, middleWidth, SLICE, TILE - SLICE * 2, SLICE);
        piece(context, x + width - SLICE, y, u + TILE - SLICE, 0, SLICE, SLICE);

        piece(context, x, y + SLICE, u, SLICE, SLICE, middleHeight, SLICE, TILE - SLICE * 2);
        piece(context, x + SLICE, y + SLICE, u + SLICE, SLICE, middleWidth, middleHeight,
                TILE - SLICE * 2, TILE - SLICE * 2);
        piece(context, x + width - SLICE, y + SLICE, u + TILE - SLICE, SLICE, SLICE, middleHeight,
                SLICE, TILE - SLICE * 2);

        piece(context, x, y + height - SLICE, u, TILE - SLICE, SLICE, SLICE);
        piece(context, x + SLICE, y + height - SLICE, u + SLICE, TILE - SLICE, middleWidth, SLICE,
                TILE - SLICE * 2, SLICE);
        piece(context, x + width - SLICE, y + height - SLICE, u + TILE - SLICE, TILE - SLICE, SLICE, SLICE);
    }

    private static void piece(DrawContext context, int x, int y, int u, int v, int width, int height) {
        piece(context, x, y, u, v, width, height, width, height);
    }

    private static void piece(DrawContext context, int x, int y, int u, int v, int width, int height,
                              int sourceWidth, int sourceHeight) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, (float) u, (float) v,
                width, height, sourceWidth, sourceHeight, ATLAS_WIDTH, TILE, -1);
    }

    private static void ensureRegistered() {
        if (registered) return;
        NativeImage image = new NativeImage(ATLAS_WIDTH, TILE, false);
        for (Kind kind : Kind.values()) {
            paintTile(image, kind.ordinal() * TILE, kind);
        }
        MinecraftClient.getInstance().getTextureManager().registerTexture(ATLAS,
                new NativeImageBackedTexture(() -> "nightverix-ui-surfaces", image));
        registered = true;
    }

    private static void paintTile(NativeImage image, int originX, Kind kind) {
        int radius = kind == Kind.PANEL ? 8 : 6;
        int fill = switch (kind) {
            case PANEL -> 0xE6141521;
            case CARD -> 0xEA201E2D;
            case BUTTON -> 0xF0201F2A;
            case PRIMARY_BUTTON -> 0xFF6252CF;
        };
        int border = switch (kind) {
            case PANEL -> 0xFF5A536D;
            case CARD -> 0xFF484358;
            case BUTTON -> 0xFF4B465D;
            case PRIMARY_BUTTON -> 0xFF9387F3;
        };
        int shine = switch (kind) {
            case PANEL -> 0x3DFFFFFF;
            case CARD -> 0x26FFFFFF;
            case BUTTON -> 0x20FFFFFF;
            case PRIMARY_BUTTON -> 0x28FFFFFF;
        };

        for (int y = 0; y < TILE; y++) {
            for (int x = 0; x < TILE; x++) {
                int distance = roundedDistance(x, y, radius);
                if (distance < 0) continue;
                int color = distance == 0 ? border : fill;
                if (distance > 0 && y <= 2) color = composite(color, shine);
                image.setColorArgb(originX + x, y, color);
            }
        }
    }

    private static int roundedDistance(int x, int y, int radius) {
        int edgeX = Math.min(x, TILE - 1 - x);
        int edgeY = Math.min(y, TILE - 1 - y);
        if (edgeX >= radius || edgeY >= radius) return Math.min(edgeX, edgeY) == 0 ? 0 : 1;
        float cx = radius - 0.5F;
        float cy = radius - 0.5F;
        float dx = cx - edgeX;
        float dy = cy - edgeY;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance > radius + 0.25F) return -1;
        return distance >= radius - 1.2F ? 0 : 1;
    }

    private static int composite(int base, int overlay) {
        int alpha = overlay >>> 24;
        int inverse = 255 - alpha;
        int r = ((((base >>> 16) & 255) * inverse) + (((overlay >>> 16) & 255) * alpha)) / 255;
        int g = ((((base >>> 8) & 255) * inverse) + (((overlay >>> 8) & 255) * alpha)) / 255;
        int b = (((base & 255) * inverse) + ((overlay & 255) * alpha)) / 255;
        return (base & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
