package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.nightverix.hud.client.hud.TextLineModule;

public final class MemoryModule extends TextLineModule {
	@Override
	public String getId() {
		return "memory";
	}

	@Override
	public String getDisplayName() {
		return "RAM";
	}

	@Override
	public float getDefaultY() {
		return 0.22f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		Runtime runtime = Runtime.getRuntime();
		long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024;
		long maxMb = runtime.maxMemory() / 1024 / 1024;
		return "RAM: " + usedMb + " / " + maxMb + " MB";
	}
}
