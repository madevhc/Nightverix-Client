package net.nightverix.hud.client.mixin;

import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.HoveredTooltipPositioner;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.client.gui.tooltip.TooltipPositioner;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.nightverix.hud.client.tooltip.ShulkerBoxTooltipComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(DrawContext.class)
public abstract class ShulkerTooltipMixin {
	@Shadow
	@Final
	private MinecraftClient client;

	@Shadow
	private void drawTooltip(TextRenderer textRenderer, List<TooltipComponent> components, int x, int y,
			TooltipPositioner positioner, Identifier texture, boolean focused) {
		throw new UnsupportedOperationException();
	}

	@Inject(method = "drawItemTooltip", at = @At("HEAD"), cancellable = true)
	private void nightverix$shulkerPreview(TextRenderer textRenderer, ItemStack stack, int x, int y, CallbackInfo ci) {
		if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ShulkerBoxBlock)) {
			return;
		}

		ContainerComponent container = stack.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT);
		List<Text> textLines = Screen.getTooltipFromItem(this.client, stack);
		List<TooltipComponent> components = new ArrayList<>();
		for (Text line : textLines) {
			components.add(TooltipComponent.of(line.asOrderedText()));
		}
		components.add(components.isEmpty() ? 0 : 1, new ShulkerBoxTooltipComponent(container));

		this.drawTooltip(textRenderer, components, x, y, HoveredTooltipPositioner.INSTANCE,
				(Identifier) stack.get(DataComponentTypes.TOOLTIP_STYLE), false);
		ci.cancel();
	}
}
