package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.nightverix.hud.client.hud.TextLineModule;

public final class PingModule extends TextLineModule {
	@Override
	public String getId() {
		return "ping";
	}

	@Override
	public String getDisplayName() {
		return "Ping";
	}

	@Override
	public float getDefaultY() {
		return 0.30f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		PlayerEntity player = client.player;
		ClientPlayNetworkHandler network = client.getNetworkHandler();
		if (player == null || network == null) {
			return "Ping: --";
		}
		PlayerListEntry entry = network.getPlayerListEntry(player.getUuid());
		if (entry == null) {
			return "Ping: --";
		}
		return "Ping: " + entry.getLatency() + " ms";
	}
}
