package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.nightverix.hud.client.hud.TextLineModule;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class ClockModule extends TextLineModule {
	private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

	@Override
	public String getId() {
		return "clock";
	}

	@Override
	public String getDisplayName() {
		return "Reloj";
	}

	@Override
	public float getDefaultY() {
		return 0.42f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		return LocalTime.now().format(FORMATTER);
	}
}
