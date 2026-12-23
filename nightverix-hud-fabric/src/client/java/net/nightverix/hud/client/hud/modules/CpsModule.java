package net.nightverix.hud.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.nightverix.hud.client.hud.TextLineModule;

import java.util.ArrayDeque;
import java.util.Deque;

public final class CpsModule extends TextLineModule {
	private static final long WINDOW_MS = 1000;

	private final Deque<Long> leftClicks = new ArrayDeque<>();
	private final Deque<Long> rightClicks = new ArrayDeque<>();
	private boolean wasAttackPressed = false;
	private boolean wasUsePressed = false;

	@Override
	public String getId() {
		return "cps";
	}

	@Override
	public String getDisplayName() {
		return "CPS";
	}

	@Override
	public float getDefaultY() {
		return 0.26f;
	}

	@Override
	public void tick(MinecraftClient client) {
		KeyBinding attack = client.options.attackKey;
		KeyBinding use = client.options.useKey;

		boolean attackPressed = attack.isPressed();
		if (attackPressed && !wasAttackPressed) {
			leftClicks.addLast(System.currentTimeMillis());
		}
		wasAttackPressed = attackPressed;

		boolean usePressed = use.isPressed();
		if (usePressed && !wasUsePressed) {
			rightClicks.addLast(System.currentTimeMillis());
		}
		wasUsePressed = usePressed;

		long cutoff = System.currentTimeMillis() - WINDOW_MS;
		while (!leftClicks.isEmpty() && leftClicks.peekFirst() < cutoff) {
			leftClicks.pollFirst();
		}
		while (!rightClicks.isEmpty() && rightClicks.peekFirst() < cutoff) {
			rightClicks.pollFirst();
		}
	}

	@Override
	protected String getText(MinecraftClient client) {
		return "CPS: " + leftClicks.size() + " / " + rightClicks.size();
	}
}
