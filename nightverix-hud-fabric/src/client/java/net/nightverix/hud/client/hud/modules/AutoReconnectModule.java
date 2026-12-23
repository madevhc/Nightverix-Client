package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.menu.NightverixTitleScreen;

public final class AutoReconnectModule implements HudModule {
	private static final int RECONNECT_DELAY_TICKS = 100;

	private static volatile ServerInfo lastServerInfo;
	private static volatile int reconnectTicksLeft = -1;

	public static void onConnectAttempt(ServerInfo info) {
		lastServerInfo = info;
	}

	public static void onJoin(MinecraftClient client) {
		reconnectTicksLeft = -1;
	}

	public static void onScreenShown(Screen screen) {
		if (!(screen instanceof DisconnectedScreen) || lastServerInfo == null) {
			return;
		}
		HudModule module = HudModuleManager.get().getById("auto_reconnect");
		if (module == null || !HudModuleManager.get().isEnabled(module)) {
			return;
		}
		reconnectTicksLeft = RECONNECT_DELAY_TICKS;
	}

	public static boolean hasLastServer() {
		return lastServerInfo != null;
	}

	public static boolean isCountingDown() {
		return reconnectTicksLeft > 0;
	}

	public static int getReconnectTicksLeft() {
		return Math.max(0, reconnectTicksLeft);
	}

	public static void cancelAndReturnToServerList(MinecraftClient client) {
		reconnectTicksLeft = -1;
		client.setScreen(new MultiplayerScreen(new NightverixTitleScreen()));
	}

	public static void reconnectNow(MinecraftClient client) {
		reconnectTicksLeft = -1;
		attemptReconnect(client);
	}

	@Override
	public String getId() {
		return "auto_reconnect";
	}

	@Override
	public String getDisplayName() {
		return "Auto-Reconectar";
	}

	@Override
	public boolean isEnabledByDefault() {
		return false;
	}

	@Override
	public boolean rendersViaVanillaReplacement() {
		return true;
	}

	@Override
	public boolean isPositionable() {
		return false;
	}

	@Override
	public int getWidth(MinecraftClient client) {
		return 0;
	}

	@Override
	public int getHeight(MinecraftClient client) {
		return 0;
	}

	@Override
	public void render(MinecraftClient client, DrawContext drawContext, int x, int y) {
	}

	@Override
	public void tick(MinecraftClient client) {
		if (!HudModuleManager.get().isEnabled(this)) {
			reconnectTicksLeft = -1;
			return;
		}

		if (reconnectTicksLeft > 0) {
			reconnectTicksLeft--;
			if (reconnectTicksLeft == 0) {
				attemptReconnect(client);
			}
		}
	}

	private static void attemptReconnect(MinecraftClient client) {
		ServerInfo info = lastServerInfo;
		if (info == null || !(client.currentScreen instanceof DisconnectedScreen disconnectedScreen)) {
			return;
		}
		ServerAddress address = ServerAddress.parse(info.address);
		ConnectScreen.connect(disconnectedScreen, client, address, info, false, null);
	}
}
