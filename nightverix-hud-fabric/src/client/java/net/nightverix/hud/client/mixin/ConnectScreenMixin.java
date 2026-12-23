package net.nightverix.hud.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.CookieStorage;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.nightverix.hud.client.hud.modules.AutoReconnectModule;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
	@Inject(method = "connect", at = @At("HEAD"))
	private static void nightverix$captureConnectAttempt(
			Screen screen, MinecraftClient client, ServerAddress address, ServerInfo info, boolean quickPlay,
			@Nullable CookieStorage cookieStorage, CallbackInfo ci) {
		AutoReconnectModule.onConnectAttempt(info);
	}
}
