package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.nightverix.hud.client.hud.TextLineModule;

public final class PlaytimeModule extends TextLineModule {
	private long startedAtMs = -1;

	@Override
	public String getId() {
		return "playtime";
	}

	@Override
	public String getDisplayName() {
		return "Tiempo de juego";
	}

	@Override
	public float getDefaultY() {
		return 0.46f;
	}

	@Override
	public void tick(MinecraftClient client) {
		if (startedAtMs < 0) {
			startedAtMs = System.currentTimeMillis();
		}
	}

	@Override
	protected String getText(MinecraftClient client) {
		if (startedAtMs < 0) {
			return "Tiempo: 0:00";
		}
		long elapsedSeconds = (System.currentTimeMillis() - startedAtMs) / 1000;
		long hours = elapsedSeconds / 3600;
		long minutes = (elapsedSeconds % 3600) / 60;
		long seconds = elapsedSeconds % 60;
		return hours > 0
				? String.format("Tiempo: %d:%02d:%02d", hours, minutes, seconds)
				: String.format("Tiempo: %d:%02d", minutes, seconds);
	}
}
