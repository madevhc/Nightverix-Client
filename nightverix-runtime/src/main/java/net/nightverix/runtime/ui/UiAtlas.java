package net.nightverix.runtime.ui;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

final class UiAtlas {
    static final int MEDIUM = 0;
    static final int BOLD = 1;
    static final float CAP_HEIGHT = .727F;

    private static final String RESOURCE = "/nightverix/ui-atlas.bin";
    private static final int CHARACTER_LIMIT = 0x2300;

    static final class Glyph {
        final float u0;
        final float v0;
        final float u1;
        final float v1;
        final float width;
        final float height;
        final float offsetX;
        final float offsetY;
        final float advance;

        Glyph(float u0, float v0, float u1, float v1, float width,
              float height, float offsetX, float offsetY, float advance) {
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.width = width;
            this.height = height;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.advance = advance;
        }
    }

    static final class Icon {
        final float u0;
        final float v0;
        final float u1;
        final float v1;
        final float paddingRatio;
        final float texels;

        Icon(float u0, float v0, float u1, float v1, float paddingRatio, float texels) {
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.paddingRatio = paddingRatio;
            this.texels = texels;
        }
    }

    final int width;
    final int height;
    final float em;
    final float spread;
    final byte[] pixels;
    final int logoSize;
    final byte[] logoPixels;

    private final Glyph[][] glyphs = new Glyph[2][CHARACTER_LIMIT];
    private final Map<String, Icon> icons = new HashMap<>();

    static UiAtlas load() {
        try (InputStream resource = UiAtlas.class.getResourceAsStream(RESOURCE)) {
            if (resource == null) throw new IOException("Falta " + RESOURCE);
            return new UiAtlas(new DataInputStream(new BufferedInputStream(new GZIPInputStream(resource), 1 << 16)));
        } catch (IOException failure) {
            throw new IllegalStateException("No se pudo leer el atlas de la interfaz", failure);
        }
    }

    private UiAtlas(DataInputStream input) throws IOException {
        width = input.readInt();
        height = input.readInt();
        em = input.readFloat();
        spread = input.readFloat();

        int glyphCount = input.readInt();
        for (int index = 0; index < glyphCount; index++) {
            int font = input.readUnsignedByte();
            int character = input.readUnsignedShort();
            int x = input.readUnsignedShort();
            int y = input.readUnsignedShort();
            int glyphWidth = input.readUnsignedShort();
            int glyphHeight = input.readUnsignedShort();
            float offsetX = input.readFloat();
            float offsetY = input.readFloat();
            float advance = input.readFloat();
            glyphs[font][character] = new Glyph((float) x / width, (float) y / height,
                    (float) (x + glyphWidth) / width, (float) (y + glyphHeight) / height,
                    glyphWidth / em, glyphHeight / em, offsetX, offsetY, advance);
        }

        int iconCount = input.readInt();
        for (int index = 0; index < iconCount; index++) {
            byte[] name = bytes(input, input.readUnsignedShort());
            int x = input.readUnsignedShort();
            int y = input.readUnsignedShort();
            int size = input.readUnsignedShort();
            icons.put(new String(name, StandardCharsets.UTF_8),
                    new Icon((float) x / width, (float) y / height, (float) (x + size) / width,
                            (float) (y + size) / height, spread / (size - 2 * spread), size - 2 * spread));
        }

        pixels = bytes(input, width * height);
        logoSize = input.readInt();
        logoPixels = bytes(input, logoSize * logoSize * 4);
    }

    private static byte[] bytes(DataInputStream input, int length) throws IOException {
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        return bytes;
    }

    Glyph glyph(int font, char character) {
        Glyph glyph = character < CHARACTER_LIMIT ? glyphs[font][character] : null;
        return glyph != null ? glyph : glyphs[font]['?'];
    }

    Icon icon(String name) {
        Icon icon = icons.get(name);
        if (icon == null) throw new IllegalArgumentException("Icono desconocido: " + name);
        return icon;
    }

    float textWidth(String text, float size, int font) {
        float total = 0F;
        for (int index = 0; index < text.length(); index++) total += glyph(font, text.charAt(index)).advance;
        return total * size;
    }
}
