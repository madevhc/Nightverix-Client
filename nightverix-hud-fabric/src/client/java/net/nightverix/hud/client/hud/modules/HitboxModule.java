package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.nightverix.hud.client.hud.HudModule;

public final class HitboxModule implements HudModule {
	@Override
	public String getId() {
		return "hitbox";
	}

	@Override
	public String getDisplayName() {
		return "Hitbox";
	}

	@Override
	public boolean hasExternalState() {
		return true;
	}

	@Override
	public boolean isExternallyEnabled(MinecraftClient client) {
		return client.debugHudEntryList.isEntryVisible(DebugHudEntries.ENTITY_HITBOXES);
	}

	@Override
	public void toggleExternalState(MinecraftClient client) {
		client.debugHudEntryList.toggleVisibility(DebugHudEntries.ENTITY_HITBOXES);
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
