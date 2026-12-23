package net.nightverix.hud.client.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.gui.hud.debug.DebugHudEntryVisibility;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixUi;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class F3SettingsScreen extends Screen {
	private static final int ROW_HEIGHT = 22;
	private static final int PANEL_PADDING = 18;
	private static final int HEADER_HEIGHT = 44;
	private static final int FOOTER_HEIGHT = 44;
	private static final int TOGGLE_WIDTH = 90;

	private final Screen parent;
	private final List<Identifier> entries = new ArrayList<>();

	private int panelX, panelY, panelWidth, panelHeight;
	private int listX, listY, listWidth, viewportHeight, maxScroll, scrollOffset;
	private int backButtonX, backButtonY, backButtonWidth;

	public F3SettingsScreen(Screen parent) {
		super(Text.literal("Personalizar F3"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		super.init();
		entries.clear();
		entries.addAll(DebugHudEntries.getEntries().keySet());
		entries.sort((a, b) -> a.getPath().compareTo(b.getPath()));
		layout();
	}

	private void layout() {
		panelWidth = Math.min(360, Math.max(260, (int) (this.width * 0.55)));
		int fullListHeight = entries.size() * ROW_HEIGHT;
		int maxPanelHeight = this.height - 30;
		int naturalPanelHeight = HEADER_HEIGHT + fullListHeight + FOOTER_HEIGHT;
		panelHeight = Math.min(naturalPanelHeight, maxPanelHeight);
		panelX = (this.width - panelWidth) / 2;
		panelY = Math.max(10, (this.height - panelHeight) / 2);

		listX = panelX + PANEL_PADDING;
		listY = panelY + HEADER_HEIGHT;
		listWidth = panelWidth - PANEL_PADDING * 2;
		viewportHeight = panelHeight - HEADER_HEIGHT - FOOTER_HEIGHT;
		maxScroll = Math.max(0, fullListHeight - viewportHeight);
		scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

		backButtonWidth = 110;
		backButtonX = panelX + panelWidth / 2 - backButtonWidth / 2;
		backButtonY = panelY + panelHeight - FOOTER_HEIGHT + 11;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		context.fill(0, 0, this.width, this.height, 0x88000000);
		NightverixUi.panel(context,panelX,panelY,panelWidth,panelHeight);

		NightverixUi.center(context, this.textRenderer, "Personalizar F3", panelX + panelWidth / 2, panelY + 16, 0xFFFFFFFF);

		context.enableScissor(listX, listY, listX + listWidth, listY + viewportHeight);
		try {
			MinecraftClient client = MinecraftClient.getInstance();
			for (int i = 0; i < entries.size(); i++) {
				Identifier id = entries.get(i);
				int rowY = listY + i * ROW_HEIGHT - scrollOffset;
				if (rowY + ROW_HEIGHT < listY || rowY > listY + viewportHeight) {
					continue;
				}

				boolean visible = client.debugHudEntryList.getVisibility(id) != DebugHudEntryVisibility.NEVER;
				NightverixUi.text(context, this.textRenderer, readableLabel(id), listX, rowY + 6, 0xFFCCCCCC);

				int toggleX = listX + listWidth - TOGGLE_WIDTH;
				boolean toggleHovered = isOver(mouseX, mouseY, toggleX, rowY, TOGGLE_WIDTH, 18);
				NightverixUi.button(context, toggleX, rowY, TOGGLE_WIDTH, 18, toggleHovered, visible);
				String label = visible ? "VISIBLE" : "OCULTO";
				NightverixUi.center(context, this.textRenderer, label, toggleX + TOGGLE_WIDTH / 2, rowY + 5, 0xFFFFFFFF);
			}
		} finally {
			context.disableScissor();
		}

		if (maxScroll > 0) {
			drawScrollbar(context);
		}

		boolean backHovered = isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22);
		NightverixUi.button(context, backButtonX, backButtonY, backButtonWidth, 22, backHovered, false);
		NightverixUi.center(context, this.textRenderer, "<- Volver", backButtonX + backButtonWidth / 2, backButtonY + 7, 0xFFFFFFFF);

		super.render(context, mouseX, mouseY, delta);
	}

	private void drawScrollbar(DrawContext context) {
		int trackX = listX + listWidth + 6;
		int thumbHeight = Math.max(20, viewportHeight * viewportHeight / (viewportHeight + maxScroll));
		int thumbY = listY + (viewportHeight - thumbHeight) * scrollOffset / Math.max(1, maxScroll);
		context.fill(trackX, listY, trackX + 4, listY + viewportHeight, 0x30FFFFFF);
		context.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xA08C7BFF);
	}

	private String readableLabel(Identifier id) {
		String[] parts = id.getPath().split("_");
		StringBuilder builder = new StringBuilder();
		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase(Locale.ROOT));
		}
		return builder.toString();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubleClick) {
		int mouseX = (int) click.x();
		int mouseY = (int) click.y();

		if (click.button() != 0) {
			return super.mouseClicked(click, doubleClick);
		}

		if (isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22)) {
			this.client.setScreen(parent);
			return true;
		}

		if (mouseX >= listX && mouseX <= listX + listWidth && mouseY >= listY && mouseY <= listY + viewportHeight) {
			MinecraftClient client = MinecraftClient.getInstance();
			for (int i = 0; i < entries.size(); i++) {
				int rowY = listY + i * ROW_HEIGHT - scrollOffset;
				int toggleX = listX + listWidth - TOGGLE_WIDTH;
				if (isOver(mouseX, mouseY, toggleX, rowY, TOGGLE_WIDTH, 18)) {
					Identifier id = entries.get(i);
					DebugHudEntryVisibility current = client.debugHudEntryList.getVisibility(id);
					DebugHudEntryVisibility next = current == DebugHudEntryVisibility.NEVER
							? DebugHudEntryVisibility.IN_OVERLAY
							: DebugHudEntryVisibility.NEVER;
					client.debugHudEntryList.setEntryVisibility(id, next);
					return true;
				}
			}
		}

		if (isOver(mouseX, mouseY, panelX, panelY, panelWidth, panelHeight)) {
			return true;
		}
		return super.mouseClicked(click, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (maxScroll > 0) {
			scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (verticalAmount * 20)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	private boolean isOver(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
	}

	@Override
	public boolean shouldPause() {
		return true;
	}
}
