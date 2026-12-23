package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.nightverix.hud.client.hud.TextLineModule;

public final class BrandingModule extends TextLineModule {
	private static final String ACCENT_PREFIX = "§d";

	@Override
	public String getId() {
		return "branding";
	}

	@Override
	public String getDisplayName() {
		return "Marca Nightverix";
	}

	@Override
	protected String getText(MinecraftClient client) {
		return ACCENT_PREFIX + "Nightverix Client";
	}
}
