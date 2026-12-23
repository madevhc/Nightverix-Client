package net.nightverix.hud.client.hud;

import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.option.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.TelemetryInfoScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.nightverix.hud.client.menu.AfkProtectionSettingsScreen;
import net.nightverix.hud.client.menu.F3SettingsScreen;
import net.nightverix.hud.client.menu.NightverixMenuScreen;
import net.nightverix.hud.client.menu.DurabilityWarningSettingsScreen;
import net.nightverix.hud.client.menu.ParticleReducerSettingsScreen;
import net.nightverix.hud.client.menu.PointerSettingsScreen;
import net.nightverix.hud.client.menu.ScoreboardSettingsScreen;
import net.nightverix.hud.client.screenshot.ScreenshotsScreen;

public final class NightverixThemedScreens {
	private NightverixThemedScreens() {
	}

	public static boolean isThemed(Object screen) {
		return screen instanceof TitleScreen
				|| screen instanceof OptionsScreen
				|| screen instanceof GameOptionsScreen
				|| screen instanceof PackScreen
				|| screen instanceof TelemetryInfoScreen
				|| screen instanceof CreditsAndAttributionScreen
				|| screen instanceof NightverixMenuScreen
				|| screen instanceof ScreenshotsScreen
				|| screen instanceof PointerSettingsScreen
				|| screen instanceof F3SettingsScreen
				|| screen instanceof AfkProtectionSettingsScreen
				|| screen instanceof ScoreboardSettingsScreen
				|| screen instanceof DurabilityWarningSettingsScreen
				|| screen instanceof ParticleReducerSettingsScreen;
	}
}
