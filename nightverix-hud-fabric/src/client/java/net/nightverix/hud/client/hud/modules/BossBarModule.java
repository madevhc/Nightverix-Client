package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.mixin.BossBarHudAccessor;

import java.util.Collection;

public final class BossBarModule implements HudModule {
	private static final int BAR_WIDTH = 200;
	private static final int BAR_HEIGHT = 6;
	private static final int ENTRY_HEIGHT = 20;

	@Override
	public String getId() {
		return "boss_bar";
	}

	@Override
	public String getDisplayName() {
		return "Bossbar";
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public float getDefaultX() {
		return 0.35f;
	}

	@Override
	public float getDefaultY() {
		return 0.02f;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return BAR_WIDTH;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return bars(client).size() * ENTRY_HEIGHT;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
		int lineY = y;
		for (ClientBossBar bar : bars(client)) {
			String name = bar.getName().getString();
			int nameWidth = client.textRenderer.getWidth(name);
			drawContext.drawTextWithShadow(client.textRenderer, name, x + (BAR_WIDTH - nameWidth) / 2, lineY, HudStyle.TEXT_COLOR);

			int barY = lineY + 10;
			drawContext.fill(x, barY, x + BAR_WIDTH, barY + BAR_HEIGHT, 0x60000000);
			int filled = Math.round(BAR_WIDTH * bar.getPercent());
			drawContext.fill(x, barY, x + filled, barY + BAR_HEIGHT, bossBarColor(bar.getColor()));
			HudStyle.drawBorder(drawContext, x, barY, BAR_WIDTH, BAR_HEIGHT, 0x50FFFFFF);

			lineY += ENTRY_HEIGHT;
		}
	}

	private Collection<ClientBossBar> bars(MinecraftClient client) {
		return ((BossBarHudAccessor) client.inGameHud.getBossBarHud()).nightverix$getBossBars().values();
	}

	private int bossBarColor(BossBar.Color color) {
		return switch (color) {
			case PINK -> 0xFFEB6FA6;
			case BLUE -> 0xFF4C6FE0;
			case RED -> 0xFFE04C4C;
			case GREEN -> 0xFF4CE07A;
			case YELLOW -> 0xFFE0D24C;
			case PURPLE -> 0xFF9C4CE0;
			case WHITE -> 0xFFFFFFFF;
		};
	}
}
