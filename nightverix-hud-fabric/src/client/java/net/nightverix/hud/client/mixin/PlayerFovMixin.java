package net.nightverix.hud.client.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.nightverix.hud.client.hud.modules.ZoomModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerFovMixin {
	@Inject(method = "getFovMultiplier", at = @At("RETURN"), cancellable = true)
	private void nightverix$applyZoom(boolean firstPerson, float fovEffectScale, CallbackInfoReturnable<Float> cir) {
		if (ZoomModule.isZooming()) {
			cir.setReturnValue(cir.getReturnValue() * ZoomModule.ZOOM_FACTOR);
		}
	}
}
