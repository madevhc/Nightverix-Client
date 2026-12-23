package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.nightverix.hud.client.hud.TextLineModule;

public final class DayCounterModule extends TextLineModule {
	@Override
	public String getId() {
		return "day_counter";
	}

	@Override
	public String getDisplayName() {
		return "Contador de dias";
	}

	@Override
	public float getDefaultY() {
		return 0.38f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		ClientWorld world = client.world;
		if (world == null) {
			return "Dia: --";
		}
		long days = world.getLevelProperties().getTime() / 24000L;
		return "Dia: " + days;
	}
}
