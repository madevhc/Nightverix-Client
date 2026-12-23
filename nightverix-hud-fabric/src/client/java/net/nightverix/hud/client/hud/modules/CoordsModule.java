package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.nightverix.hud.client.hud.TextLineModule;

public final class CoordsModule extends TextLineModule {
	@Override
	public String getId() {
		return "coords";
	}

	@Override
	public String getDisplayName() {
		return "Coordenadas";
	}

	@Override
	public float getDefaultY() {
		return 0.10f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		PlayerEntity player = client.player;
		if (player == null) {
			return "XYZ: -- / -- / --";
		}
		return String.format("XYZ: %.1f / %.1f / %.1f", player.getX(), player.getY(), player.getZ());
	}
}
