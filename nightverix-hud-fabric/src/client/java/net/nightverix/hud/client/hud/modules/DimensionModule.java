package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import net.nightverix.hud.client.hud.TextLineModule;

public final class DimensionModule extends TextLineModule {
	@Override
	public String getId() {
		return "dimension";
	}

	@Override
	public String getDisplayName() {
		return "Dimension";
	}

	@Override
	public float getDefaultY() {
		return 0.14f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		ClientWorld world = client.world;
		if (world == null) {
			return "Dimension: --";
		}
		RegistryKey<World> key = world.getRegistryKey();
		Identifier id = key.getValue();
		String label = id.getNamespace().equals("minecraft") ? id.getPath() : id.toString();
		return "Dimension: " + label;
	}
}
