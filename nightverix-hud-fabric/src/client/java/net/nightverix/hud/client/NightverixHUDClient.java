package net.nightverix.hud.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.Screen;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import net.nightverix.hud.client.hud.HudModuleState;
import net.nightverix.hud.client.hud.modules.AfkProtectionModule;
import net.nightverix.hud.client.hud.modules.ArmorModule;
import net.nightverix.hud.client.hud.modules.AutoReconnectModule;
import net.nightverix.hud.client.hud.modules.AutoTotemModule;
import net.nightverix.hud.client.hud.modules.BiomeModule;
import net.nightverix.hud.client.hud.modules.BossBarModule;
import net.nightverix.hud.client.hud.modules.BrandingModule;
import net.nightverix.hud.client.hud.modules.ChatModule;
import net.nightverix.hud.client.hud.modules.ClockModule;
import net.nightverix.hud.client.hud.modules.CooldownModule;
import net.nightverix.hud.client.hud.modules.CoordsModule;
import net.nightverix.hud.client.hud.modules.CpsModule;
import net.nightverix.hud.client.hud.modules.DayCounterModule;
import net.nightverix.hud.client.hud.modules.DeathCoordsModule;
import net.nightverix.hud.client.hud.modules.DimensionModule;
import net.nightverix.hud.client.hud.modules.DurabilityWarningModule;
import net.nightverix.hud.client.hud.modules.F3Module;
import net.nightverix.hud.client.hud.modules.FpsGraphModule;
import net.nightverix.hud.client.hud.modules.FpsModule;
import net.nightverix.hud.client.hud.modules.FullbrightModule;
import net.nightverix.hud.client.hud.modules.HeldItemModule;
import net.nightverix.hud.client.hud.modules.HitboxModule;
import net.nightverix.hud.client.hud.modules.KeystrokesModule;
import net.nightverix.hud.client.hud.modules.LightLevelWarningModule;
import net.nightverix.hud.client.hud.modules.MemoryModule;
import net.nightverix.hud.client.hud.modules.NameTagsModule;
import net.nightverix.hud.client.hud.modules.ParticleReducerModule;
import net.nightverix.hud.client.hud.modules.PingGraphModule;
import net.nightverix.hud.client.hud.modules.PingModule;
import net.nightverix.hud.client.hud.modules.PlaytimeModule;
import net.nightverix.hud.client.hud.modules.PointerModule;
import net.nightverix.hud.client.hud.modules.PotionEffectsModule;
import net.nightverix.hud.client.hud.modules.ScoreboardModule;
import net.nightverix.hud.client.hud.modules.TotemCounterModule;
import net.nightverix.hud.client.menu.NightverixTitleScreen;
import net.nightverix.hud.client.hud.modules.ZoomModule;
import net.nightverix.hud.client.menu.NightverixMenuScreen;
import org.lwjgl.glfw.GLFW;

public class NightverixHUDClient implements ClientModInitializer {
	private static KeyBinding toggleKey;
	private static KeyBinding menuKey;
	private static boolean visible = true;

	private static final Set<Screen> screensWithExtraButtons = Collections.newSetFromMap(new WeakHashMap<>());

	private static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(
			Identifier.of("nightverix-hud", "main")
	);

	@Override
	public void onInitializeClient() {
		HudModuleManager manager = HudModuleManager.get();
		manager.load();
		manager.register(new BrandingModule());
		manager.register(new FpsModule());
		manager.register(new CoordsModule());
		manager.register(new DimensionModule());
		manager.register(new BiomeModule());
		manager.register(new MemoryModule());
		manager.register(new PingModule());
		manager.register(new CpsModule());
		manager.register(new DayCounterModule());
		manager.register(new ClockModule());
		manager.register(new PlaytimeModule());
		manager.register(new CooldownModule());
		ArmorModule armorModule = new ArmorModule();
		manager.register(armorModule);
		PotionEffectsModule potionEffectsModule = new PotionEffectsModule();
		manager.register(potionEffectsModule);
		BossBarModule bossBarModule = new BossBarModule();
		manager.register(bossBarModule);
		ScoreboardModule scoreboardModule = new ScoreboardModule();
		manager.register(scoreboardModule);
		ChatModule chatModule = new ChatModule();
		manager.register(chatModule);
		manager.register(new KeystrokesModule());
		manager.register(new HitboxModule());
		manager.register(new NameTagsModule());
		manager.register(new ZoomModule());
		PointerModule pointerModule = new PointerModule();
		manager.register(pointerModule);
		manager.register(new TotemCounterModule());
		manager.register(new AutoTotemModule());
		manager.register(new F3Module());
		manager.register(new FullbrightModule());
		manager.register(new FpsGraphModule());
		manager.register(new PingGraphModule());
		manager.register(new LightLevelWarningModule());
		manager.register(new AfkProtectionModule());
		manager.register(new AutoReconnectModule());
		manager.register(new DeathCoordsModule());
		manager.register(new DurabilityWarningModule());
		manager.register(new HeldItemModule());
		manager.register(new ParticleReducerModule());

		ClientPlayConnectionEvents.JOIN.register((handler, sender, joinedClient) -> AutoReconnectModule.onJoin(joinedClient));

		ScreenEvents.BEFORE_INIT.register((screenClient, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof TitleScreen) {
				screenClient.setScreen(new NightverixTitleScreen());
				return;
			}
			if (screen instanceof DeathScreen) {
				DeathCoordsModule.onDeathScreenShown(screenClient);
				return;
			}
			AutoReconnectModule.onScreenShown(screen);
		});

		ScreenEvents.AFTER_INIT.register((deathClient, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof DeathScreen) || DeathCoordsModule.getLastDeathLine() == null) {
				return;
			}
			if (!screensWithExtraButtons.add(screen)) {
				return;
			}
			List<ClickableWidget> buttons = Screens.getButtons(screen);
			int belowY = 0;
			for (ClickableWidget widget : buttons) {
				belowY = Math.max(belowY, widget.getY() + widget.getHeight());
			}
			int buttonWidth = 170;
			buttons.add(ButtonWidget.builder(Text.literal("Copiar coordenadas"), b -> {
				String line = DeathCoordsModule.getLastDeathLine();
				if (line != null) {
					deathClient.keyboard.setClipboard(line);
				}
			}).dimensions(scaledWidth / 2 - buttonWidth / 2, belowY + 8, buttonWidth, 20).build());
		});

		ScreenEvents.AFTER_INIT.register((afterClient, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof DisconnectedScreen) || !AutoReconnectModule.hasLastServer()) {
				return;
			}
			if (!screensWithExtraButtons.add(screen)) {
				return;
			}
			List<ClickableWidget> buttons = Screens.getButtons(screen);
			int belowY = 0;
			for (ClickableWidget widget : buttons) {
				belowY = Math.max(belowY, widget.getY() + widget.getHeight());
			}
			int y = belowY + 8;
			int buttonWidth = 170;
			int gap = 6;

			if (AutoReconnectModule.isCountingDown()) {
				int totalWidth = buttonWidth * 2 + gap;
				int startX = scaledWidth / 2 - totalWidth / 2;
				ButtonWidget reconnectButton = ButtonWidget.builder(Text.literal("Reconectar ahora"), b -> AutoReconnectModule.reconnectNow(afterClient))
						.dimensions(startX, y, buttonWidth, 20)
						.build();
				buttons.add(reconnectButton);
				buttons.add(ButtonWidget.builder(Text.literal("Cancelar auto-reconectar"), b -> AutoReconnectModule.cancelAndReturnToServerList(afterClient))
						.dimensions(startX + buttonWidth + gap, y, buttonWidth, 20)
						.build());

				ScreenEvents.afterTick(screen).register(s -> {
					if (!AutoReconnectModule.isCountingDown()) {
						reconnectButton.setMessage(Text.literal("Reconectar ahora"));
						return;
					}
					int ticks = AutoReconnectModule.getReconnectTicksLeft();
					int wholeSeconds = ticks / 20;
					int tenths = ticks % 20 * 10 / 20;
					reconnectButton.setMessage(Text.literal("Reconectar ahora (" + wholeSeconds + "," + tenths + "s)"));
				});
			} else {
				buttons.add(ButtonWidget.builder(Text.literal("Reconectar ahora"), b -> AutoReconnectModule.reconnectNow(afterClient))
						.dimensions(scaledWidth / 2 - buttonWidth / 2, y, buttonWidth, 20)
						.build());
			}
		});

		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.nightverix-hud.toggle",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_F8,
				CATEGORY
		));

		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.nightverix-hud.menu",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_RIGHT_SHIFT,
				CATEGORY
		));

		ZoomModule.registerKeyBinding(CATEGORY);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.wasPressed()) {
				visible = !visible;
			}
			while (menuKey.wasPressed()) {
				if (client.currentScreen == null) {
					client.setScreen(new NightverixMenuScreen());
				}
			}
			for (HudModule module : manager.getModules()) {
				module.tick(client);
			}
		});

		HudElementRegistry.attachElementAfter(
				VanillaHudElements.MISC_OVERLAYS,
				Identifier.of("nightverix-hud", "overlay"),
				(drawContext, tickCounter) -> {
					MinecraftClient client = MinecraftClient.getInstance();
					if (!visible || client.options.hudHidden || client.currentScreen instanceof NightverixMenuScreen) {
						return;
					}
					for (HudModule module : manager.getModules()) {
						if (module.rendersViaVanillaReplacement() || !manager.isEnabled(module)) {
							continue;
						}
						renderModuleAt(client, drawContext, manager, module);
					}
				}
		);

		HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, old -> (drawContext, tickCounter) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.currentScreen instanceof NightverixMenuScreen) {
				return;
			}
			if (manager.isEnabled(armorModule)) {
				renderModuleAt(client, drawContext, manager, armorModule);
			} else {
				old.render(drawContext, tickCounter);
			}
		});
		HudStatusBarHeightRegistry.addLeft(VanillaHudElements.ARMOR_BAR, player ->
				manager.isEnabled(armorModule) ? 0 : (player.getArmor() > 0 ? 10 : 0));

		HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, old -> (drawContext, tickCounter) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.currentScreen instanceof NightverixMenuScreen) {
				return;
			}
			if (manager.isEnabled(potionEffectsModule)) {
				renderModuleAt(client, drawContext, manager, potionEffectsModule);
			} else {
				old.render(drawContext, tickCounter);
			}
		});

		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, old -> (drawContext, tickCounter) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.currentScreen instanceof NightverixMenuScreen) {
				return;
			}
			if (manager.isEnabled(bossBarModule)) {
				renderModuleAt(client, drawContext, manager, bossBarModule);
			} else {
				old.render(drawContext, tickCounter);
			}
		});

		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, old -> (drawContext, tickCounter) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.currentScreen instanceof NightverixMenuScreen) {
				return;
			}
			if (manager.isEnabled(scoreboardModule)) {
				renderModuleAt(client, drawContext, manager, scoreboardModule);
			} else {
				old.render(drawContext, tickCounter);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.CHAT, old -> (drawContext, tickCounter) -> {
			if (manager.isEnabled(chatModule)) {
				old.render(drawContext, tickCounter);
			}
		});

		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, old -> (drawContext, tickCounter) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.currentScreen instanceof NightverixMenuScreen) {
				return;
			}
			if (manager.isEnabled(pointerModule)) {
				PointerModule.renderCrosshair(client, drawContext);
			} else {
				old.render(drawContext, tickCounter);
			}
		});
	}

	private static void renderModuleAt(MinecraftClient client, DrawContext drawContext, HudModuleManager manager, HudModule module) {
		HudModuleState state = manager.stateOf(module);
		int screenWidth = client.getWindow().getScaledWidth();
		int screenHeight = client.getWindow().getScaledHeight();
		int x = Math.max(4, Math.min(Math.round(state.x * screenWidth), screenWidth - module.getWidth(client) - 4));
		int y = Math.max(4, Math.min(Math.round(state.y * screenHeight), screenHeight - module.getHeight(client) - 4));
		module.render(client, drawContext, x, y);
	}
}
