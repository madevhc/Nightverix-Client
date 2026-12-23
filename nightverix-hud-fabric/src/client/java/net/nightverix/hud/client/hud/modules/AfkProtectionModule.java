package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.GameOptions;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.menu.AfkProtectionScreen;
import net.nightverix.hud.client.menu.AfkProtectionSettingsScreen;

public final class AfkProtectionModule implements HudModule {
	private static final String KEY_THRESHOLD_SECONDS = "threshold_seconds";
	private static final int DEFAULT_THRESHOLD_SECONDS = 30;
	public static final int MIN_THRESHOLD_SECONDS = 10;
	public static final int MAX_THRESHOLD_SECONDS = 300;

	private float lastYaw;
	private float lastPitch;
	private boolean initialized = false;
	private int idleTicks = 0;

	@Override
	public String getId() {
		return "afk_protection";
	}

	@Override
	public String getDisplayName() {
		return "Protección AFK";
	}

	@Override
	public boolean isEnabledByDefault() {
		return false;
	}

	@Override
	public boolean hasSettings() {
		return true;
	}

	@Override
	public void openSettings(MinecraftClient client, Screen parent) {
		client.setScreen(new AfkProtectionSettingsScreen(parent));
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

	public static int getThresholdSeconds() {
		String raw = extra().get(KEY_THRESHOLD_SECONDS);
		if (raw == null) {
			return DEFAULT_THRESHOLD_SECONDS;
		}
		try {
			return clamp(Integer.parseInt(raw));
		} catch (NumberFormatException e) {
			return DEFAULT_THRESHOLD_SECONDS;
		}
	}

	public static void setThresholdSeconds(int seconds) {
		extra().put(KEY_THRESHOLD_SECONDS, Integer.toString(clamp(seconds)));
	}

	private static int clamp(int seconds) {
		return Math.max(MIN_THRESHOLD_SECONDS, Math.min(MAX_THRESHOLD_SECONDS, seconds));
	}

	private static java.util.Map<String, String> extra() {
		HudModule module = HudModuleManager.get().getById("afk_protection");
		HudModuleState state = HudModuleManager.get().stateOf(module);
		return state.extra();
	}

	@Override
	public void tick(MinecraftClient client) {
		if (!HudModuleManager.get().isEnabled(this)) {
			idleTicks = 0;
			initialized = false;
			return;
		}
		if (client.player == null || client.world == null) {
			return;
		}
		if (client.currentScreen != null) {
			idleTicks = 0;
			initialized = false;
			return;
		}

		float yaw = client.player.getYaw();
		float pitch = client.player.getPitch();

		boolean moved = !initialized
				|| Math.abs(yaw - lastYaw) > 0.5F
				|| Math.abs(pitch - lastPitch) > 0.5F
				|| isAnyActionKeyPressed(client);

		lastYaw = yaw;
		lastPitch = pitch;
		initialized = true;

		if (moved) {
			idleTicks = 0;
			return;
		}

		idleTicks++;
		int thresholdTicks = getThresholdSeconds() * 20;
		if (idleTicks >= thresholdTicks && client.isConnectedToLocalServer()) {
			client.setScreen(new AfkProtectionScreen());
			idleTicks = 0;
		}
	}

	private boolean isAnyActionKeyPressed(MinecraftClient client) {
		GameOptions o = client.options;
		return o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed()
				|| o.jumpKey.isPressed() || o.sneakKey.isPressed() || o.sprintKey.isPressed()
				|| o.attackKey.isPressed() || o.useKey.isPressed();
	}
}
