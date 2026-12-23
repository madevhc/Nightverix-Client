package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.menu.NightverixMenuScreen;

public final class HeldItemModule implements HudModule {
	private static final int HOLD_TICKS = 60;
	private static final int FADE_TICKS = 20;

	private Item lastItem = Items.AIR;
	private int ticksSinceChange = HOLD_TICKS + FADE_TICKS;

	@Override
	public String getId() {
		return "held_item";
	}

	@Override
	public String getDisplayName() {
		return "Item en mano";
	}

	@Override
	public float getDefaultX() {
		return 0.4f;
	}

	@Override
	public float getDefaultY() {
		return 0.8f;
	}

	@Override
	public void tick(MinecraftClient client) {
		PlayerEntity player = client.player;
		Item currentItem = player == null ? Items.AIR : player.getMainHandStack().getItem();
		if (currentItem != lastItem) {
			lastItem = currentItem;
			ticksSinceChange = 0;
		} else if (ticksSinceChange < Integer.MAX_VALUE) {
			ticksSinceChange++;
		}
	}

	@Override
	public int getWidth(MinecraftClient client) {
		String text = label(client);
		return text == null ? 0 : client.textRenderer.getWidth(text);
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return label(client) == null ? 0 : HudStyle.LINE_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		String text = label(client);
		if (text == null) {
			return;
		}
		int alpha = alphaFor(client);
		int color = (alpha << 24) | (HudStyle.TEXT_COLOR & 0xFFFFFF);
		drawContext.drawTextWithShadow(client.textRenderer, text, x, y, color);
	}

	private String label(MinecraftClient client) {
		boolean editing = client.currentScreen instanceof NightverixMenuScreen;
		if (!editing && alphaFor(client) <= 0) {
			return null;
		}
		PlayerEntity player = client.player;
		ItemStack stack = player == null ? ItemStack.EMPTY : player.getMainHandStack();
		return stack.isEmpty() ? "Mano vacía" : stack.getName().getString();
	}

	private int alphaFor(MinecraftClient client) {
		if (client.currentScreen instanceof NightverixMenuScreen) {
			return 255;
		}
		if (ticksSinceChange < HOLD_TICKS) {
			return 255;
		}
		if (ticksSinceChange < HOLD_TICKS + FADE_TICKS) {
			float fade = 1.0f - (float) (ticksSinceChange - HOLD_TICKS) / FADE_TICKS;
			return Math.round(255 * fade);
		}
		return 0;
	}
}
