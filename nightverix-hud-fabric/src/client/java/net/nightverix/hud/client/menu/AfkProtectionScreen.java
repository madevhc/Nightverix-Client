package net.nightverix.hud.client.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

public final class AfkProtectionScreen extends Screen {
	public AfkProtectionScreen() {
		super(Text.literal("Nightverix - Protección AFK"));
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		context.fill(0, 0, this.width, this.height, 0xC0000000);

		int centerX = this.width / 2;
		int centerY = this.height / 2;
		context.drawCenteredTextWithShadow(this.textRenderer, "Estabas inactivo", centerX, centerY - 34, 0xFFFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, "El juego se pausó para protegerte", centerX, centerY - 18, 0xFFCCCCCC);
		context.drawCenteredTextWithShadow(this.textRenderer, "Presioná cualquier tecla o hacé click para continuar", centerX, centerY + 8, 0xFF9A9AA2);

		super.render(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubleClick) {
		this.client.setScreen(null);
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		this.client.setScreen(null);
		return true;
	}

	@Override
	public boolean shouldPause() {
		return true;
	}
}
