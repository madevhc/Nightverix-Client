package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.collection.DefaultedList;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;

public final class AutoTotemModule implements HudModule {
	private static final int COOLDOWN_TICKS = 4;

	private int cooldown = 0;

	@Override
	public String getId() {
		return "auto_totem";
	}

	@Override
	public String getDisplayName() {
		return "Auto-Totem";
	}

	@Override
	public boolean isEnabledByDefault() {
		return false;
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public boolean isPositionable() {
		return false;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return 0;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return 0;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
	}

	@Override
	public void tick(MinecraftClient client) {
		if (!HudModuleManager.get().isEnabled(this)) {
			return;
		}
		if (cooldown > 0) {
			cooldown--;
			return;
		}

		ClientPlayerEntity player = client.player;
		if (player == null || client.interactionManager == null) {
			return;
		}

		if (player.currentScreenHandler != player.playerScreenHandler) {
			return;
		}

		if (player.getStackInHand(Hand.OFF_HAND).isOf(Items.TOTEM_OF_UNDYING)) {
			return;
		}

		int mainSlot = findTotemSlot(player);
		if (mainSlot < 0) {
			return;
		}

		int screenSlot = mainSlot < 9 ? 36 + mainSlot : mainSlot;
		int syncId = player.currentScreenHandler.syncId;
		client.interactionManager.clickSlot(syncId, screenSlot, 40, SlotActionType.SWAP, player);
		cooldown = COOLDOWN_TICKS;
	}

	private int findTotemSlot(ClientPlayerEntity player) {
		DefaultedList<ItemStack> main = player.getInventory().getMainStacks();
		for (int i = 0; i < main.size(); i++) {
			if (main.get(i).isOf(Items.TOTEM_OF_UNDYING)) {
				return i;
			}
		}
		return -1;
	}
}
