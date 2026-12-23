package net.nightverix.hud.client.mixin;

import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SimpleOption.class)
public interface SimpleOptionValueAccessor {
	@Accessor("value")
	Object nightverix$getRawValue();

	@Accessor("value")
	void nightverix$setRawValue(Object value);
}
