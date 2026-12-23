package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;

public final class LightLevelWarningModule implements HudModule {
	@Override
	public String getId() {
		return "light_level";
	}

	@Override
	public String getDisplayName() {
		return "Aviso de luz";
	}

	@Override
	public float getDefaultY() {
		return 0.5f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return client.textRenderer.getWidth(getText(client));
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return HudStyle.LINE_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		drawContext.drawTextWithShadow(client.textRenderer, getText(client), x, y, getColor(client));
	}

	private String getText(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return "Luz: --";
		}
		int light = client.world.getLightLevel(client.player.getBlockPos());
		return "Luz: " + light;
	}

	private int getColor(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return HudStyle.TEXT_COLOR;
		}
		int light = client.world.getLightLevel(client.player.getBlockPos());
		if (light <= 0) {
			return 0xFFE0507A;
		} else if (light <= 7) {
			return 0xFFFFD54C;
		}
		return 0xFF3ECF8E;
	}
}
