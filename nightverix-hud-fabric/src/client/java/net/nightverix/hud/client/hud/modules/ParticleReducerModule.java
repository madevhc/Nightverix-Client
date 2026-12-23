package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.menu.ParticleReducerSettingsScreen;

import java.util.Map;

public final class ParticleReducerModule implements HudModule {
	public static final int MIN_REDUCTION = 10;
	public static final int MAX_REDUCTION = 90;
	private static final int DEFAULT_REDUCTION = 50;
	private static final String KEY_REDUCTION = "reduction";

	@Override
	public String getId() {
		return "particle_reducer";
	}

	@Override
	public String getDisplayName() {
		return "Reductor de partículas";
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
		client.setScreen(new ParticleReducerSettingsScreen(parent));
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

	public static int getReductionPercent() {
		return parseInt(extra().get(KEY_REDUCTION), DEFAULT_REDUCTION);
	}

	public static void setReductionPercent(int percent) {
		extra().put(KEY_REDUCTION, Integer.toString(clampReduction(percent)));
	}

	public static boolean shouldSkip() {
		HudModule module = HudModuleManager.get().getById("particle_reducer");
		if (module == null || !HudModuleManager.get().isEnabled(module)) {
			return false;
		}
		return Math.random() * 100 < getReductionPercent();
	}

	private static int clampReduction(int percent) {
		return Math.max(MIN_REDUCTION, Math.min(MAX_REDUCTION, percent));
	}

	private static Map<String, String> extra() {
		HudModule module = HudModuleManager.get().getById("particle_reducer");
		HudModuleState state = HudModuleManager.get().stateOf(module);
		return state.extra();
	}

	private static int parseInt(String raw, int fallback) {
		if (raw == null) {
			return fallback;
		}
		try {
			return Integer.parseInt(raw);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
