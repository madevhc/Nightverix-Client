package net.nightverix.hud.client.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixUi;
import net.nightverix.hud.client.hud.modules.PointerModule;

public final class PointerSettingsScreen extends Screen {
	private static final int SWATCH_SIZE = 20;
	private static final int SWATCH_GAP = 8;
	private static final int SHAPE_BUTTON_WIDTH = 90;
	private static final int SHAPE_BUTTON_HEIGHT = 22;
	private static final int SHAPE_BUTTON_GAP = 8;

	private final Screen parent;

	private int panelX, panelY, panelWidth, panelHeight;
	private int previewCenterX, previewCenterY;
	private int colorRowY, colorRowStartX;
	private int sizeRowY, sizeMinusX, sizePlusX, sizeValueCenterX;
	private int shapeRowY, shapeRowStartX;
	private int backButtonX, backButtonY, backButtonWidth;

	public PointerSettingsScreen(Screen parent) {
		super(Text.literal("Ajustes de Puntero"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		super.init();

		panelWidth = Math.min(360, Math.max(260, (int) (this.width * 0.5)));
		panelHeight = 230;
		panelX = (this.width - panelWidth) / 2;
		panelY = Math.max(10, (this.height - panelHeight) / 2);

		previewCenterX = panelX + panelWidth / 2;
		previewCenterY = panelY + 56;

		colorRowY = panelY + 100;
		int totalSwatches = PointerModule.COLOR_PALETTE.length;
		int rowWidth = totalSwatches * SWATCH_SIZE + (totalSwatches - 1) * SWATCH_GAP;
		colorRowStartX = panelX + panelWidth / 2 - rowWidth / 2;

		sizeRowY = colorRowY + SWATCH_SIZE + 22;
		sizeValueCenterX = panelX + panelWidth / 2;
		sizeMinusX = sizeValueCenterX - 55;
		sizePlusX = sizeValueCenterX + 35;

		shapeRowY = sizeRowY + 34;
		int shapeRowWidth = 3 * SHAPE_BUTTON_WIDTH + 2 * SHAPE_BUTTON_GAP;
		shapeRowStartX = panelX + panelWidth / 2 - shapeRowWidth / 2;

		backButtonWidth = 110;
		backButtonX = panelX + panelWidth / 2 - backButtonWidth / 2;
		backButtonY = panelY + panelHeight - 34;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		context.fill(0, 0, this.width, this.height, 0x88000000);
		NightverixUi.panel(context,panelX,panelY,panelWidth,panelHeight);

		NightverixUi.center(context, this.textRenderer, "Ajustes de Puntero", panelX + panelWidth / 2, panelY + 12, 0xFFFFFFFF);

		context.fill(previewCenterX - 30, previewCenterY - 24, previewCenterX + 30, previewCenterY + 24, 0x60000000);
		HudStyle.drawBorder(context, previewCenterX - 30, previewCenterY - 24, 60, 48, 0x40FFFFFF);
		PointerModule.renderAt(context, previewCenterX, previewCenterY, PointerModule.getColor(), PointerModule.getSize(), PointerModule.getShape());

		NightverixUi.text(context, this.textRenderer, "Color", panelX + 16, colorRowY - 12, 0xFFAAAAAA);
		int currentColor = PointerModule.getColor();
		for (int i = 0; i < PointerModule.COLOR_PALETTE.length; i++) {
			int swatchColor = PointerModule.COLOR_PALETTE[i];
			int x = colorRowStartX + i * (SWATCH_SIZE + SWATCH_GAP);
			boolean selected = swatchColor == currentColor;
			boolean hovered = isOver(mouseX, mouseY, x, colorRowY, SWATCH_SIZE, SWATCH_SIZE);
			context.fill(x, colorRowY, x + SWATCH_SIZE, colorRowY + SWATCH_SIZE, swatchColor);
			HudStyle.drawBorder(context, x, colorRowY, SWATCH_SIZE, SWATCH_SIZE, selected ? 0xFFFFFFFF : (hovered ? 0xC0FFFFFF : 0x60000000));
		}

		NightverixUi.text(context, this.textRenderer, "Tamaño", panelX + 16, sizeRowY - 12, 0xFFAAAAAA);
		boolean minusHovered = isOver(mouseX, mouseY, sizeMinusX, sizeRowY, 22, 20);
		boolean plusHovered = isOver(mouseX, mouseY, sizePlusX, sizeRowY, 22, 20);
		NightverixUi.button(context, sizeMinusX, sizeRowY, 22, 20, minusHovered, false);
		NightverixUi.center(context, this.textRenderer, "-", sizeMinusX + 11, sizeRowY + 6, 0xFFFFFFFF);
		NightverixUi.button(context, sizePlusX, sizeRowY, 22, 20, plusHovered, false);
		NightverixUi.center(context, this.textRenderer, "+", sizePlusX + 11, sizeRowY + 6, 0xFFFFFFFF);
		int sizePercent = Math.round(PointerModule.getSize() * 100);
		NightverixUi.center(context, this.textRenderer, sizePercent + "%", sizeValueCenterX, sizeRowY + 6, 0xFFFFFFFF);

		NightverixUi.text(context, this.textRenderer, "Forma", panelX + 16, shapeRowY - 12, 0xFFAAAAAA);
		PointerModule.Shape currentShape = PointerModule.getShape();
		drawShapeButton(context, mouseX, mouseY, shapeRowStartX, "Cruz", PointerModule.Shape.CROSS, currentShape);
		drawShapeButton(context, mouseX, mouseY, shapeRowStartX + SHAPE_BUTTON_WIDTH + SHAPE_BUTTON_GAP, "Punto", PointerModule.Shape.DOT, currentShape);
		drawShapeButton(context, mouseX, mouseY, shapeRowStartX + (SHAPE_BUTTON_WIDTH + SHAPE_BUTTON_GAP) * 2, "Círculo", PointerModule.Shape.CIRCLE, currentShape);

		boolean backHovered = isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22);
		NightverixUi.button(context, backButtonX, backButtonY, backButtonWidth, 22, backHovered, false);
		NightverixUi.center(context, this.textRenderer, "<- Volver", backButtonX + backButtonWidth / 2, backButtonY + 7, 0xFFFFFFFF);

		super.render(context, mouseX, mouseY, delta);
	}

	private void drawShapeButton(DrawContext context, int mouseX, int mouseY, int x, String label, PointerModule.Shape shape, PointerModule.Shape current) {
		boolean selected = shape == current;
		boolean hovered = isOver(mouseX, mouseY, x, shapeRowY, SHAPE_BUTTON_WIDTH, SHAPE_BUTTON_HEIGHT);
		NightverixUi.button(context, x, shapeRowY, SHAPE_BUTTON_WIDTH, SHAPE_BUTTON_HEIGHT, hovered, selected);
		NightverixUi.center(context, this.textRenderer, label, x + SHAPE_BUTTON_WIDTH / 2, shapeRowY + 7, 0xFFFFFFFF);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubleClick) {
		int mouseX = (int) click.x();
		int mouseY = (int) click.y();

		if (click.button() != 0) {
			return super.mouseClicked(click, doubleClick);
		}

		for (int i = 0; i < PointerModule.COLOR_PALETTE.length; i++) {
			int x = colorRowStartX + i * (SWATCH_SIZE + SWATCH_GAP);
			if (isOver(mouseX, mouseY, x, colorRowY, SWATCH_SIZE, SWATCH_SIZE)) {
				PointerModule.setColor(PointerModule.COLOR_PALETTE[i]);
				return true;
			}
		}

		if (isOver(mouseX, mouseY, sizeMinusX, sizeRowY, 22, 20)) {
			PointerModule.setSize(PointerModule.getSize() - 0.1F);
			return true;
		}
		if (isOver(mouseX, mouseY, sizePlusX, sizeRowY, 22, 20)) {
			PointerModule.setSize(PointerModule.getSize() + 0.1F);
			return true;
		}

		if (isOver(mouseX, mouseY, shapeRowStartX, shapeRowY, SHAPE_BUTTON_WIDTH, SHAPE_BUTTON_HEIGHT)) {
			PointerModule.setShape(PointerModule.Shape.CROSS);
			return true;
		}
		if (isOver(mouseX, mouseY, shapeRowStartX + SHAPE_BUTTON_WIDTH + SHAPE_BUTTON_GAP, shapeRowY, SHAPE_BUTTON_WIDTH, SHAPE_BUTTON_HEIGHT)) {
			PointerModule.setShape(PointerModule.Shape.DOT);
			return true;
		}
		if (isOver(mouseX, mouseY, shapeRowStartX + (SHAPE_BUTTON_WIDTH + SHAPE_BUTTON_GAP) * 2, shapeRowY, SHAPE_BUTTON_WIDTH, SHAPE_BUTTON_HEIGHT)) {
			PointerModule.setShape(PointerModule.Shape.CIRCLE);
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
