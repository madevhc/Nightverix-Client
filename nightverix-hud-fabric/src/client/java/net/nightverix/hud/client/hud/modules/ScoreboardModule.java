package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;
import net.minecraft.util.Colors;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.menu.ScoreboardSettingsScreen;

import java.util.Comparator;
import java.util.Map;

public final class ScoreboardModule implements HudModule {
	public static final float MIN_SCALE = 0.5F;
	public static final float MAX_SCALE = 1.5F;
	private static final float DEFAULT_SCALE = 1.0F;
	private static final String KEY_SCALE = "scale";

	private static final int ROW_HEIGHT = 9;
	private static final int PLACEHOLDER_WIDTH = 90;
	private static final int PLACEHOLDER_HEIGHT = 24;

	private static final Comparator<ScoreboardEntry> ENTRY_COMPARATOR = Comparator.comparing(ScoreboardEntry::value)
			.reversed()
			.thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);

	@Override
	public String getId() {
		return "scoreboard";
	}

	@Override
	public String getDisplayName() {
		return "Scoreboard";
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public float getDefaultX() {
		return 0.82f;
	}

	@Override
	public float getDefaultY() {
		return 0.32f;
	}

	@Override
	public boolean hasSettings() {
		return true;
	}

	@Override
	public void openSettings(MinecraftClient client, Screen parent) {
		client.setScreen(new ScoreboardSettingsScreen(parent));
	}

	@Override
	public int getWidth(MinecraftClient client) {
		Layout layout = computeLayout(client);
		return layout != null ? layout.scaledWidth() : 0;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		Layout layout = computeLayout(client);
		return layout != null ? layout.scaledHeight() : 0;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		Layout layout = computeLayout(client);
		if (layout == null) return;

		float scale = getScale();
		drawContext.getMatrices().pushMatrix();
		drawContext.getMatrices().translate(x, y);
		drawContext.getMatrices().scale(scale, scale);

		int width = layout.width();
		int titleStripHeight = ROW_HEIGHT;
		int entriesHeight = layout.entries().length * ROW_HEIGHT + 1;
		int titleBg = client.options.getTextBackgroundColor(0.4F);
		int entriesBg = client.options.getTextBackgroundColor(0.3F);

		drawContext.fill(0, 0, width, titleStripHeight, titleBg);
		drawContext.fill(0, titleStripHeight, width, titleStripHeight + entriesHeight, entriesBg);

		int titleWidth = client.textRenderer.getWidth(layout.title());
		drawContext.drawText(client.textRenderer, layout.title(), width / 2 - titleWidth / 2, 1, Colors.WHITE, false);

		for (int i = 0; i < layout.entries().length; i++) {
			SidebarEntry entry = layout.entries()[i];
			int rowY = titleStripHeight + i * ROW_HEIGHT + 1;
			drawContext.drawText(client.textRenderer, entry.name(), 2, rowY, Colors.WHITE, false);
			drawContext.drawText(client.textRenderer, entry.score(), width - entry.scoreWidth(), rowY, Colors.WHITE, false);
		}

		drawContext.getMatrices().popMatrix();
	}


	public static float getScale() {
		return parseFloat(extra().get(KEY_SCALE), DEFAULT_SCALE);
	}

	public static void setScale(float scale) {
		extra().put(KEY_SCALE, Float.toString(clampScale(scale)));
	}

	private static float clampScale(float scale) {
		return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
	}

	private static Map<String, String> extra() {
		HudModule module = HudModuleManager.get().getById("scoreboard");
		HudModuleState state = HudModuleManager.get().stateOf(module);
		return state.extra();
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


	private record SidebarEntry(Text name, Text score, int scoreWidth) {
	}

	private record Layout(Text title, SidebarEntry[] entries, int width, int scaledWidth, int scaledHeight) {
	}

	private static Layout computeLayout(MinecraftClient client) {
		if (client.world == null || client.player == null) {
			return null;
		}

		Scoreboard scoreboard = client.world.getScoreboard();
		ScoreboardObjective objective = null;
		Team team = scoreboard.getScoreHolderTeam(client.player.getNameForScoreboard());
		if (team != null) {
			ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(team.getColor());
			if (slot != null) {
				objective = scoreboard.getObjectiveForSlot(slot);
			}
		}
		ScoreboardObjective resolved = objective != null ? objective : scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
		if (resolved == null) {
			return null;
		}

		NumberFormat numberFormat = resolved.getNumberFormatOr(StyledNumberFormat.RED);
		SidebarEntry[] entries = scoreboard.getScoreboardEntries(resolved)
				.stream()
				.filter(entry -> !entry.hidden())
				.sorted(ENTRY_COMPARATOR)
				.limit(15L)
				.map(entry -> {
					Team entryTeam = scoreboard.getScoreHolderTeam(entry.owner());
					Text name = Team.decorateName(entryTeam, entry.name());
					Text score = entry.formatted(numberFormat);
					int scoreWidth = client.textRenderer.getWidth(score);
					return new SidebarEntry(name, score, scoreWidth);
				})
				.toArray(SidebarEntry[]::new);

		Text title = resolved.getDisplayName();
		int colonWidth = client.textRenderer.getWidth(": ");
		int contentWidth = client.textRenderer.getWidth(title);
		for (SidebarEntry entry : entries) {
			int nameWidth = client.textRenderer.getWidth(entry.name());
			contentWidth = Math.max(contentWidth, nameWidth + (entry.scoreWidth() > 0 ? colonWidth + entry.scoreWidth() : 0));
		}

		int width = contentWidth + 4;
		int height = entries.length * ROW_HEIGHT + ROW_HEIGHT + 1;
		float scale = getScale();
		return new Layout(title, entries, width, Math.round(width * scale), Math.round(height * scale));
	}
}
