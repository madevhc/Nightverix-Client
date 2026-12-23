package net.nightverix.runtime.ui;

import net.nightverix.runtime.Streams;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

final class UiCanvas {
    private static final int FLOATS_PER_VERTEX = 9;
    private static final int STRIDE = FLOATS_PER_VERTEX * Float.BYTES + 4;
    private static final int MAX_QUADS = 6_000;
    private static final int BLUR_DIVISOR = 4;
    private static final int BLUR_PASSES = 3;
    private static final int LOG_LIMIT = 8_192;

    private static final float FILL = 0F;
    private static final float BORDER = 1F;
    private static final float SHADOW = 2F;
    private static final float GLYPH = 3F;
    private static final float LOGO = 4F;
    private static final float GLASS = 5F;

    final UiAtlas atlas = UiAtlas.load();

    private final ByteBuffer vertices = BufferUtils.createByteBuffer(MAX_QUADS * 6 * STRIDE);
    private final int[] blurTextures = new int[2];
    private final int[] blurFramebuffers = new int[2];
    private int program;
    private int blurProgram;
    private int vertexArray;
    private int emptyVertexArray;
    private int vertexBuffer;
    private int viewportUniform;
    private int directionUniform;
    private int atlasTexture;
    private int logoTexture;
    private int blurWidth;
    private int blurHeight;
    private int width;
    private int height;
    private float scale = 1F;
    private float originX;
    private float originY;
    private float opacity = 1F;
    private boolean clipping;

    void initialize(GlState state) {
        program = link("ui");
        blurProgram = link("blur");
        viewportUniform = GL20.glGetUniformLocation(program, "viewport");
        directionUniform = GL20.glGetUniformLocation(blurProgram, "direction");
        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "atlas"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "logo"), 1);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "backdrop"), 2);
        GL20.glUseProgram(blurProgram);
        GL20.glUniform1i(GL20.glGetUniformLocation(blurProgram, "source"), 2);

        emptyVertexArray = GL30.glGenVertexArrays();
        vertexArray = GL30.glGenVertexArrays();
        vertexBuffer = GL15.glGenBuffers();
        GL30.glBindVertexArray(vertexArray);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexBuffer);
        attribute(0, 2, GL11.GL_FLOAT, false, 0);
        attribute(1, 2, GL11.GL_FLOAT, false, 8);
        attribute(2, 2, GL11.GL_FLOAT, false, 16);
        attribute(3, 3, GL11.GL_FLOAT, false, 24);
        attribute(4, 4, GL11.GL_UNSIGNED_BYTE, true, 36);

        state.beginUpload();
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        atlasTexture = texture(GL30.GL_R8, atlas.width, atlas.height, GL11.GL_RED, atlas.pixels);
        logoTexture = texture(GL11.GL_RGBA8, atlas.logoSize, atlas.logoSize, GL11.GL_RGBA, atlas.logoPixels);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        state.endUpload();
    }

    void begin(int framebufferWidth, int framebufferHeight) {
        width = framebufferWidth;
        height = framebufferHeight;
        bindUiState();
        transform(1F, 0F, 0F);
        opacity = 1F;
        clipping = false;
    }

    void end() {
        flush();
    }

    void transform(float newScale, float x, float y) {
        scale = newScale;
        originX = x;
        originY = y;
    }

    void nested(float innerScale, float x, float y, Runnable drawing) {
        float previousScale = scale;
        float previousX = originX;
        float previousY = originY;
        transform(previousScale * innerScale, previousX + x * previousScale, previousY + y * previousScale);
        drawing.run();
        transform(previousScale, previousX, previousY);
    }

    void opacity(float value) {
        opacity = Math.max(0F, Math.min(1F, value));
    }

    void clip(float x, float y, float clipWidth, float clipHeight) {
        flush();
        clipping = true;
        int left = Math.round(originX + x * scale);
        int top = Math.round(originY + y * scale);
        int right = Math.round(originX + (x + clipWidth) * scale);
        int bottom = Math.round(originY + (y + clipHeight) * scale);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left, height - bottom, Math.max(0, right - left), Math.max(0, bottom - top));
    }

    void clearClip() {
        if (!clipping) return;
        flush();
        clipping = false;
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    void fill(float x, float y, float boxWidth, float boxHeight, float radius, int color) {
        box(FILL, x, y, boxWidth, boxHeight, radius, 0F, 1F, color, color);
    }

    void gradient(float x, float y, float boxWidth, float boxHeight, float radius, int left, int right) {
        box(FILL, x, y, boxWidth, boxHeight, radius, 0F, 1F, left, right);
    }

    void border(float x, float y, float boxWidth, float boxHeight, float radius, float thickness, int color) {
        box(BORDER, x, y, boxWidth, boxHeight, radius, Math.max(1F, thickness * scale), 1F, color, color);
    }

    void shadow(float x, float y, float boxWidth, float boxHeight, float radius, float blur, int color) {
        box(SHADOW, x, y, boxWidth, boxHeight, radius, blur * scale, blur * scale, color, color);
    }

    void glass(float x, float y, float boxWidth, float boxHeight, float radius, int tint) {
        float previous = opacity;
        opacity = 1F;
        box(GLASS, x, y, boxWidth, boxHeight, radius, previous, 1F, tint, tint);
        opacity = previous;
    }

    void icon(String name, float x, float y, float size, int color) {
        UiAtlas.Icon icon = atlas.icon(name);
        float padding = size * icon.paddingRatio;
        float range = 2F * atlas.spread * size * scale / icon.texels;
        texturedQuad(GLYPH, x - padding, y - padding, size + 2F * padding, size + 2F * padding,
                icon.u0, icon.v0, icon.u1, icon.v1, range, color);
    }

    void logo(float x, float y, float size) {
        texturedQuad(LOGO, x, y, size, size, 0F, 0F, 1F, 1F, 0F, 0xFFFFFFFF);
    }

    float text(String text, float x, float centerY, float size, int font, int color) {
        float baseline = centerY + UiAtlas.CAP_HEIGHT * size * .5F;
        float range = Math.max(1.6F, 2F * atlas.spread * size * scale / atlas.em);
        float cursor = x;
        for (int index = 0; index < text.length(); index++) {
            UiAtlas.Glyph glyph = atlas.glyph(font, text.charAt(index));
            if (glyph.width > 0F) {
                texturedQuad(GLYPH, cursor + glyph.offsetX * size, baseline + glyph.offsetY * size,
                        glyph.width * size, glyph.height * size,
                        glyph.u0, glyph.v0, glyph.u1, glyph.v1, range, color);
            }
            cursor += glyph.advance * size;
        }
        return cursor;
    }

    void textCentered(String text, float centerX, float centerY, float size, int font, int color) {
        text(text, centerX - textWidth(text, size, font) * .5F, centerY, size, font, color);
    }

    void textRight(String text, float right, float centerY, float size, int font, int color) {
        text(text, right - textWidth(text, size, font), centerY, size, font, color);
    }

    float textWidth(String text, float size, int font) {
        return atlas.textWidth(text, size, font);
    }

    String fit(String text, float maximumWidth, float size, int font) {
        if (textWidth(text, size, font) <= maximumWidth) return text;
        int length = text.length();
        while (length > 1 && textWidth(text.substring(0, length) + "…", size, font) > maximumWidth) length--;
        return text.substring(0, length).replaceAll("\\s+$", "") + "…";
    }

    void line(float x0, float y0, float x1, float y1, float thickness, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < .001F || !reserve()) return;
        float halfX = length * .5F * scale;
        float halfY = Math.max(.5F, thickness * .5F * scale);
        float extentX = halfX + 1F;
        float extentY = halfY + 1F;
        float ux = dx / length;
        float uy = dy / length;
        float centerX = originX + (x0 + x1) * .5F * scale;
        float centerY = originY + (y0 + y1) * .5F * scale;
        int packed = pack(color);
        for (int corner : QUAD_CORNERS) {
            float lx = (corner & 1) == 0 ? -extentX : extentX;
            float ly = (corner & 2) == 0 ? -extentY : extentY;
            vertex(centerX + ux * lx - uy * ly, centerY + uy * lx + ux * ly, lx, ly, halfX, halfY, halfY, 0F, FILL, packed);
        }
    }

    void captureBackdrop() {
        flush();
        int targetWidth = Math.max(1, width / BLUR_DIVISOR);
        int targetHeight = Math.max(1, height / BLUR_DIVISOR);
        if (targetWidth != blurWidth || targetHeight != blurHeight) resizeBlur(targetWidth, targetHeight);

        GL11.glDisable(GL11.GL_BLEND);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, blurFramebuffers[0]);
        GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, blurWidth, blurHeight,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

        GL20.glUseProgram(blurProgram);
        GL30.glBindVertexArray(emptyVertexArray);
        GL11.glViewport(0, 0, blurWidth, blurHeight);
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        for (int pass = 0; pass < BLUR_PASSES; pass++) {
            float reach = 1F + pass * .8F;
            blurPass(0, 1, reach / blurWidth, 0F);
            blurPass(1, 0, 0F, reach / blurHeight);
        }
        bindUiState();
    }

    private void blurPass(int source, int target, float directionX, float directionY) {
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, blurFramebuffers[target]);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, blurTextures[source]);
        GL20.glUniform2f(directionUniform, directionX, directionY);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    private void resizeBlur(int targetWidth, int targetHeight) {
        blurWidth = targetWidth;
        blurHeight = targetHeight;
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        for (int index = 0; index < 2; index++) {
            if (blurTextures[index] == 0) {
                blurTextures[index] = GL11.glGenTextures();
                blurFramebuffers[index] = GL30.glGenFramebuffers();
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, blurTextures[index]);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, targetWidth, targetHeight, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            configureTexture();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, blurFramebuffers[index]);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, blurTextures[index], 0);
        }
    }

    private void bindUiState() {
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        GL11.glViewport(0, 0, width, height);
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL20.glUseProgram(program);
        GL20.glUniform2f(viewportUniform, width, height);
        GL30.glBindVertexArray(vertexArray);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexBuffer);
        bindTexture(0, atlasTexture);
        bindTexture(1, logoTexture);
        bindTexture(2, blurTextures[0]);
    }

    private static void bindTexture(int unit, int texture) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        if (GlState.HAS_SAMPLERS) GL33.glBindSampler(unit, 0);
    }

    private void box(float kind, float x, float y, float boxWidth, float boxHeight, float radius,
                     float parameter, float margin, int leftColor, int rightColor) {
        if (boxWidth <= 0F || boxHeight <= 0F || !reserve()) return;
        float halfX = boxWidth * .5F * scale;
        float halfY = boxHeight * .5F * scale;
        float centerX = originX + x * scale + halfX;
        float centerY = originY + y * scale + halfY;
        float cornerRadius = Math.min(radius * scale, Math.min(halfX, halfY));
        int left = pack(leftColor);
        int right = pack(rightColor);
        for (int corner : QUAD_CORNERS) {
            boolean onLeft = (corner & 1) == 0;
            float localX = onLeft ? -halfX - margin : halfX + margin;
            float localY = (corner & 2) == 0 ? -halfY - margin : halfY + margin;
            vertex(centerX + localX, centerY + localY, localX, localY, halfX, halfY,
                    cornerRadius, parameter, kind, onLeft ? left : right);
        }
    }

    private void texturedQuad(float kind, float x, float y, float quadWidth, float quadHeight,
                              float u0, float v0, float u1, float v1, float parameter, int color) {
        if (!reserve()) return;
        float left = originX + x * scale;
        float top = originY + y * scale;
        float right = left + quadWidth * scale;
        float bottom = top + quadHeight * scale;
        int packed = pack(color);
        for (int corner : QUAD_CORNERS) {
            boolean onLeft = (corner & 1) == 0;
            boolean onTop = (corner & 2) == 0;
            vertex(onLeft ? left : right, onTop ? top : bottom, onLeft ? u0 : u1, onTop ? v0 : v1,
                    0F, 0F, 0F, parameter, kind, packed);
        }
    }

    private static final int[] QUAD_CORNERS = {0, 1, 3, 0, 3, 2};

    private boolean reserve() {
        if (vertices.remaining() < 6 * STRIDE) flush();
        return true;
    }

    private void vertex(float x, float y, float localX, float localY, float halfX, float halfY,
                        float radius, float parameter, float kind, int packedColor) {
        vertices.putFloat(x).putFloat(y).putFloat(localX).putFloat(localY).putFloat(halfX).putFloat(halfY)
                .putFloat(radius).putFloat(parameter).putFloat(kind).putInt(packedColor);
    }

    private int pack(int argb) {
        int alpha = Math.round((argb >>> 24) * opacity);
        int swapped = (argb & 0x0000FF00) | ((argb >>> 16) & 0xFF) | ((argb & 0xFF) << 16);
        return (alpha << 24) | swapped;
    }

    private void flush() {
        int bytes = vertices.position();
        if (bytes == 0) return;
        vertices.flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertices, GL15.GL_STREAM_DRAW);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, bytes / STRIDE);
        vertices.clear();
    }

    private static void attribute(int index, int size, int type, boolean normalized, long offset) {
        GL20.glEnableVertexAttribArray(index);
        GL20.glVertexAttribPointer(index, size, type, normalized, STRIDE, offset);
    }

    private static int texture(int internalFormat, int textureWidth, int textureHeight, int format, byte[] pixels) {
        ByteBuffer buffer = BufferUtils.createByteBuffer(pixels.length);
        buffer.put(pixels).flip();
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, textureWidth, textureHeight, 0,
                format, GL11.GL_UNSIGNED_BYTE, buffer);
        configureTexture();
        return texture;
    }

    private static void configureTexture() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    private static int link(String name) {
        int vertex = compile(GL20.GL_VERTEX_SHADER, shaderSource(name + ".vert"));
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, shaderSource(name + ".frag"));
        int linked = GL20.glCreateProgram();
        GL20.glAttachShader(linked, vertex);
        GL20.glAttachShader(linked, fragment);
        GL20.glLinkProgram(linked);
        if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException(GL20.glGetProgramInfoLog(linked, LOG_LIMIT));
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        return linked;
    }

    private static String shaderSource(String file) {
        try (InputStream resource = UiCanvas.class.getResourceAsStream("/nightverix/shaders/" + file)) {
            if (resource == null) throw new IOException("Falta " + file);
            return new String(Streams.readAll(resource), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new IllegalStateException("No se pudo leer un shader de la interfaz", failure);
        }
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException(GL20.glGetShaderInfoLog(shader, LOG_LIMIT));
        }
        return shader;
    }
}
