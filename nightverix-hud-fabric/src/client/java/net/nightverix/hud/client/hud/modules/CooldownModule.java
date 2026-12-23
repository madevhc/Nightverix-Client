package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.nightverix.hud.client.hud.TextLineModule;

public final class CooldownModule extends TextLineModule {
	@Override
	public String getId() {
		return "cooldown";
	}

	@Override
	public String getDisplayName() {
		return "Enfriamiento";
	}

	@Override
	public float getDefaultY() {
		return 0.50f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		PlayerEntity player = client.player;
		if (player == null) {
			return null;
		}
		ItemStack stack = player.getMainHandStack();
		if (stack.isEmpty() || !player.getItemCooldownManager().isCoolingDown(stack)) {
			return null;
		}
		float progress = player.getItemCooldownManager().getCooldownProgress(stack, 0f);
		return "Enfriando: " + Math.round(progress * 100) + "%";
	}
}
