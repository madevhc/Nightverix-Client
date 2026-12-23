package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixFonts;

public final class FpsModule implements HudModule {
	private int frameCounter = 0;
	private int lastFps = 0;
	private long lastSampleAtMs = System.currentTimeMillis();

	@Override
	public String getId() {
		return "fps";
	}

	@Override
	public String getDisplayName() {
		return "FPS";
	}

	@Override
	public float getDefaultY() {
		return 0.06f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return client.textRenderer.getWidth(NightverixFonts.regular(label()));
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return HudStyle.LINE_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		frameCounter++;
		long now = System.currentTimeMillis();
		if (now - lastSampleAtMs >= 1000) {
			lastFps = frameCounter;
			frameCounter = 0;
			lastSampleAtMs = now;
		}
		drawContext.drawText(client.textRenderer, NightverixFonts.regular(label()), x, y, HudStyle.TEXT_COLOR, false);
	}

	private String label() {
		return "FPS: " + lastFps;
	}
}
