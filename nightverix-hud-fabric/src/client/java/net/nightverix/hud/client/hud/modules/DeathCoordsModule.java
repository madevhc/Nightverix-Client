package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.menu.NightverixMenuScreen;

public final class DeathCoordsModule implements HudModule {
	private static final String HEADER = "Moriste en:";
	private static final String PLACEHOLDER = "125, 64, -302 (Overworld)";

	private static volatile String lastDeathLine;

	public static void onDeathScreenShown(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return;
		}
		BlockPos pos = client.player.getBlockPos();
		String dimension = dimensionName(client.world.getRegistryKey().getValue());
		lastDeathLine = pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + " (" + dimension + ")";
	}

	public static String getLastDeathLine() {
		return lastDeathLine;
	}

	private static String dimensionName(Identifier id) {
		if ("minecraft".equals(id.getNamespace())) {
			return switch (id.getPath()) {
				case "overworld" -> "Overworld";
				case "the_nether" -> "Nether";
				case "the_end" -> "End";
				default -> id.getPath();
			};
		}
		return id.toString();
	}

	@Override
	public String getId() {
		return "death_coords";
	}

	@Override
	public String getDisplayName() {
		return "Coordenadas de muerte";
	}

	@Override
	public float getDefaultX() {
		return 0.02f;
	}

	@Override
	public float getDefaultY() {
		return 0.5f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		String line = displayLine(client);
		if (line == null) {
			return 0;
		}
		return Math.max(client.textRenderer.getWidth(HEADER), client.textRenderer.getWidth(line));
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return displayLine(client) == null ? 0 : HudStyle.LINE_HEIGHT * 2;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		String line = displayLine(client);
		if (line == null) {
			return;
		}
		drawContext.drawTextWithShadow(client.textRenderer, HEADER, x, y, HudStyle.TEXT_COLOR);
		drawContext.drawTextWithShadow(client.textRenderer, line, x, y + HudStyle.LINE_HEIGHT, HudStyle.TEXT_COLOR);
	}

	private String displayLine(MinecraftClient client) {
		if (lastDeathLine != null) {
			return lastDeathLine;
		}
		return client.currentScreen instanceof NightverixMenuScreen ? PLACEHOLDER : null;
	}
}
