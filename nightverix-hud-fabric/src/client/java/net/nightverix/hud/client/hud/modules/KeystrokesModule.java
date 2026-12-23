package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.GameOptions;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixFonts;

public final class KeystrokesModule implements HudModule {
	private static final int KEY_SIZE = 16;
	private static final int GAP = 2;
	private static final int MOUSE_GROUP_GAP = 10;
	private static final int IDLE_BG = 0xC0181723;
	private static final int ACTIVE_BG = 0xFF8870EB;
	private static final int BORDER = 0x40FFFFFF;

	@Override
	public String getId() {
		return "keystrokes";
	}

	@Override
	public String getDisplayName() {
		return "Keystrokes (WASD)";
	}

	@Override
	public float getDefaultX() {
		return 0.85f;
	}

	@Override
	public float getDefaultY() {
		return 0.75f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return 3 * (KEY_SIZE + GAP) + MOUSE_GROUP_GAP + 2 * KEY_SIZE + GAP;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return 2 * KEY_SIZE + GAP;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		GameOptions options = client.options;

		drawKey(client, drawContext, x + KEY_SIZE + GAP, y, "W", options.forwardKey.isPressed());

		int row2Y = y + KEY_SIZE + GAP;
		drawKey(client, drawContext, x, row2Y, "A", options.leftKey.isPressed());
		drawKey(client, drawContext, x + KEY_SIZE + GAP, row2Y, "S", options.backKey.isPressed());
		drawKey(client, drawContext, x + 2 * (KEY_SIZE + GAP), row2Y, "D", options.rightKey.isPressed());

		int mouseX = x + 3 * (KEY_SIZE + GAP) + MOUSE_GROUP_GAP;
		drawKey(client, drawContext, mouseX, y, "L", options.attackKey.isPressed());
		drawKey(client, drawContext, mouseX + KEY_SIZE + GAP, y, "R", options.useKey.isPressed());
	}

	private void drawKey(MinecraftClient client, DrawContext drawContext, int x, int y, String label, boolean pressed) {
		int bg = pressed ? ACTIVE_BG : IDLE_BG;
		HudStyle.fillRounded(drawContext, x, y, KEY_SIZE, KEY_SIZE, 4, bg);
		HudStyle.drawBorderRounded(drawContext, x, y, KEY_SIZE, KEY_SIZE, 4, BORDER);

		int textWidth = client.textRenderer.getWidth(NightverixFonts.regular(label));
		int textX = x + (KEY_SIZE - textWidth) / 2;
		int textY = y + (KEY_SIZE - HudStyle.LINE_HEIGHT + 2) / 2;
		drawContext.drawText(client.textRenderer, NightverixFonts.regular(label), textX, textY, HudStyle.TEXT_COLOR, false);
	}
}
