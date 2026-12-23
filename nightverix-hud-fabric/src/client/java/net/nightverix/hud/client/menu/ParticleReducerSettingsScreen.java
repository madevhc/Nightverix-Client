package net.nightverix.hud.client.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixUi;
import net.nightverix.hud.client.hud.modules.ParticleReducerModule;

public final class ParticleReducerSettingsScreen extends Screen {
	private final Screen parent;

	private int panelX, panelY, panelWidth, panelHeight;
	private int minusX, plusX, valueRowY;
	private int backButtonX, backButtonY, backButtonWidth;

	public ParticleReducerSettingsScreen(Screen parent) {
		super(Text.literal("Ajustes del Reductor de partículas"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		super.init();
		panelWidth = Math.min(320, Math.max(240, (int) (this.width * 0.45)));
		panelHeight = 140;
		panelX = (this.width - panelWidth) / 2;
		panelY = Math.max(10, (this.height - panelHeight) / 2);

		valueRowY = panelY + 70;
		minusX = panelX + panelWidth / 2 - 70;
		plusX = panelX + panelWidth / 2 + 48;

		backButtonWidth = 110;
		backButtonX = panelX + panelWidth / 2 - backButtonWidth / 2;
		backButtonY = panelY + panelHeight - 34;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		context.fill(0, 0, this.width, this.height, 0x88000000);
		NightverixUi.panel(context,panelX,panelY,panelWidth,panelHeight);

		NightverixUi.center(context, this.textRenderer, "Ajustes del Reductor de partículas", panelX + panelWidth / 2, panelY + 12, 0xFFFFFFFF);
		NightverixUi.center(context, this.textRenderer, "Partículas descartadas:", panelX + panelWidth / 2, panelY + 40, 0xFFAAAAAA);

		boolean minusHovered = isOver(mouseX, mouseY, minusX, valueRowY, 24, 22);
		boolean plusHovered = isOver(mouseX, mouseY, plusX, valueRowY, 24, 22);
		NightverixUi.button(context, minusX, valueRowY, 24, 22, minusHovered, false);
		NightverixUi.center(context, this.textRenderer, "-", minusX + 12, valueRowY + 7, 0xFFFFFFFF);
		NightverixUi.button(context, plusX, valueRowY, 24, 22, plusHovered, false);
		NightverixUi.center(context, this.textRenderer, "+", plusX + 12, valueRowY + 7, 0xFFFFFFFF);

		int percent = ParticleReducerModule.getReductionPercent();
		NightverixUi.center(context, this.textRenderer, percent + "%", panelX + panelWidth / 2, valueRowY + 7, 0xFFFFFFFF);

		boolean backHovered = isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22);
		NightverixUi.button(context, backButtonX, backButtonY, backButtonWidth, 22, backHovered, false);
		NightverixUi.center(context, this.textRenderer, "<- Volver", backButtonX + backButtonWidth / 2, backButtonY + 7, 0xFFFFFFFF);

		super.render(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubleClick) {
		int mouseX = (int) click.x();
		int mouseY = (int) click.y();

		if (click.button() != 0) {
			return super.mouseClicked(click, doubleClick);
		}

		if (isOver(mouseX, mouseY, minusX, valueRowY, 24, 22)) {
			ParticleReducerModule.setReductionPercent(ParticleReducerModule.getReductionPercent() - 10);
			return true;
		}
		if (isOver(mouseX, mouseY, plusX, valueRowY, 24, 22)) {
			ParticleReducerModule.setReductionPercent(ParticleReducerModule.getReductionPercent() + 10);
			return true;
		}
		if (isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22)) {
			this.client.setScreen(parent);
			return true;
		}
		if (isOver(mouseX, mouseY, panelX, panelY, panelWidth, panelHeight)) {
			return true;
		}
		return super.mouseClicked(click, doubleClick);
	}

	private boolean isOver(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
	}

	@Override
	public boolean shouldPause() {
		return true;
	}
}
