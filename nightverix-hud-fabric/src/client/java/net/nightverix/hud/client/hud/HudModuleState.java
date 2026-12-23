package net.nightverix.hud.client.hud;

import java.util.LinkedHashMap;
import java.util.Map;

public final class HudModuleState {
	public boolean enabled;
	public float x;
	public float y;
	public Map<String, String> extra = new LinkedHashMap<>();

	public HudModuleState() {
	}

	public HudModuleState(boolean enabled, float x, float y) {
		this.enabled = enabled;
		this.x = x;
		this.y = y;
	}

	public Map<String, String> extra() {
		if (extra == null) {
			extra = new LinkedHashMap<>();
		}
		return extra;
	}
}
