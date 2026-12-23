package net.nightverix.hud.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.nightverix.hud.client.hud.NightverixThemedScreens;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
public abstract class TitleScreenButtonTintMixin {
	private static final int TINT_COLOR = 0x668C7BFF;

	@Inject(method = "drawButton", at = @At("TAIL"))
	private void nightverix$tintOnThemedScreens(DrawContext context, CallbackInfo ci) {
		if (NightverixThemedScreens.isThemed(MinecraftClient.getInstance().currentScreen)) {
			ClickableWidget self = (ClickableWidget) (Object) this;
			context.fill(self.getX(), self.getY(), self.getX() + self.getWidth(), self.getY() + self.getHeight(), TINT_COLOR);
		}
	}
}
