package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.biome.Biome;
import net.nightverix.hud.client.hud.TextLineModule;

public final class BiomeModule extends TextLineModule {
	@Override
	public String getId() {
		return "biome";
	}

	@Override
	public String getDisplayName() {
		return "Bioma";
	}

	@Override
	public float getDefaultY() {
		return 0.18f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		ClientWorld world = client.world;
		PlayerEntity player = client.player;
		if (world == null || player == null) {
			return "Bioma: --";
		}
		RegistryEntry<Biome> biomeEntry = world.getBiome(player.getBlockPos());
		String label = biomeEntry.getKey().map(key -> key.getValue().getPath()).orElse("desconocido");
		return "Bioma: " + label;
	}
}
