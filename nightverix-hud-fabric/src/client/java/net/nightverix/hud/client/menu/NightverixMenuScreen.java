package net.nightverix.hud.client.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixFonts;
import net.nightverix.hud.client.hud.NightverixUi;
import net.nightverix.hud.client.screenshot.ScreenshotsScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.lwjgl.glfw.GLFW;

public final class NightverixMenuScreen extends Screen {
	private enum Mode { LIST, POSITION }


	private static final Identifier LOGO_TEXTURE = Identifier.of("nightverix-hud", "textures/gui/nightverix_logo.png");
	private static final int LOGO_SOURCE_WIDTH = 1933;
	private static final int LOGO_SOURCE_HEIGHT = 813;
	private static final int LOGO_DRAW_WIDTH = 125;
	private static final int LOGO_DRAW_HEIGHT = 53;


	private static final int CARD_WIDTH = 142;
	private static final int CARD_HEIGHT = 108;
	private static final int CARD_GAP = 10;
	private static final int MIN_COLUMNS = 1;
	private static final int MAX_COLUMNS = 4;
	private static final int ICON_SIZE = 22;
	private static final int GEAR_SIZE = 14;
	private static final int TOGGLE_HEIGHT = 18;
	private static final int PANEL_PADDING = 18;
	private static final int EDIT_BUTTON_HEIGHT = 26;
	private static final int PANEL_HEADER_HEIGHT = 58;
	private static final int PANEL_FOOTER_HEIGHT = 68;


	private static final int SNAP_MARGIN_PX = 6;
	private static final int BOX_PADDING = 3;

	private static final int STAR_COUNT = 55;
	private static final long STAR_SEED = 20260117L;

	private final HudModuleManager manager = HudModuleManager.get();
	private final List<Box> boxes = new ArrayList<>();
	private final List<Card> cards = new ArrayList<>();
	private final List<Star> stars = new ArrayList<>();

	private Mode mode = Mode.LIST;
	private int filter = 0;
	private Box dragging = null;
	private int dragOffsetX;
	private int dragOffsetY;

	private float listScale = 1;
	private int sidebarWidth;
	private int columns;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int gridX;
	private int gridY;
	private int gridWidth;
	private int viewportHeight;
	private int maxScroll;
	private int scrollOffset;
	private int editPositionButtonY;
	private int backToListButtonX;
	private int backToListButtonY;
	private int backToListButtonWidth;
	private String searchQuery = "";
	private boolean searchFocused;
	private boolean searchAvailable;
	private int searchX;
	private int searchY;
	private int searchWidth;
	private long openedAtNanos;

	public NightverixMenuScreen() {
		super(Text.literal("Nightverix Client"));
	}

	@Override
	protected void init() {
		super.init();
		if (openedAtNanos == 0L) openedAtNanos = System.nanoTime();

		boxes.clear();
		for (HudModule module : manager.getModules()) {
			if (module.isPositionable()) {
				boxes.add(new Box(module));
			}
		}

		layoutListMode();

		backToListButtonWidth = 140;
		backToListButtonX = this.width / 2 - backToListButtonWidth / 2;
		backToListButtonY = 10;
	}

	private void layoutListMode() {
		String needle = searchQuery.trim().toLowerCase(Locale.ROOT);
		List<HudModule> modules = manager.getModules().stream()
				.filter(m -> filter == 0 || (filter == 1 ? manager.isEnabled(m) : m.hasSettings()))
				.filter(m -> needle.isEmpty()
						|| m.getDisplayName().toLowerCase(Locale.ROOT).contains(needle)
						|| m.getId().toLowerCase(Locale.ROOT).contains(needle))
				.toList();

		double guiScale = client.getWindow().getScaleFactor();
        listScale = (float)(Math.min(0.95 + 0.20 * guiScale, Math.min(width * guiScale / 440.0, height * guiScale / 330.0)) / guiScale);
        int layoutWidth = (int)(width / listScale);
        int layoutHeight = (int)(height / listScale);
        sidebarWidth = layoutWidth >= 540 ? 112 : 0;
        int maxPanelWidth = Math.min(layoutWidth - 40, 760) - sidebarWidth;
		columns = MAX_COLUMNS;
		while (columns > MIN_COLUMNS && columnsWidth(columns) + PANEL_PADDING * 2 > maxPanelWidth) {
			columns--;
		}

		int rows = (modules.size() + columns - 1) / columns;
		gridWidth = columnsWidth(columns);
		int fullGridHeight = rows * CARD_HEIGHT + Math.max(0, rows - 1) * CARD_GAP;

		panelWidth = gridWidth + PANEL_PADDING * 2 + sidebarWidth;
		int maxPanelHeight = Math.min(layoutHeight - 40, 440);
		int naturalPanelHeight = PANEL_HEADER_HEIGHT + Math.max(CARD_HEIGHT, fullGridHeight) + PANEL_FOOTER_HEIGHT;
		panelHeight = Math.min(naturalPanelHeight, maxPanelHeight);
		panelX = (layoutWidth - panelWidth) / 2;
		panelY = Math.max(10, (layoutHeight - panelHeight) / 2);
		searchAvailable = panelWidth >= 390;
		searchWidth = searchAvailable ? 112 : 0;
		searchX = panelX + panelWidth - searchWidth - 42;
		searchY = panelY + 14;

		gridX = panelX + PANEL_PADDING + sidebarWidth;
		gridY = panelY + PANEL_HEADER_HEIGHT + (sidebarWidth == 0 ? 32 : 0);
		viewportHeight = Math.max(20, panelHeight - PANEL_HEADER_HEIGHT - PANEL_FOOTER_HEIGHT - (sidebarWidth == 0 ? 32 : 0));
		maxScroll = Math.max(0, fullGridHeight - viewportHeight);
		scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

		cards.clear();
		for (int i = 0; i < modules.size(); i++) {
			int col = i % columns;
			int row = i / columns;
			int cardX = gridX + col * (CARD_WIDTH + CARD_GAP);
			int cardY = gridY + row * (CARD_HEIGHT + CARD_GAP);
			cards.add(new Card(modules.get(i), cardX, cardY));
		}

		editPositionButtonY = gridY + viewportHeight + 16;

		generateStars();
	}

	private int columnsWidth(int cols) {
		return cols * CARD_WIDTH + (cols - 1) * CARD_GAP;
	}

	private void generateStars() {
		Random random = new Random(STAR_SEED);
		stars.clear();
		for (int i = 0; i < STAR_COUNT; i++) {
			int dx = -1;
			int dy = -1;
			for (int attempt = 0; attempt < 12; attempt++) {
				int candidateX = random.nextInt(panelWidth);
				int candidateY = random.nextInt(panelHeight);
				if (!overlapsAnyCard(candidateX, candidateY)) {
					dx = candidateX;
					dy = candidateY;
					break;
				}
			}
			if (dx < 0) {
				continue;
			}
			int size = random.nextInt(2) + 1;
			int alpha = 0xB0 + random.nextInt(0x50);
			stars.add(new Star(dx, dy, size, alpha));
		}
	}

	private boolean overlapsAnyCard(int dx, int dy) {
		int absX = panelX + dx;
		int absY = panelY + dy;
		int margin = 4;
		for (Card card : cards) {
			if (absX >= card.x - margin && absX <= card.x + CARD_WIDTH + margin
					&& absY >= card.y - margin && absY <= card.y + CARD_HEIGHT + margin) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		NightverixUi.beginFrame();
		NightverixUi.backdrop(context, this.width, this.height);

		if (mode == Mode.LIST) {
			context.getMatrices().pushMatrix();
            context.getMatrices().scale(listScale, listScale);
            try { renderListMode(context, (int)(mouseX / listScale), (int)(mouseY / listScale)); }
            finally { context.getMatrices().popMatrix(); }
		} else {
			renderPositionMode(context, mouseX, mouseY);
		}

		super.render(context, mouseX, mouseY, delta);
	}


	private void renderListMode(DrawContext context, int mouseX, int mouseY) {
        drawGlassPanel(context,panelX,panelY,panelWidth,panelHeight);
        context.drawTexture(RenderPipelines.GUI_TEXTURED,LOGO_TEXTURE,panelX+18,panelY+13,0F,0F,76,32,LOGO_SOURCE_WIDTH,LOGO_SOURCE_HEIGHT,LOGO_SOURCE_WIDTH,LOGO_SOURCE_HEIGHT,-1);
        NightverixUi.text(context,textRenderer,"CONFIGURAR HUD",panelX+105,panelY+15,0xFFF3F1FF);
        long enabled=manager.getModules().stream().filter(manager::isEnabled).count();
        NightverixUi.text(context,textRenderer,enabled+" activos de "+manager.getModules().size(),panelX+105,panelY+30,0xFFAFA8C2);
        NightverixUi.sectionRule(context,panelX+18,panelY+47,panelWidth-36);
        if (searchAvailable) drawSearch(context, mouseX, mouseY);
        int closeX=panelX+panelWidth-32;
        NightverixUi.button(context,closeX,panelY+12,20,20,mouseX>=closeX&&mouseX<closeX+20&&mouseY>=panelY+12&&mouseY<panelY+32,false);
        NightverixUi.center(context,textRenderer,"×",closeX+10,panelY+17,0xFFDDD9EF);
        String[] labels={"Todos","Activos","Con ajustes"};
        for(int i=0;i<3;i++) {
            int x=tabX(i), y=tabY(i), w=tabWidth();
            boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+24;
            HudStyle.fillRounded(context,x,y,w,24,5,filter==i?0xFF493A72:hover?0xFF282534:0xFF1C1B26);
            NightverixUi.center(context,textRenderer,labels[i],x+w/2,y+8,filter==i?0xFFFFFFFF:0xFFB3AEC8);
        }
        if(sidebarWidth>0) {
            NightverixUi.text(context,textRenderer,"TU HUD",panelX+18,gridY+112,0xFF817A96);
            NightverixUi.text(context,textRenderer,"Elige qué ves",panelX+18,gridY+130,0xFFCAC4D7);
            NightverixUi.text(context,textRenderer,"y dónde aparece.",panelX+18,gridY+144,0xFFACA5BC);
        }
        context.enableScissor(gridX,gridY,gridX+gridWidth,gridY+viewportHeight);
        for(Card card:cards) drawCard(context,card,mouseX,mouseY);
        if(cards.isEmpty()) NightverixUi.center(context,textRenderer,searchQuery.isBlank()?"No hay módulos en este filtro":"No encontramos \""+searchQuery+"\"",gridX+gridWidth/2,gridY+25,0xFFA6A0B8);
        context.disableScissor();
        if(maxScroll>0) drawScrollbar(context);
        NightverixUi.button(context,footerButtonX(0),editPositionButtonY,footerButtonWidth(0),EDIT_BUTTON_HEIGHT,isOverEditPositionButton(mouseX,mouseY),true);
        NightverixUi.center(context,textRenderer,"Editar HUD",footerButtonX(0)+footerButtonWidth(0)/2,editPositionButtonY+9,0xFFFFFFFF);
        NightverixUi.button(context,footerButtonX(1),editPositionButtonY,footerButtonWidth(1),EDIT_BUTTON_HEIGHT,isOverScreenshotsButton(mouseX,mouseY),false);
        NightverixUi.center(context,textRenderer,"Capturas",footerButtonX(1)+footerButtonWidth(1)/2,editPositionButtonY+9,0xFFE0DDEC);
        NightverixUi.center(context,textRenderer,enabled+" activos · ESC para volver",panelX+panelWidth/2,editPositionButtonY+EDIT_BUTTON_HEIGHT+9,0xFF8E899F);
    }

	private static final int[] FOOTER_BUTTON_WEIGHTS = {2, 1};

	private int footerButtonWidth(int index) {
		int totalWidth = panelWidth - PANEL_PADDING * 2;
		int totalGaps = 8 * (FOOTER_BUTTON_WEIGHTS.length - 1);
		int totalWeight = 0;
		for (int w : FOOTER_BUTTON_WEIGHTS) {
			totalWeight += w;
		}
		return (totalWidth - totalGaps) * FOOTER_BUTTON_WEIGHTS[index] / totalWeight;
	}

	private int footerButtonX(int index) {
		int x = panelX + PANEL_PADDING;
		for (int i = 0; i < index; i++) {
			x += footerButtonWidth(i) + 8;
		}
		return x;
	}

	private boolean isOverScreenshotsButton(int mouseX, int mouseY) {
		return isOverFooterButton(1, mouseX, mouseY);
	}

	private boolean isOverFooterButton(int index, int mouseX, int mouseY) {
		int left = footerButtonX(index);
		int right = left + footerButtonWidth(index);
		return mouseX >= left && mouseX <= right && mouseY >= editPositionButtonY && mouseY <= editPositionButtonY + EDIT_BUTTON_HEIGHT;
	}

    private void drawGlassPanel(DrawContext context, int x, int y, int w, int h) {
        NightverixUi.panel(context,x,y,w,h);
    }

    private void drawSearch(DrawContext context, int mouseX, int mouseY) {
        boolean hover = mouseX >= searchX && mouseX < searchX + searchWidth && mouseY >= searchY && mouseY < searchY + 20;
        HudStyle.fillRounded(context, searchX, searchY, searchWidth, 20, 5, searchFocused ? 0xFF302C40 : (hover ? 0xFF292634 : 0xD91C1B27));
        HudStyle.drawBorderRounded(context, searchX, searchY, searchWidth, 20, 5, searchFocused ? 0xFF8D7DDE : 0xFF403D50);
        HudStyle.drawBorderRounded(context, searchX + 7, searchY + 5, 7, 7, 4, 0xFFBEB5D4);
        context.fill(searchX + 13, searchY + 12, searchX + 17, searchY + 14, 0xFFBEB5D4);
        String visible = searchQuery.isBlank() ? "Buscar" : searchQuery;
        int color = searchQuery.isBlank() ? 0xFF8C849E : 0xFFE5E0F0;
        NightverixUi.text(context, textRenderer, visible, searchX + 22, searchY + 6, color);
        if (!searchQuery.isBlank()) {
            NightverixUi.center(context, textRenderer, "×", searchX + searchWidth - 9, searchY + 6, 0xFFC8C1D8);
        }
    }

	private void drawScrollbar(DrawContext context) {
		int trackX = gridX + gridWidth + 6;
		int trackHeight = viewportHeight;
		int thumbHeight = Math.max(20, trackHeight * viewportHeight / (viewportHeight + maxScroll));
		int thumbY = gridY + (trackHeight - thumbHeight) * scrollOffset / Math.max(1, maxScroll);

		context.fill(trackX, gridY, trackX + 4, gridY + trackHeight, 0x30FFFFFF);
		context.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xA08C7BFF);
	}

    private int tabWidth() { return sidebarWidth > 0 ? sidebarWidth-12 : (gridWidth-8)/3; }
    private int tabX(int index) { return sidebarWidth > 0 ? panelX+18 : gridX+index*(tabWidth()+4); }
    private int tabY(int index) { return sidebarWidth > 0 ? gridY+index*30 : panelY+PANEL_HEADER_HEIGHT-2; }

    private void drawCard(DrawContext context, Card card, int mouseX, int mouseY) {
        int y=card.y-scrollOffset;
        if(y+CARD_HEIGHT<gridY||y>gridY+viewportHeight) return;
        boolean enabled=manager.isEnabled(card.module), hover=card.contains(mouseX,mouseY,scrollOffset);
        NightverixUi.card(context,card.x,y,CARD_WIDTH,CARD_HEIGHT,enabled,hover);
        HudStyle.fillRounded(context,card.x+10,y+11,26,26,7,enabled?0xFF413866:0xFF2C2A38);
        NightverixUi.icon(context,card.module.getId(),card.x+15,y+16,enabled?0xFFCDBFFF:0xFFA19AAE);
        String name=card.module.getDisplayName();
        while(textRenderer.getWidth(NightverixFonts.semibold(name))>CARD_WIDTH-52&&name.length()>2) name=name.substring(0,name.length()-2)+"…";
        context.drawText(textRenderer,NightverixFonts.semibold(name),card.x+43,y+15,0xFFF0EDF8,false);
        NightverixUi.text(context,textRenderer,card.module.hasSettings()?"Personalizable":"Módulo",card.x+43,y+28,0xFF9891A9);
        if(card.module.hasSettings()) {
            HudStyle.fillRounded(context,card.x+8,y+51,CARD_WIDTH-16,20,4,isOverGear(card,y,mouseX,mouseY)?0xFF403B52:0xA92A2836);
            NightverixUi.text(context,textRenderer,"Ajustes",card.x+16,y+57,0xFFE3DDEE);
            NightverixUi.center(context,textRenderer,"›",card.x+CARD_WIDTH-19,y+57,0xFFD7CEEC);
        } else {
            NightverixUi.text(context,textRenderer,"Sin opciones adicionales",card.x+16,y+57,0xFF878094);
        }
        NightverixUi.text(context,textRenderer,enabled?"ACTIVO":"INACTIVO",card.x+12,y+88,enabled?0xFFDAD3FF:0xFFAAA3B5);
        NightverixUi.switchControl(context,card.x+CARD_WIDTH-40,y+84,28,15,enabled,hover);
    }

    private boolean isOverGear(Card card, int cardY, int mouseX, int mouseY) {
        return mouseX>=card.x+8&&mouseX<card.x+CARD_WIDTH-8&&mouseY>=cardY+51&&mouseY<cardY+71;
    }

	private boolean isOverEditPositionButton(int mouseX, int mouseY) {
		return isOverFooterButton(0, mouseX, mouseY);
	}


	private void renderPositionMode(DrawContext context, int mouseX, int mouseY) {
		MinecraftClient mc = this.client;
		int screenWidth = mc.getWindow().getScaledWidth();
		int screenHeight = mc.getWindow().getScaledHeight();

		for (Box box : boxes) {
			if (!manager.isEnabled(box.module)) {
				continue;
			}

			if (box.module.getWidth(mc) <= 0 || box.module.getHeight(mc) <= 0) continue;
			box.refreshSize(mc);
			if (box != dragging) {
				box.syncPositionFromState(screenWidth, screenHeight);
			}

			boolean hovered = box.contains(mouseX, mouseY) || box == dragging;

			int borderColor = hovered ? 0xFF8C7BFF : 0x50FFFFFF;
			context.fill(box.x - BOX_PADDING, box.y - BOX_PADDING, box.x + box.width + BOX_PADDING, box.y + box.height + BOX_PADDING, 0x30000000);
			HudStyle.drawBorder(context, box.x - BOX_PADDING, box.y - BOX_PADDING, box.width + BOX_PADDING * 2, box.height + BOX_PADDING * 2, borderColor);

			box.module.render(mc, context, box.x, box.y);

			if (hovered) {
				NightverixUi.text(context, mc.textRenderer, box.module.getDisplayName(), box.x, Math.max(4, box.y - BOX_PADDING - 11), 0xFFFFFFFF);
			}
		}

		boolean backHovered = isOverBackToListButton(mouseX, mouseY);
		context.fill(backToListButtonX, backToListButtonY, backToListButtonX + backToListButtonWidth, backToListButtonY + 20,
				backHovered ? 0xFF8C7BFF : 0xD0121016);
		HudStyle.drawBorder(context, backToListButtonX, backToListButtonY, backToListButtonWidth, 20, 0x40FFFFFF);
		NightverixUi.center(context, this.textRenderer, "← Volver a la lista",
				backToListButtonX + backToListButtonWidth / 2, backToListButtonY + 6, 0xFFFFFFFF);

		NightverixUi.center(context, this.textRenderer,
				"Arrastra para mover · click derecho activa/desactiva",
				this.width / 2, backToListButtonY + 26, 0xFF9A9AA2);
	}

	private boolean isOverBackToListButton(int mouseX, int mouseY) {
		return mouseX >= backToListButtonX && mouseX <= backToListButtonX + backToListButtonWidth
				&& mouseY >= backToListButtonY && mouseY <= backToListButtonY + 20;
	}


	@Override
	public boolean mouseClicked(Click click, boolean doubleClick) {
		int mouseX = (int) click.x();
		int mouseY = (int) click.y();

		if (mode == Mode.LIST) {
            mouseX=(int)(mouseX/listScale); mouseY=(int)(mouseY/listScale);
            if(click.button()==0) {
                if (searchAvailable && mouseX >= searchX && mouseX < searchX + searchWidth && mouseY >= searchY && mouseY < searchY + 20) {
                    if (!searchQuery.isBlank() && mouseX >= searchX + searchWidth - 20) {
                        searchQuery = "";
                        layoutListMode();
                    }
                    searchFocused = true;
                    return true;
                }
                searchFocused = false;
                if(mouseX>=panelX+panelWidth-32&&mouseX<panelX+panelWidth-12&&mouseY>=panelY+12&&mouseY<panelY+32) { close(); return true; }
                for(int i=0;i<3;i++) if(mouseX>=tabX(i)&&mouseX<tabX(i)+tabWidth()&&mouseY>=tabY(i)&&mouseY<tabY(i)+24) { filter=i;scrollOffset=0;layoutListMode();return true; }
            }
			boolean insideViewport = mouseX >= gridX && mouseX <= gridX + gridWidth
					&& mouseY >= gridY && mouseY <= gridY + viewportHeight;
			if (click.button() == 0) {
				if (insideViewport) {
					for (Card card : cards) {
						int cardY = card.y - scrollOffset;
						if (card.module.hasSettings() && isOverGear(card, cardY, mouseX, mouseY)) {
							card.module.openSettings(this.client, this);
							return true;
						}
						if (card.contains(mouseX, mouseY, scrollOffset) && mouseY >= cardY+85 && mouseY < cardY+103) {
							manager.setEnabled(card.module, !manager.isEnabled(card.module));
                            layoutListMode();
							return true;
						}
					}
				}
				if (isOverEditPositionButton(mouseX, mouseY)) {
					mode = Mode.POSITION;
					return true;
				}
				if (isOverScreenshotsButton(mouseX, mouseY)) {
					MinecraftClient.getInstance().setScreen(new ScreenshotsScreen());
					return true;
				}
			}
			if (isOverPanel(mouseX, mouseY)) {
				return true;
			}
			return super.mouseClicked(click, doubleClick);
		}

		if (click.button() == 0 && isOverBackToListButton(mouseX, mouseY)) {
			mode = Mode.LIST;
			return true;
		}
		for (Box box : boxes) {
			if (!manager.isEnabled(box.module) || box.module.getWidth(client) <= 0 || box.module.getHeight(client) <= 0 || !box.contains(mouseX, mouseY)) {
				continue;
			}
			if (click.button() == 1) {
				manager.setEnabled(box.module, false);
				return true;
			}
			if (click.button() == 0) {
				dragging = box;
				dragOffsetX = mouseX - box.x;
				dragOffsetY = mouseY - box.y;
				return true;
			}
		}
		return super.mouseClicked(click, doubleClick);
	}

    @Override
    public boolean charTyped(CharInput input) {
        if (mode == Mode.LIST && searchFocused && input.isValidChar()) {
            if (searchQuery.length() < 32) {
                searchQuery += input.asString();
                scrollOffset = 0;
                layoutListMode();
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (mode == Mode.LIST && searchFocused && input.key() == GLFW.GLFW_KEY_BACKSPACE) {
            if (!searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.offsetByCodePoints(searchQuery.length(), -1));
                scrollOffset = 0;
                layoutListMode();
            }
            return true;
        }
        return super.keyPressed(input);
    }

	@Override
	public boolean mouseDragged(Click click, double deltaX, double deltaY) {
		if (mode == Mode.POSITION && dragging != null && click.button() == 0) {
			MinecraftClient mc = this.client;
			int screenWidth = mc.getWindow().getScaledWidth();
			int screenHeight = mc.getWindow().getScaledHeight();

			int newX = (int) click.x() - dragOffsetX;
			int newY = (int) click.y() - dragOffsetY;
			dragging.x = snap(newX, dragging.width, screenWidth);
			dragging.y = snap(newY, dragging.height, screenHeight);
			return true;
		}
		return super.mouseDragged(click, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (mode == Mode.POSITION && dragging != null && click.button() == 0) {
			MinecraftClient mc = this.client;
			float normX = (float) dragging.x / mc.getWindow().getScaledWidth();
			float normY = (float) dragging.y / mc.getWindow().getScaledHeight();
			manager.setPosition(dragging.module, normX, normY);
			dragging = null;
			return true;
		}
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (mode == Mode.LIST && maxScroll > 0 && isOverPanel((int)(mouseX/listScale), (int)(mouseY/listScale))) {
			scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (verticalAmount * 16)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	private boolean isOverPanel(int mouseX, int mouseY) {
		return mouseX >= panelX && mouseX <= panelX + panelWidth && mouseY >= panelY && mouseY <= panelY + panelHeight;
	}

	private int snap(int value, int size, int screenSize) {
        int min = BOX_PADDING + 1;
        int max = Math.max(min, screenSize - size - min);
        if (Math.abs(value - min) <= SNAP_MARGIN_PX) return min;
        if (Math.abs(value - max) <= SNAP_MARGIN_PX) return max;
        return Math.max(min, Math.min(value, max));
    }

	@Override
	public boolean shouldPause() {
		return true;
	}

	@Override
	public void removed() {
		manager.save();
		super.removed();
	}

	private static final class Star {
		final int dx;
		final int dy;
		final int size;
		final int alpha;

		Star(int dx, int dy, int size, int alpha) {
			this.dx = dx;
			this.dy = dy;
			this.size = size;
			this.alpha = alpha;
		}
	}

	private static final class Card {
		final HudModule module;
		final int x;
		final int y;

		Card(HudModule module, int x, int y) {
			this.module = module;
			this.x = x;
			this.y = y;
		}

		boolean contains(int mx, int my, int scrollOffset) {
			int screenY = y - scrollOffset;
			return mx >= x && mx <= x + CARD_WIDTH && my >= screenY && my <= screenY + CARD_HEIGHT;
		}
	}

	private static final class Box {
		final HudModule module;
		int x;
		int y;
		int width;
		int height;

		Box(HudModule module) {
			this.module = module;
		}

		void refreshSize(MinecraftClient client) {
			width = Math.max(module.getWidth(client), 4);
			height = Math.max(module.getHeight(client), 4);
		}

		void syncPositionFromState(int screenWidth, int screenHeight) {
			HudModuleState state = HudModuleManager.get().stateOf(module);
			x = Math.max(4, Math.min(Math.round(state.x * screenWidth), screenWidth - width - 4));
			y = Math.max(4, Math.min(Math.round(state.y * screenHeight), screenHeight - height - 4));
		}

		boolean contains(int mx, int my) {
			return mx >= x - 3 && mx <= x + width + 3 && my >= y - 3 && my <= y + height + 3;
		}
	}
}
