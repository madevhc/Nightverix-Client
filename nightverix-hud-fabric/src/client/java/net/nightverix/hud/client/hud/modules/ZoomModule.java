package net.nightverix.hud.client.hud.modules;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.nightverix.hud.client.hud.HudModule;
import net.nightverix.hud.client.hud.HudModuleManager;
import org.lwjgl.glfw.GLFW;

public final class ZoomModule implements HudModule {
	public static final float ZOOM_FACTOR = 0.25F;

	private static KeyBinding zoomKey;
	private static volatile boolean zooming;

	public static void registerKeyBinding(KeyBinding.Category category) {
		zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.nightverix-hud.zoom",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_C,
				category
		));
	}

	public static boolean isZooming() {
		return zooming;
	}

	@Override
	public String getId() {
		return "zoom";
	}

	@Override
	public String getDisplayName() {
		return "Zoom";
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
		boolean enabled = HudModuleManager.get().isEnabled(this);
		zooming = enabled && zoomKey != null && zoomKey.isPressed() && client.currentScreen == null;
	}
}
