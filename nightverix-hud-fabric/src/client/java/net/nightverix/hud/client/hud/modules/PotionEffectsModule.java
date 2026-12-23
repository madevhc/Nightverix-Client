package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;

import java.util.ArrayList;
import java.util.List;

public final class PotionEffectsModule implements HudModule {
	@Override
	public String getId() {
		return "potion_effects";
	}

	@Override
	public String getDisplayName() {
		return "Efectos de pocion";
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public float getDefaultX() {
		return 0.75f;
	}

	@Override
	public float getDefaultY() {
		return 0.02f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		int widest = 0;
		for (String line : lines(client)) {
			widest = Math.max(widest, client.textRenderer.getWidth(line));
		}
		return widest;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return lines(client).size() * HudStyle.LINE_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		int lineY = y;
		for (String line : lines(client)) {
			drawContext.drawTextWithShadow(client.textRenderer, line, x, lineY, HudStyle.TEXT_COLOR);
			lineY += HudStyle.LINE_HEIGHT;
		}
	}

	private List<String> lines(MinecraftClient client) {
		List<String> lines = new ArrayList<>();
		PlayerEntity player = client.player;
		if (player == null) {
			return lines;
		}
		for (StatusEffectInstance effect : player.getStatusEffects()) {
			String name = effect.getEffectType().value().getName().getString();
			int level = effect.getAmplifier() + 1;
			lines.add(name + " " + level + " - " + formatDuration(effect.getDuration()));
		}
		return lines;
	}

	private String formatDuration(int ticks) {
		int totalSeconds = Math.max(0, ticks) / 20;
		int minutes = totalSeconds / 60;
		int seconds = totalSeconds % 60;
		return String.format("%d:%02d", minutes, seconds);
	}
}
