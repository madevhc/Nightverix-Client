package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.menu.DurabilityWarningSettingsScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class DurabilityWarningModule implements HudModule {
	public static final int MIN_THRESHOLD = 5;
	public static final int MAX_THRESHOLD = 50;
	private static final int DEFAULT_THRESHOLD = 15;
	private static final String KEY_THRESHOLD = "threshold";

	private static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private static final int COLOR_WARN_LOW = 0xFFFFD54C;
	private static final int COLOR_WARN_HIGH = 0xFFE0507A;

	@Override
	public String getId() {
		return "durability_warning";
	}

	@Override
	public String getDisplayName() {
		return "Durabilidad baja";
	}

	@Override
	public float getDefaultX() {
		return 0.02f;
	}

	@Override
	public float getDefaultY() {
		return 0.7f;
	}

	@Override
	public boolean hasSettings() {
		return true;
	}

	@Override
	public void openSettings(MinecraftClient client, Screen parent) {
		client.setScreen(new DurabilityWarningSettingsScreen(parent));
	}

	@Override
	public int getWidth(MinecraftClient client) {
		int widest = 0;
		for (String line : lines(client)) {
			widest = Math.max(widest, client.textRenderer.getWidth(line));
		}
		return widest;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return lines(client).size() * HudStyle.LINE_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		int color = pulseColor();
		int lineY = y;
		for (String line : lines(client)) {
			drawContext.drawTextWithShadow(client.textRenderer, line, x, lineY, color);
			lineY += HudStyle.LINE_HEIGHT;
		}
	}

	private List<String> lines(MinecraftClient client) {
		List<String> lines = new ArrayList<>();
		PlayerEntity player = client.player;
		if (player == null) {
			return lines;
		}
		int threshold = getThreshold();
		for (EquipmentSlot slot : SLOTS) {
			ItemStack stack = player.getEquippedStack(slot);
			if (stack.isEmpty() || !stack.isDamageable() || stack.getDamage() <= 0) {
				continue;
			}
			int percent = Math.round(100f * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage());
			if (percent <= threshold) {
				lines.add("¡" + stack.getName().getString() + ": " + percent + "%!");
			}
		}
		return lines;
	}

	private int pulseColor() {
		double t = (Math.sin(System.currentTimeMillis() / 250.0) + 1) / 2;
		int r1 = (COLOR_WARN_LOW >> 16) & 0xFF, g1 = (COLOR_WARN_LOW >> 8) & 0xFF, b1 = COLOR_WARN_LOW & 0xFF;
		int r2 = (COLOR_WARN_HIGH >> 16) & 0xFF, g2 = (COLOR_WARN_HIGH >> 8) & 0xFF, b2 = COLOR_WARN_HIGH & 0xFF;
		int r = (int) (r1 + (r2 - r1) * t);
		int g = (int) (g1 + (g2 - g1) * t);
		int b = (int) (b1 + (b2 - b1) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	public static int getThreshold() {
		return parseInt(extra().get(KEY_THRESHOLD), DEFAULT_THRESHOLD);
	}

	public static void setThreshold(int threshold) {
		extra().put(KEY_THRESHOLD, Integer.toString(clampThreshold(threshold)));
	}

	private static int clampThreshold(int threshold) {
		return Math.max(MIN_THRESHOLD, Math.min(MAX_THRESHOLD, threshold));
	}

	private static Map<String, String> extra() {
		HudModule module = HudModuleManager.get().getById("durability_warning");
		HudModuleState state = HudModuleManager.get().stateOf(module);
		return state.extra();
	}

	private static int parseInt(String raw, int fallback) {
		if (raw == null) {
			return fallback;
		}
		try {
			return Integer.parseInt(raw);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
