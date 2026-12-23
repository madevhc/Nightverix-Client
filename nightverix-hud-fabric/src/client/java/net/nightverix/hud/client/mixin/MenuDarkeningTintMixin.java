package net.nightverix.hud.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.nightverix.hud.client.hud.NightverixThemedScreens;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class MenuDarkeningTintMixin {
	private static final int TINT_COLOR = 0x30301040;

	@Inject(method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;IIII)V", at = @At("TAIL"))
	private void nightverix$tintDarkeningOnThemedScreens(DrawContext context, int x, int y, int width, int height, CallbackInfo ci) {
		if (NightverixThemedScreens.isThemed((Object) this)) {
			context.fill(x, y, x + width, y + height, TINT_COLOR);
		}
	}
}
