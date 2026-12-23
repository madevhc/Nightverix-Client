package net.nightverix.hud.client.mixin;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.LogoDrawer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LogoDrawer.class)
public abstract class LogoDrawerMixin {
	private static final Identifier NIGHTVERIX_LOGO = Identifier.of("nightverix-hud", "textures/gui/nightverix_logo.png");
	private static final int LOGO_SOURCE_WIDTH = 1933;
	private static final int LOGO_SOURCE_HEIGHT = 813;
	private static final int LOGO_DRAW_WIDTH = 260;
	private static final int LOGO_DRAW_HEIGHT = 109;
	private static final int Y_OFFSET = -15;

	@Inject(method = "draw(Lnet/minecraft/client/gui/DrawContext;IFI)V", at = @At("HEAD"), cancellable = true)
	private void nightverix$replaceLogo(DrawContext context, int screenWidth, float alpha, int y, CallbackInfo ci) {
		int x = screenWidth / 2 - LOGO_DRAW_WIDTH / 2;
		int drawY = Math.max(5, y + Y_OFFSET);
		int color = ColorHelper.getWhite(alpha);
		context.drawTexture(RenderPipelines.GUI_TEXTURED, NIGHTVERIX_LOGO, x, drawY, 0.0F, 0.0F,
				LOGO_DRAW_WIDTH, LOGO_DRAW_HEIGHT, LOGO_SOURCE_WIDTH, LOGO_SOURCE_HEIGHT, LOGO_SOURCE_WIDTH, LOGO_SOURCE_HEIGHT, color);
		ci.cancel();
	}
}
