package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;

public final class NameTagsModule implements HudModule {
	private static volatile boolean hidden = false;

	public static boolean isHidden() {
		return hidden;
	}

	@Override
	public String getId() {
		return "nametags";
	}

	@Override
	public String getDisplayName() {
		return "NameTags";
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

	@Override
	public void tick(MinecraftClient client) {
		hidden = !HudModuleManager.get().isEnabled(this);
	}
}
