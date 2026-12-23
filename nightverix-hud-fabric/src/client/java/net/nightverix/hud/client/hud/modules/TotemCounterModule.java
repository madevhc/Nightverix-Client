package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.nightverix.hud.client.hud.TextLineModule;

public final class TotemCounterModule extends TextLineModule {
	@Override
	public String getId() {
		return "totem_counter";
	}

	@Override
	public String getDisplayName() {
		return "Contador de totems";
	}

	@Override
	public float getDefaultY() {
		return 0.44f;
	}

	@Override
	protected String getText(MinecraftClient client) {
		if (client.player == null) {
			return "Totems: --";
		}
		int total = 0;
		for (ItemStack stack : client.player.getInventory().getMainStacks()) {
			if (stack.isOf(Items.TOTEM_OF_UNDYING)) {
				total += stack.getCount();
			}
		}
		ItemStack offHand = client.player.getStackInHand(Hand.OFF_HAND);
		if (offHand.isOf(Items.TOTEM_OF_UNDYING)) {
			total += offHand.getCount();
		}
		return "Totems: " + total;
	}
}
