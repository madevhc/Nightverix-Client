package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.menu.PointerSettingsScreen;

public final class PointerModule implements HudModule {
	public enum Shape {
		CROSS, DOT, CIRCLE
	}

	public static final int[] COLOR_PALETTE = {
			0xFFFFFFFF,
			0xFF8C7BFF,
			0xFF3ECF8E,
			0xFFE0507A,
			0xFFFFD54C,
			0xFF4C9CE0
	};

	public static final float MIN_SIZE = 0.5F;
	public static final float MAX_SIZE = 3.0F;

	private static final String KEY_COLOR = "color";
	private static final String KEY_SIZE = "size";
	private static final String KEY_SHAPE = "shape";

	private static final int DEFAULT_COLOR = 0xFFFFFFFF;
	private static final float DEFAULT_SIZE = 1.0F;
	private static final Shape DEFAULT_SHAPE = Shape.CROSS;

	@Override
	public String getId() {
		return "pointer";
	}

	@Override
	public String getDisplayName() {
		return "Puntero";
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
	public boolean hasSettings() {
		return true;
	}

	@Override
	public void openSettings(MinecraftClient client, Screen parent) {
		client.setScreen(new PointerSettingsScreen(parent));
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

	public static int getColor() {
		return parseColor(extra().get(KEY_COLOR), DEFAULT_COLOR);
	}

	public static void setColor(int color) {
		extra().put(KEY_COLOR, Integer.toHexString(color));
	}

	public static float getSize() {
		return parseFloat(extra().get(KEY_SIZE), DEFAULT_SIZE);
	}

	public static void setSize(float size) {
		extra().put(KEY_SIZE, Float.toString(clampSize(size)));
	}

	public static Shape getShape() {
		String raw = extra().get(KEY_SHAPE);
		if (raw == null) {
			return DEFAULT_SHAPE;
		}
		try {
			return Shape.valueOf(raw);
		} catch (IllegalArgumentException e) {
			return DEFAULT_SHAPE;
		}
	}

	public static void setShape(Shape shape) {
		extra().put(KEY_SHAPE, shape.name());
	}

	private static float clampSize(float size) {
		return Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
	}

	private static java.util.Map<String, String> extra() {
		HudModule module = HudModuleManager.get().getById("pointer");
		HudModuleState state = HudModuleManager.get().stateOf(module);
		return state.extra();
	}

	private static int parseColor(String raw, int fallback) {
		if (raw == null) {
			return fallback;
		}
		try {
			return (int) Long.parseLong(raw, 16);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static float parseFloat(String raw, float fallback) {
		if (raw == null) {
			return fallback;
		}
		try {
			return Float.parseFloat(raw);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static void renderCrosshair(MinecraftClient client, DrawContext context) {
		if (client.debugHudEntryList.isEntryVisible(DebugHudEntries.THREE_DIMENSIONAL_CROSSHAIR)) {
			return;
		}
		int centerX = client.getWindow().getScaledWidth() / 2;
		int centerY = client.getWindow().getScaledHeight() / 2;
		renderAt(context, centerX, centerY, getColor(), getSize(), getShape());
		renderAttackIndicator(client, context);
	}

	private static void renderAttackIndicator(MinecraftClient client, DrawContext context) {
		if (client.player == null || client.options.getAttackIndicator().getValue() != AttackIndicator.CROSSHAIR) {
			return;
		}

		float progress = client.player.getAttackCooldownProgress(0.0F);
		boolean full = false;
		if (client.targetedEntity instanceof LivingEntity livingEntity && progress >= 1.0F) {
			full = client.player.getAttackCooldownProgressPerTick() > 5.0F;
			full &= livingEntity.isAlive();
			AttackRangeComponent attackRangeComponent = client.player.getActiveOrMainHandStack().get(DataComponentTypes.ATTACK_RANGE);
			full &= attackRangeComponent == null || (client.crosshairTarget != null && attackRangeComponent.isWithinRange(client.player, client.crosshairTarget.getPos()));
		}

		int indicatorY = context.getScaledWindowHeight() / 2 - 7 + 16;
		int indicatorX = context.getScaledWindowWidth() / 2 - 8;
		if (full) {
			context.drawGuiTexture(RenderPipelines.CROSSHAIR, ATTACK_INDICATOR_FULL_SPRITE, indicatorX, indicatorY, 16, 16);
		} else if (progress < 1.0F) {
			int filledWidth = (int) (progress * 17.0F);
			context.drawGuiTexture(RenderPipelines.CROSSHAIR, ATTACK_INDICATOR_BACKGROUND_SPRITE, indicatorX, indicatorY, 16, 4);
			context.drawGuiTexture(RenderPipelines.CROSSHAIR, ATTACK_INDICATOR_PROGRESS_SPRITE, 16, 4, 0, 0, indicatorX, indicatorY, filledWidth, 4);
		}
	}

	public static void renderAt(DrawContext context, int centerX, int centerY, int color, float scale, Shape shape) {
		switch (shape) {
			case DOT -> drawDot(context, centerX, centerY, scale, color);
			case CIRCLE -> drawCircle(context, centerX, centerY, scale, color);
			default -> drawCross(context, centerX, centerY, scale, color);
		}
	}

	private static final Identifier CROSSHAIR_SPRITE = Identifier.ofVanilla("hud/crosshair");
	private static final int CROSSHAIR_SPRITE_SIZE = 15;
	private static final Identifier ATTACK_INDICATOR_FULL_SPRITE = Identifier.ofVanilla("hud/crosshair_attack_indicator_full");
	private static final Identifier ATTACK_INDICATOR_BACKGROUND_SPRITE = Identifier.ofVanilla("hud/crosshair_attack_indicator_background");
	private static final Identifier ATTACK_INDICATOR_PROGRESS_SPRITE = Identifier.ofVanilla("hud/crosshair_attack_indicator_progress");

	private static void drawCross(DrawContext context, int centerX, int centerY, float scale, int color) {
		int size = Math.max(1, Math.round(CROSSHAIR_SPRITE_SIZE * scale));
		context.drawGuiTexture(RenderPipelines.CROSSHAIR, CROSSHAIR_SPRITE, centerX - size / 2, centerY - size / 2, size, size, color);
	}

	private static void drawDot(DrawContext context, int centerX, int centerY, float scale, int color) {
		int size = Math.max(1, Math.round(3 * scale));
		int half = size / 2;
		context.fill(centerX - half, centerY - half, centerX - half + size, centerY - half + size, color);
	}

	private static void drawCircle(DrawContext context, int centerX, int centerY, float scale, int color) {
		int radius = Math.max(2, Math.round(6 * scale));
		int thickness = Math.max(1, Math.round(scale));
		int steps = 28;
		for (int i = 0; i < steps; i++) {
			double angle = (Math.PI * 2 * i) / steps;
			int px = centerX + Math.round((float) (Math.cos(angle) * radius));
			int py = centerY + Math.round((float) (Math.sin(angle) * radius));
			context.fill(px - thickness / 2, py - thickness / 2, px - thickness / 2 + thickness, py - thickness / 2 + thickness, color);
		}
	}
}
