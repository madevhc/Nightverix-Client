package net.nightverix.hud.client.hud;

import net.minecraft.client.gui.DrawContext;

public final class HudStyle {
	public static final int TEXT_COLOR = 0xFFFFFFFF;
	public static final int ACCENT_COLOR = 0xFF8C7BFF;
	public static final int LINE_HEIGHT = 10;

	private HudStyle() {
	}

	public static void drawBorder(DrawContext drawContext, int x, int y, int width, int height, int color) {
		drawContext.fill(x, y, x + width, y + 1, color);
		drawContext.fill(x, y + height - 1, x + width, y + height, color);
		drawContext.fill(x, y, x + 1, y + height, color);
		drawContext.fill(x + width - 1, y, x + width, y + height, color);
	}

    public static void fillRounded(DrawContext c,int x,int y,int w,int h,int radius,int color) {
        if(w<=0||h<=0) return;
        int r=Math.max(0,Math.min(radius,Math.min(w,h)/2));
        if(r==0) { c.fill(x,y,x+w,y+h,color); return; }
        c.fill(x+r,y,x+w-r,y+h,color);
        c.fill(x,y+r,x+w,y+h-r,color);
        for(int row=0;row<r;row++) {
            int inset=cornerInset(r,row);
            c.fill(x+inset,y+row,x+w-inset,y+row+1,color);
            c.fill(x+inset,y+h-1-row,x+w-inset,y+h-row,color);
        }
    }
    public static void drawBorderRounded(DrawContext c,int x,int y,int w,int h,int radius,int color) {
        if(w<=0||h<=0) return;
        int r=Math.max(0,Math.min(radius,Math.min(w,h)/2));
        if(r==0) { drawBorder(c,x,y,w,h,color); return; }
        c.fill(x+r,y,x+w-r,y+1,color);
        c.fill(x+r,y+h-1,x+w-r,y+h,color);
        c.fill(x,y+r,x+1,y+h-r,color);
        c.fill(x+w-1,y+r,x+w,y+h-r,color);
        for(int row=0;row<r;row++) {
            int inset=cornerInset(r,row);
            int top=y+row;
            int bottom=y+h-1-row;
            c.fill(x+inset,top,x+inset+1,top+1,color);
            c.fill(x+w-1-inset,top,x+w-inset,top+1,color);
            c.fill(x+inset,bottom,x+inset+1,bottom+1,color);
            c.fill(x+w-1-inset,bottom,x+w-inset,bottom+1,color);
        }
    }
    private static int cornerInset(int radius,int row) {
        double vertical=radius-row-0.5;
        return Math.max(0,radius-(int)Math.sqrt(Math.max(0,radius*radius-vertical*vertical)));
    }
}
