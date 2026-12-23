package net.nightverix.runtime.ui;

import java.util.Arrays;

final class FrameMeter {
    static final int HISTORY = 60;
    private static final long SAMPLE_NANOS = 250_000_000L;
    private static final long CLICK_WINDOW_NANOS = 1_000_000_000L;

    final float[] framesPerSecond = new float[HISTORY];
    final float[] ping = new float[HISTORY];
    final long startedAt = System.nanoTime();
    int fps;
    float delta;

    private final long[][] clicks = new long[2][64];
    private final int[] clickCursor = new int[2];
    private long previousFrame = System.nanoTime();
    private long sampleStart = previousFrame;
    private int frames;

    void frame(long now) {
        delta = Math.min(.1F, (now - previousFrame) / 1_000_000_000F);
        previousFrame = now;
        frames++;
        long elapsed = now - sampleStart;
        if (elapsed >= SAMPLE_NANOS) {
            fps = Math.round(frames * 1_000_000_000F / elapsed);
            frames = 0;
            sampleStart = now;
            push(framesPerSecond, fps);
        }
    }

    void recordPing(int value) {
        push(ping, value);
    }

    void click(int button) {
        if (button != Keys.MOUSE_LEFT && button != Keys.MOUSE_RIGHT) return;
        clicks[button][clickCursor[button]] = System.nanoTime();
        clickCursor[button] = (clickCursor[button] + 1) % clicks[button].length;
    }

    int clicksPerSecond(int button) {
        long limit = System.nanoTime() - CLICK_WINDOW_NANOS;
        return (int) Arrays.stream(clicks[button]).filter(time -> time != 0L && time > limit).count();
    }

    long sessionSeconds() {
        return (System.nanoTime() - startedAt) / 1_000_000_000L;
    }

    private static void push(float[] series, float value) {
        System.arraycopy(series, 1, series, 0, series.length - 1);
        series[series.length - 1] = value;
    }
}
