package net.nightverix.hud.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public abstract class TextLineModule implements HudModule {
	protected abstract String getText(MinecraftClient client);

	@Override
	public int getWidth(MinecraftClient client) {
		String text = getText(client);
		return text == null ? 0 : client.textRenderer.getWidth(NightverixFonts.regular(text));
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return HudStyle.LINE_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		String text = getText(client);
		if (text != null) {
			drawContext.drawText(client.textRenderer, NightverixFonts.regular(text), x, y, HudStyle.TEXT_COLOR, false);
		}
	}
}
