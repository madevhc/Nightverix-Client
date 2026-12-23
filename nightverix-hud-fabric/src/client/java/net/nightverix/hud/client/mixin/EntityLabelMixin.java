package net.nightverix.hud.client.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.nightverix.hud.client.hud.modules.NameTagsModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityLabelMixin {
	@Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true)
	private void nightverix$hideNameTags(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
			CameraRenderState cameraRenderState, CallbackInfo ci) {
		if (NameTagsModule.isHidden()) {
			ci.cancel();
		}
	}
}
