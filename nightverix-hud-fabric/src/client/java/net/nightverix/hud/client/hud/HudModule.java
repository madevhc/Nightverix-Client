package net.nightverix.hud.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public interface HudModule {
	String getId();

	String getDisplayName();

	default boolean isEnabledByDefault() {
		return true;
	}

	default float getDefaultX() {
		return 0.02f;
	}

	default float getDefaultY() {
		return 0.02f;
	}

	default void tick(MinecraftClient client) {
	}

	default boolean rendersViaVanillaReplacement() {
		return false;
	}

	default boolean isPositionable() {
		return true;
	}

	default boolean hasExternalState() {
		return false;
	}

	default boolean isExternallyEnabled(MinecraftClient client) {
		return false;
	}

	default void toggleExternalState(MinecraftClient client) {
	}

	default boolean hasSettings() {
		return false;
	}

	default void openSettings(MinecraftClient client, Screen parent) {
	}

	int getWidth(MinecraftClient client);

	int getHeight(MinecraftClient client);

	void render(MinecraftClient client, DrawContext drawContext, int x, int y);
}
