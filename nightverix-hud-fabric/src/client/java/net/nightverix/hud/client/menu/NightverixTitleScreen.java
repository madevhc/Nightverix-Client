package net.nightverix.hud.client.menu;

import net.minecraft.SharedConstants;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixFonts;
import java.util.ArrayList;
import java.util.List;

public final class NightverixTitleScreen extends Screen {
    private static final Identifier LOGO=Identifier.of("nightverix-hud","textures/gui/nightverix_logo.png");
    private final List<Action> actions=new ArrayList<>();
    private float uiScale;
    private int canvasWidth,canvasHeight,mainX,mainY;
    public NightverixTitleScreen(){super(Text.literal("Nightverix Client"));}

    @Override protected void init(){
        super.init();
        double guiScale=client.getWindow().getScaleFactor();
        double preferredScale=0.8+0.15*guiScale;
        double fit=Math.min(preferredScale,Math.min(width*guiScale/800.0,height*guiScale/640.0));
        uiScale=(float)(fit/guiScale);
        canvasWidth=Math.round(width/uiScale);canvasHeight=Math.round(height/uiScale);
        mainX=canvasWidth/2-200;mainY=(int)(canvasHeight*0.40);
        actions.clear();
        actions.add(new Action(mainX,mainY,400,42,"Un jugador","player",true,()->client.setScreen(new SelectWorldScreen(this))));
        actions.add(new Action(mainX,mainY+50,400,42,"Multijugador","players",client.isMultiplayerEnabled(),()->client.setScreen(client.options.skipMultiplayerWarning?new MultiplayerScreen(this):new MultiplayerWarningScreen(this))));
        actions.add(new Action(mainX,mainY+102,196,40,"Personalizar HUD","grid",true,()->client.setScreen(new NightverixMenuScreen())));
        actions.add(new Action(mainX+204,mainY+102,196,40,"Opciones","settings",true,()->client.setScreen(new OptionsScreen(this,client.options))));
        actions.add(new Action(canvasWidth/2-96,canvasHeight-78,192,38,"Idioma","language",true,()->client.setScreen(new LanguageOptionsScreen(this,client.options,client.getLanguageManager()))));
        actions.add(new Action(canvasWidth-64,24,40,40,"","close",true,()->client.scheduleStop()));
    }

    @Override public void renderBackground(DrawContext context,int mouseX,int mouseY,float delta){
        renderPanoramaBackground(context,delta);
        context.applyBlur();
        context.fill(0,0,width,height,0x60301F48);
        context.fillGradient(0,0,width,height,0x26080814,0x9A080812);
    }

    @Override public void render(DrawContext c,int mouseX,int mouseY,float delta){
        int mx=(int)(mouseX/uiScale),my=(int)(mouseY/uiScale);
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(uiScale,uiScale);
        try {
            String user=client.getSession().getUsername();
            if(user.length()>24) user=user.substring(0,23)+"…";
            int badgeWidth=Math.max(130,textWidth(user,1.45f)+58);
            HudStyle.fillRounded(c,24,24,badgeWidth,40,9,0xEE11121B);
            icon(c,"player",38,35,0xFFA99AD9);
            text(c,user,64,36,1.45f,0xFFE8E5F0,false);
            c.drawTexture(RenderPipelines.GUI_TEXTURED,LOGO,canvasWidth/2-145,mainY-160,0F,0F,290,122,1933,813,1933,813,-1);
            for(Action action:actions) drawAction(c,action,mx,my);
            text(c,"Tu partida. Tu estilo.",canvasWidth/2,mainY+166,1.25f,0xFFC4BDD2,true);
            text(c,"Nightverix · Minecraft "+SharedConstants.getGameVersion().name(),24,canvasHeight-26,1.05f,0xFFB7AFC4,false);
            String legal="No afiliado a Mojang ni Microsoft";
            text(c,legal,canvasWidth-24-textWidth(legal,1.05f),canvasHeight-26,1.05f,0xFFB7AFC4,false);
        } finally {c.getMatrices().popMatrix();}
        super.render(c,mouseX,mouseY,delta);
    }

    private void drawAction(DrawContext c,Action a,int mx,int my){
        boolean hover=a.enabled&&a.contains(mx,my);
        HudStyle.fillRounded(c,a.x,a.y,a.w,a.h,9,!a.enabled?0xAA14131C:hover?0xF5332B48:0xEF11121A);
        if(hover) HudStyle.drawBorderRounded(c,a.x,a.y,a.w,a.h,9,0xFF9581CA);
        int color=a.enabled?0xFFF0EDF7:0xFF777180;
        float size=1.5f;
        int labelWidth=textWidth(a.label,size);
        int groupWidth=a.label.isEmpty()?18:labelWidth+30;
        int x=a.x+(a.w-groupWidth)/2;
        icon(c,a.icon,x,a.y+(a.h-18)/2,a.enabled?0xFFBCB1D1:0xFF777180);
        if(!a.label.isEmpty())text(c,a.label,x+30,a.y+(a.h-17)/2,size,color,false);
    }
    private int textWidth(String s,float scale){return Math.round(textRenderer.getWidth(NightverixFonts.semibold(s))*scale);}
    private void text(DrawContext c,String s,int x,int y,float scale,int color,boolean center){
        Text t=NightverixFonts.semibold(s);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate((float)(center?x-textWidth(s,scale)/2:x),(float)y);
        c.getMatrices().scale(scale,scale);
        c.drawText(textRenderer,t,0,0,color,false);
        c.getMatrices().popMatrix();
    }
    private void icon(DrawContext c,String type,int x,int y,int color){
        switch(type){
            case "player", "players" -> {
                HudStyle.fillRounded(c,x+6,y+1,7,7,3,color);
                HudStyle.fillRounded(c,x+3,y+10,13,7,3,color);
                if(type.equals("players")){HudStyle.drawBorderRounded(c,x-2,y+3,6,6,3,color);c.fill(x-3,y+11,x+1,y+16,color);}
            }
            case "grid" -> {for(int i=0;i<4;i++)HudStyle.drawBorderRounded(c,x+(i%2)*10,y+(i/2)*10,7,7,2,color);}
            case "close" -> {for(int i=0;i<12;i++){c.fill(x+3+i,y+3+i,x+5+i,y+5+i,color);c.fill(x+14-i,y+3+i,x+16-i,y+5+i,color);}}
            case "settings" -> {for(int i=0;i<3;i++){c.fill(x+1,y+3+i*6,x+18,y+5+i*6,color);HudStyle.fillRounded(c,x+(i==1?10:4),y+i*6,4,8,2,color);}}
            default -> {HudStyle.drawBorderRounded(c,x,y,18,18,8,color);c.fill(x,y+8,x+18,y+10,color);HudStyle.drawBorderRounded(c,x+5,y,8,18,4,color);}
        }
    }
    @Override public boolean mouseClicked(Click click,boolean doubleClick){
        if(click.button()==0){int x=(int)(click.x()/uiScale),y=(int)(click.y()/uiScale);for(Action a:actions)if(a.enabled&&a.contains(x,y)){a.run.run();return true;}}
        return super.mouseClicked(click,doubleClick);
    }
    @Override public boolean shouldCloseOnEsc(){return false;}
    @Override public boolean canInterruptOtherScreen(){return true;}
    private record Action(int x,int y,int w,int h,String label,String icon,boolean enabled,Runnable run){
        boolean contains(int mx,int my){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    }
}
