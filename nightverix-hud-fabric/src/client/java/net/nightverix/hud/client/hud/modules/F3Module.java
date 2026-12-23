package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.menu.F3SettingsScreen;

public final class F3Module implements HudModule {
	@Override
	public String getId() {
		return "f3_customization";
	}

	@Override
	public String getDisplayName() {
		return "F3";
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public boolean isPositionable() {
		return false;
	}

	@Override
	public boolean hasSettings() {
		return true;
	}

	@Override
	public void openSettings(MinecraftClient client, Screen parent) {
		client.setScreen(new F3SettingsScreen(parent));
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return 0;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return 0;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
	}
}
