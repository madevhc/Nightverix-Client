package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.mixin.SimpleOptionValueAccessor;

public final class FullbrightModule implements HudModule {
	private static final double FULLBRIGHT_VALUE = 1000.0;

	private static Double savedGamma = null;

	@Override
	public String getId() {
		return "fullbright";
	}

	@Override
	public String getDisplayName() {
		return "Fullbright";
	}

	@Override
	public boolean isEnabledByDefault() {
		return false;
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
		SimpleOptionValueAccessor accessor = (SimpleOptionValueAccessor) (Object) client.options.getGamma();
		boolean enabled = HudModuleManager.get().isEnabled(this);
		if (enabled) {
			if (savedGamma == null) {
				savedGamma = (Double) accessor.nightverix$getRawValue();
			}
			accessor.nightverix$setRawValue(FULLBRIGHT_VALUE);
		} else if (savedGamma != null) {
			accessor.nightverix$setRawValue(savedGamma);
			savedGamma = null;
		}
	}
}
