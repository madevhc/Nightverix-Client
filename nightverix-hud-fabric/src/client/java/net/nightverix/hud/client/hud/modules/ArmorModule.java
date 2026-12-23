package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;

public final class ArmorModule implements HudModule {
	private static final int ICON_SIZE = 16;
	private static final int GAP = 2;
	private static final int EMPTY_SLOT_BG = 0x40FFFFFF;
	private static final int EMPTY_SLOT_BORDER = 0x30FFFFFF;

	private static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
	};

	@Override
	public String getId() {
		return "armor";
	}

	@Override
	public String getDisplayName() {
		return "Armadura";
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public float getDefaultY() {
		return 0.34f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return SLOTS.length * ICON_SIZE + (SLOTS.length - 1) * GAP;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return ICON_SIZE;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		PlayerEntity player = client.player;
		for (int i = 0; i < SLOTS.length; i++) {
			int slotX = x + i * (ICON_SIZE + GAP);
			ItemStack stack = player != null ? player.getEquippedStack(SLOTS[i]) : ItemStack.EMPTY;
			if (stack.isEmpty()) {
				drawContext.fill(slotX, y, slotX + ICON_SIZE, y + ICON_SIZE, EMPTY_SLOT_BG);
				HudStyle.drawBorder(drawContext, slotX, y, ICON_SIZE, ICON_SIZE, EMPTY_SLOT_BORDER);
			} else {
				drawContext.drawItem(stack, slotX, y);
			}
		}
	}
}
