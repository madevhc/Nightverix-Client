package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;

public final class FpsGraphModule implements HudModule {
	private static final int HISTORY_SIZE = 90;
	private static final int GRAPH_WIDTH = 120;
	private static final int GRAPH_HEIGHT = 40;
	private static final int PADDING = 3;

	private final int[] history = new int[HISTORY_SIZE];
	private int historyIndex = 0;
	private int sampleCount = 0;

	@Override
	public String getId() {
		return "fps_graph";
	}

	@Override
	public String getDisplayName() {
		return "Gráfico FPS";
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return GRAPH_WIDTH;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return GRAPH_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext context, int x, int y) {
		int currentFps = client.getCurrentFps();
		history[historyIndex] = currentFps;
		historyIndex = (historyIndex + 1) % HISTORY_SIZE;
		sampleCount = Math.min(sampleCount + 1, HISTORY_SIZE);

		context.fill(x, y, x + GRAPH_WIDTH, y + GRAPH_HEIGHT, 0x90000000);
		HudStyle.drawBorder(context, x, y, GRAPH_WIDTH, GRAPH_HEIGHT, 0x50FFFFFF);

		int maxFps = 1;
		for (int i = 0; i < sampleCount; i++) {
			maxFps = Math.max(maxFps, history[i]);
		}

		int plotWidth = GRAPH_WIDTH - PADDING * 2;
		int plotHeight = GRAPH_HEIGHT - PADDING * 2;
		int barWidth = Math.max(1, plotWidth / HISTORY_SIZE);

		for (int i = 0; i < sampleCount; i++) {
			int idx = (historyIndex - sampleCount + i + HISTORY_SIZE) % HISTORY_SIZE;
			int value = history[idx];
			int barHeight = Math.max(1, value * plotHeight / maxFps);
			int barX = x + PADDING + i * plotWidth / HISTORY_SIZE;
			int barBottom = y + GRAPH_HEIGHT - PADDING;
			context.fill(barX, barBottom - barHeight, barX + barWidth, barBottom, 0xA08C7BFF);
		}

		context.drawTextWithShadow(client.textRenderer, "FPS: " + currentFps, x + PADDING, y + PADDING, HudStyle.TEXT_COLOR);
	}
}
