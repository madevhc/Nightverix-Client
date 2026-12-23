package net.nightverix.hud.client.screenshot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.menu.NightverixMenuScreen;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ScreenshotsScreen extends Screen {
	private static final int MAX_FILES = 200;
	private static final int THUMB_WIDTH = 128;
	private static final int THUMB_HEIGHT = 72;
	private static final int CARD_WIDTH = 144;
	private static final int CARD_HEIGHT = THUMB_HEIGHT + 10 + 16;
	private static final int CARD_GAP = 12;
	private static final int MIN_COLUMNS = 2;
	private static final int MAX_COLUMNS = 5;
	private static final int PANEL_PADDING = 18;
	private static final int HEADER_HEIGHT = 44;
	private static final int FOOTER_HEIGHT = 44;
	private static final int PREVIEW_MAX_WIDTH = 640;
	private static final int PREVIEW_MAX_HEIGHT = 400;

	private final List<File> files = new ArrayList<>();
	private final Map<File, LoadedImage> thumbnailCache = new HashMap<>();
	private final Set<Identifier> registeredTextures = new HashSet<>();
	private final List<Card> cards = new ArrayList<>();

	private int nextTextureIndex = 0;

	private int columns;
	private int panelX, panelY, panelWidth, panelHeight;
	private int gridX, gridY, gridWidth, viewportHeight, maxScroll, scrollOffset;
	private int openFolderButtonX, openFolderButtonY, openFolderButtonWidth;
	private int backButtonX, backButtonY, backButtonWidth;

	private File previewFile;
	private LoadedImage previewImage;
	private boolean previewFailed;
	private File pendingDeleteFile;

	public ScreenshotsScreen() {
		super(Text.literal("Capturas de Nightverix"));
	}

	@Override
	protected void init() {
		super.init();
		scanFiles();
		layout();
	}

	private void scanFiles() {
		files.clear();
		File dir = screenshotsDir();
		File[] found = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
		if (found == null) {
			return;
		}
		List<File> sorted = new ArrayList<>(Arrays.asList(found));
		sorted.sort(Comparator.comparingLong(File::lastModified).reversed());
		if (sorted.size() > MAX_FILES) {
			sorted = sorted.subList(0, MAX_FILES);
		}
		files.addAll(sorted);
	}

	private File screenshotsDir() {
		return new File(this.client.runDirectory, ScreenshotRecorder.SCREENSHOTS_DIRECTORY);
	}

	private void layout() {
		int maxPanelWidth = Math.max(CARD_WIDTH + PANEL_PADDING * 2, (int) (this.width * 0.85));
		columns = MAX_COLUMNS;
		while (columns > MIN_COLUMNS && columnsWidth(columns) + PANEL_PADDING * 2 > maxPanelWidth) {
			columns--;
		}

		int rows = files.isEmpty() ? 1 : (files.size() + columns - 1) / columns;
		gridWidth = columnsWidth(columns);
		int fullGridHeight = rows * (CARD_HEIGHT + CARD_GAP);

		panelWidth = gridWidth + PANEL_PADDING * 2;
		int maxPanelHeight = this.height - 30;
		int naturalPanelHeight = HEADER_HEIGHT + fullGridHeight + FOOTER_HEIGHT;
		panelHeight = Math.min(naturalPanelHeight, maxPanelHeight);
		panelX = (this.width - panelWidth) / 2;
		panelY = Math.max(10, (this.height - panelHeight) / 2);

		gridX = panelX + PANEL_PADDING;
		gridY = panelY + HEADER_HEIGHT;
		viewportHeight = panelHeight - HEADER_HEIGHT - FOOTER_HEIGHT;
		maxScroll = Math.max(0, fullGridHeight - viewportHeight);
		scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

		cards.clear();
		for (int i = 0; i < files.size(); i++) {
			int col = i % columns;
			int row = i / columns;
			int cardX = gridX + col * (CARD_WIDTH + CARD_GAP);
			int cardY = gridY + row * (CARD_HEIGHT + CARD_GAP);
			cards.add(new Card(files.get(i), cardX, cardY));
		}

		openFolderButtonWidth = 130;
		openFolderButtonX = panelX + panelWidth - PANEL_PADDING - openFolderButtonWidth;
		openFolderButtonY = panelY + 12;

		backButtonWidth = 110;
		backButtonX = panelX + PANEL_PADDING;
		backButtonY = panelY + panelHeight - FOOTER_HEIGHT + 11;
	}

	private int columnsWidth(int cols) {
		return cols * CARD_WIDTH + (cols - 1) * CARD_GAP;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		context.fill(0, 0, this.width, this.height, 0x88000000);

		if (previewFile != null) {
			renderPreview(context, mouseX, mouseY);
		} else {
			context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xE0121016);
			HudStyle.drawBorder(context, panelX, panelY, panelWidth, panelHeight, 0x709C8CFF);
			renderGrid(context, mouseX, mouseY);
		}

		super.render(context, mouseX, mouseY, delta);
	}

	private void renderGrid(DrawContext context, int mouseX, int mouseY) {
		String title = files.isEmpty() ? "Capturas — todavia no sacaste ninguna (F2)" : "Capturas (" + files.size() + ")";
		context.drawTextWithShadow(this.textRenderer, title, panelX + PANEL_PADDING, panelY + 16, 0xFFFFFFFF);

		boolean openFolderHovered = isOver(mouseX, mouseY, openFolderButtonX, openFolderButtonY, openFolderButtonWidth, 20);
		context.fill(openFolderButtonX, openFolderButtonY, openFolderButtonX + openFolderButtonWidth, openFolderButtonY + 20,
				openFolderHovered ? 0xFF8C7BFF : 0x30FFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, "Abrir carpeta",
				openFolderButtonX + openFolderButtonWidth / 2, openFolderButtonY + 6, 0xFFFFFFFF);

		context.enableScissor(gridX, gridY, gridX + gridWidth, gridY + viewportHeight);
		try {
			for (Card card : cards) {
				drawCard(context, card, mouseX, mouseY);
			}
		} finally {
			context.disableScissor();
		}

		if (maxScroll > 0) {
			drawScrollbar(context);
		}

		boolean backHovered = isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22);
		context.fill(backButtonX, backButtonY, backButtonX + backButtonWidth, backButtonY + 22, backHovered ? 0xFF8C7BFF : 0x30FFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, "<- Volver", backButtonX + backButtonWidth / 2, backButtonY + 7, 0xFFFFFFFF);
	}

	private void drawCard(DrawContext context, Card card, int mouseX, int mouseY) {
		int cardY = card.y - scrollOffset;
		boolean hovered = card.contains(mouseX, mouseY, scrollOffset);

		context.fill(card.x, cardY, card.x + CARD_WIDTH, cardY + CARD_HEIGHT, hovered ? 0x309C8CFF : 0x1A9C8CFF);
		HudStyle.drawBorder(context, card.x, cardY, CARD_WIDTH, CARD_HEIGHT, hovered ? 0x80AFA3FF : 0x40FFFFFF);

		int thumbX = card.x + (CARD_WIDTH - THUMB_WIDTH) / 2;
		int thumbY = cardY + 6;
		context.fill(thumbX, thumbY, thumbX + THUMB_WIDTH, thumbY + THUMB_HEIGHT, 0x60000000);

		LoadedImage thumb = getThumbnail(card.file);
		if (thumb != null) {
			int imgX = thumbX + (THUMB_WIDTH - thumb.width) / 2;
			int imgY = thumbY + (THUMB_HEIGHT - thumb.height) / 2;
			context.drawTexture(RenderPipelines.GUI_TEXTURED, thumb.id, imgX, imgY, 0.0F, 0.0F,
					thumb.width, thumb.height, thumb.width, thumb.height, thumb.width, thumb.height, -1);
		}

		String name = card.file.getName();
		if (this.textRenderer.getWidth(name) > CARD_WIDTH - 8) {
			while (name.length() > 4 && this.textRenderer.getWidth(name + "...") > CARD_WIDTH - 8) {
				name = name.substring(0, name.length() - 1);
			}
			name = name + "...";
		}
		context.drawCenteredTextWithShadow(this.textRenderer, name, card.x + CARD_WIDTH / 2, thumbY + THUMB_HEIGHT + 4, 0xFFCCCCCC);
	}

	private void drawScrollbar(DrawContext context) {
		int trackX = gridX + gridWidth + 6;
		int thumbHeight = Math.max(20, viewportHeight * viewportHeight / (viewportHeight + maxScroll));
		int thumbY = gridY + (viewportHeight - thumbHeight) * scrollOffset / Math.max(1, maxScroll);
		context.fill(trackX, gridY, trackX + 4, gridY + viewportHeight, 0x30FFFFFF);
		context.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xA08C7BFF);
	}

	private MaxImageSize maxPreviewImageSize() {
		int chromeHeight = 14 + 14 + 14 + 22 + 20;
		int maxWidth = Math.min(PREVIEW_MAX_WIDTH, Math.max(64, (int) (this.width * 0.85)));
		int maxHeight = Math.min(PREVIEW_MAX_HEIGHT, Math.max(64, this.height - chromeHeight));
		return new MaxImageSize(maxWidth, maxHeight);
	}

	private record MaxImageSize(int width, int height) {
	}

	private PreviewLayout previewLayout() {
		MaxImageSize maxSize = maxPreviewImageSize();
		int imageWidth = previewImage != null ? previewImage.width : maxSize.width() / 2;
		int imageHeight = previewImage != null ? previewImage.height : maxSize.height() / 2;

		int filenameHeight = 14;
		int blockGap = 14;
		int buttonHeight = 22;
		int totalBlockHeight = imageHeight + blockGap + filenameHeight + blockGap + buttonHeight;

		int imgY = Math.max(10, (this.height - totalBlockHeight) / 2);
		int imgX = (this.width - imageWidth) / 2;
		int filenameY = imgY + imageHeight + blockGap;
		int buttonY = filenameY + filenameHeight + blockGap - 2;

		int buttonWidth = 110;
		int gap = 10;
		int totalButtonsWidth = buttonWidth * 3 + gap * 2;
		int buttonStartX = this.width / 2 - totalButtonsWidth / 2;

		return new PreviewLayout(imgX, imgY, imageWidth, imageHeight, filenameY, buttonStartX, buttonY, buttonWidth, gap);
	}

	private void renderPreview(DrawContext context, int mouseX, int mouseY) {
		if (previewImage == null && !previewFailed) {
			MaxImageSize maxSize = maxPreviewImageSize();
			previewImage = loadImage(previewFile, maxSize.width(), maxSize.height());
			previewFailed = previewImage == null;
		}

		PreviewLayout l = previewLayout();

		context.fill(l.imgX - 6, l.imgY - 6, l.imgX + l.imageWidth + 6, l.imgY + l.imageHeight + 6, 0xE0121016);
		HudStyle.drawBorder(context, l.imgX - 6, l.imgY - 6, l.imageWidth + 12, l.imageHeight + 12, 0x709C8CFF);

		if (previewImage != null) {
			context.drawTexture(RenderPipelines.GUI_TEXTURED, previewImage.id, l.imgX, l.imgY, 0.0F, 0.0F,
					previewImage.width, previewImage.height, previewImage.width, previewImage.height, previewImage.width, previewImage.height, -1);
		} else {
			String message = previewFailed ? "No se pudo abrir esta imagen" : "Cargando...";
			context.drawCenteredTextWithShadow(this.textRenderer, message,
					this.width / 2, l.imgY + l.imageHeight / 2, 0xFFCCCCCC);
		}

		context.drawCenteredTextWithShadow(this.textRenderer, previewFile.getName(), this.width / 2, l.filenameY, 0xFFCCCCCC);

		drawPreviewButton(context, mouseX, mouseY, l.buttonStartX, l.buttonY, l.buttonWidth, "<- Volver", 0x30FFFFFF, this::isOverBackFromPreview);
		drawPreviewButton(context, mouseX, mouseY, l.buttonStartX + l.buttonWidth + l.gap, l.buttonY, l.buttonWidth, "Abrir archivo", 0x30FFFFFF, this::isOverOpenFile);

		boolean deleteArmed = pendingDeleteFile == previewFile;
		drawPreviewButton(context, mouseX, mouseY, l.buttonStartX + (l.buttonWidth + l.gap) * 2, l.buttonY, l.buttonWidth,
				deleteArmed ? "Seguro? click" : "Borrar", deleteArmed ? 0xFFE04C4C : 0x40FF5C5C, this::isOverDelete);
	}

	private record PreviewLayout(int imgX, int imgY, int imageWidth, int imageHeight, int filenameY,
			int buttonStartX, int buttonY, int buttonWidth, int gap) {
	}

	private void drawPreviewButton(DrawContext context, int mouseX, int mouseY, int x, int y, int width, String label, int baseColor, ButtonHitTest hitTest) {
		boolean hovered = hitTest.test(mouseX, mouseY, x, y, width);
		context.fill(x, y, x + width, y + 22, hovered ? 0xFF8C7BFF : baseColor);
		context.drawCenteredTextWithShadow(this.textRenderer, label, x + width / 2, y + 7, 0xFFFFFFFF);
	}

	@FunctionalInterface
	private interface ButtonHitTest {
		boolean test(int mouseX, int mouseY, int x, int y, int width);
	}

	private boolean isOverBackFromPreview(int mouseX, int mouseY, int x, int y, int width) {
		return isOver(mouseX, mouseY, x, y, width, 22);
	}

	private boolean isOverOpenFile(int mouseX, int mouseY, int x, int y, int width) {
		return isOver(mouseX, mouseY, x, y, width, 22);
	}

	private boolean isOverDelete(int mouseX, int mouseY, int x, int y, int width) {
		return isOver(mouseX, mouseY, x, y, width, 22);
	}

	private void openPreview(File file) {
		closePreviewTexture();
		previewFile = file;
		previewFailed = false;
		pendingDeleteFile = null;
	}

	private void closePreview() {
		closePreviewTexture();
		previewFile = null;
		previewFailed = false;
		pendingDeleteFile = null;
	}

	private void closePreviewTexture() {
		if (previewImage != null) {
			this.client.getTextureManager().destroyTexture(previewImage.id);
			registeredTextures.remove(previewImage.id);
			previewImage = null;
		}
	}

	private LoadedImage getThumbnail(File file) {
		if (thumbnailCache.containsKey(file)) {
			return thumbnailCache.get(file);
		}
		LoadedImage loaded = loadImage(file, THUMB_WIDTH, THUMB_HEIGHT);
		thumbnailCache.put(file, loaded);
		return loaded;
	}

	private LoadedImage loadImage(File file, int maxWidth, int maxHeight) {
		NativeImage source = null;
		try (InputStream in = new FileInputStream(file)) {
			source = NativeImage.read(NativeImage.Format.RGBA, in);
			int srcW = source.getWidth();
			int srcH = source.getHeight();
			float scale = Math.min((float) maxWidth / srcW, (float) maxHeight / srcH);
			scale = Math.min(scale, 1.0f);
			int targetW = Math.max(1, Math.round(srcW * scale));
			int targetH = Math.max(1, Math.round(srcH * scale));

			NativeImage target = new NativeImage(NativeImage.Format.RGBA, targetW, targetH, false);
			source.resizeSubRectTo(0, 0, srcW, srcH, target);

			Identifier id = Identifier.of("nightverix-hud", "screenshot/" + (nextTextureIndex++));
			NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "nightverix-screenshot-" + file.getName(), target);
			this.client.getTextureManager().registerTexture(id, texture);
			registeredTextures.add(id);
			return new LoadedImage(id, targetW, targetH);
		} catch (IOException | RuntimeException e) {
			return null;
		} finally {
			if (source != null) {
				source.close();
			}
		}
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubleClick) {
		int mouseX = (int) click.x();
		int mouseY = (int) click.y();

		if (click.button() != 0) {
			return super.mouseClicked(click, doubleClick);
		}

		if (previewFile != null) {
			PreviewLayout l = previewLayout();

			if (isOver(mouseX, mouseY, l.buttonStartX, l.buttonY, l.buttonWidth, 22)) {
				closePreview();
				return true;
			}
			if (isOver(mouseX, mouseY, l.buttonStartX + l.buttonWidth + l.gap, l.buttonY, l.buttonWidth, 22)) {
				Util.getOperatingSystem().open(previewFile);
				return true;
			}
			int deleteX = l.buttonStartX + (l.buttonWidth + l.gap) * 2;
			if (isOver(mouseX, mouseY, deleteX, l.buttonY, l.buttonWidth, 22)) {
				if (pendingDeleteFile == previewFile) {
					deleteCurrentPreview();
				} else {
					pendingDeleteFile = previewFile;
				}
				return true;
			}
			return true;
		}

		if (isOver(mouseX, mouseY, openFolderButtonX, openFolderButtonY, openFolderButtonWidth, 20)) {
			Util.getOperatingSystem().open(screenshotsDir());
			return true;
		}
		if (isOver(mouseX, mouseY, backButtonX, backButtonY, backButtonWidth, 22)) {
			this.client.setScreen(new NightverixMenuScreen());
			return true;
		}
		if (mouseX >= gridX && mouseX <= gridX + gridWidth && mouseY >= gridY && mouseY <= gridY + viewportHeight) {
			for (Card card : cards) {
				if (card.contains(mouseX, mouseY, scrollOffset)) {
					openPreview(card.file);
					return true;
				}
			}
		}
		return true;
	}

	private void deleteCurrentPreview() {
		File file = previewFile;
		closePreview();
		if (file != null && file.delete()) {
			files.remove(file);
			LoadedImage cached = thumbnailCache.remove(file);
			if (cached != null) {
				this.client.getTextureManager().destroyTexture(cached.id);
				registeredTextures.remove(cached.id);
			}
			layout();
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (previewFile == null && maxScroll > 0) {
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

	@Override
	public void removed() {
		for (Identifier id : registeredTextures) {
			this.client.getTextureManager().destroyTexture(id);
		}
		registeredTextures.clear();
		thumbnailCache.clear();
		previewImage = null;
		super.removed();
	}

	private static final class LoadedImage {
		final Identifier id;
		final int width;
		final int height;

		LoadedImage(Identifier id, int width, int height) {
			this.id = id;
			this.width = width;
			this.height = height;
		}
	}

	private static final class Card {
		final File file;
		final int x;
		final int y;

		Card(File file, int x, int y) {
			this.file = file;
			this.x = x;
			this.y = y;
		}

		boolean contains(int mx, int my, int scrollOffset) {
			int screenY = y - scrollOffset;
			return mx >= x && mx <= x + CARD_WIDTH && my >= screenY && my <= screenY + CARD_HEIGHT;
		}
	}
}
