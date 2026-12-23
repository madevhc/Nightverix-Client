package net.nightverix.hud.client.tooltip;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;

public final class ShulkerBoxTooltipComponent implements TooltipComponent {
	private static final int COLUMNS = 9;
	private static final int ROWS = 3;
	private static final int SLOT_SIZE = 18;
	private static final int BOTTOM_PADDING = 4;

	private final DefaultedList<ItemStack> stacks;

	public ShulkerBoxTooltipComponent(ContainerComponent container) {
		this.stacks = DefaultedList.ofSize(COLUMNS * ROWS, ItemStack.EMPTY);
		container.copyTo(this.stacks);
	}

	@Override
	public int getWidth(TextRenderer textRenderer) {
		return COLUMNS * SLOT_SIZE;
	}

	@Override
	public int getHeight(TextRenderer textRenderer) {
		return ROWS * SLOT_SIZE + BOTTOM_PADDING;
	}

	@Override
	public void drawItems(TextRenderer textRenderer, int x, int y, int width, int height, DrawContext context) {
		for (int row = 0; row < ROWS; row++) {
			for (int col = 0; col < COLUMNS; col++) {
				int index = row * COLUMNS + col;
				int slotX = x + col * SLOT_SIZE;
				int slotY = y + row * SLOT_SIZE;
				context.fill(slotX, slotY, slotX + SLOT_SIZE - 1, slotY + SLOT_SIZE - 1, 0x55000000);

				ItemStack stack = this.stacks.get(index);
				if (!stack.isEmpty()) {
					context.drawItem(stack, slotX + 1, slotY + 1, index);
					context.drawStackOverlay(textRenderer, stack, slotX + 1, slotY + 1);
				}
			}
		}
	}
}
