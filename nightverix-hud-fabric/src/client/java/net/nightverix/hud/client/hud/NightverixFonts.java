package net.nightverix.hud.client.hud;

import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class NightverixFonts {
	public static final Identifier MONTSERRAT = Identifier.of("nightverix-hud", "montserrat");
	public static final Identifier MONTSERRAT_SEMIBOLD = Identifier.of("nightverix-hud", "montserrat_semibold");

	private NightverixFonts() {
	}

	public static Text regular(String text) {
		return Text.literal(text).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(MONTSERRAT)));
	}

	public static Text semibold(String text) {
		return Text.literal(text).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(MONTSERRAT_SEMIBOLD)));
	}
}
