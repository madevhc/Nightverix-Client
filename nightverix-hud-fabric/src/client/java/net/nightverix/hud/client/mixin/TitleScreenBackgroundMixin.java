package net.nightverix.hud.client.mixin;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.nightverix.hud.client.hud.HudStyle;
import net.nightverix.hud.client.hud.NightverixFonts;
import net.nightverix.hud.client.hud.NightverixThemedScreens;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class TitleScreenBackgroundMixin {
    @Inject(method="renderPanoramaBackground",at=@At("TAIL"))
    private void nightverix$panoramaTint(DrawContext context,float delta,CallbackInfo ci) {
        if(NightverixThemedScreens.isThemed(this) || (Object)this instanceof MultiplayerScreen) {
            context.fillGradient(0,0,context.getScaledWindowWidth(),context.getScaledWindowHeight(),0x28301F48,0x60080814);
        }
    }

    @Inject(method="renderWithTooltip",at=@At("TAIL"))
    private void nightverix$navigation(DrawContext c,int mouseX,int mouseY,float delta,CallbackInfo ci) {
        boolean servers=(Object)this instanceof MultiplayerScreen;
        if(!servers && !((Object)this instanceof OptionsScreen)) return;
        int w=c.getScaledWindowWidth(),h=c.getScaledWindowHeight();
        var renderer=MinecraftClient.getInstance().textRenderer;
        if(servers) {
            c.fill(0,0,w,31,0xF0181822);
            HudStyle.fillRounded(c,w/2-60,6,120,20,5,0xFF302B41);
            var label=NightverixFonts.semibold("Tus servidores");
            c.drawText(renderer,label,(w-renderer.getWidth(label))/2,12,0xFFF1EBFF,false);
        }
        if(w>=520) {
            c.drawText(renderer,NightverixFonts.regular("Minecraft "+SharedConstants.getGameVersion().name()),10,h-13,0xFFC7C1D2,false);
            var brand=NightverixFonts.semibold("NIGHTVERIX");
            c.drawText(renderer,brand,w-renderer.getWidth(brand)-10,h-13,0xFFE7DFFF,false);
        }
    }
}
