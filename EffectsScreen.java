package dev.layerblinker;

import java.util.Arrays;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stack voice effects on top of each other, applied from first to last. */
public final class EffectsScreen extends Screen {
	private static final int W = 312;
	static final int MOST = 24;

	private final Config config;
	private final Screen parent;
	private int left;
	private int top;

	public EffectsScreen(Config config, Screen parent) {
		super(Component.literal("Custom effects"));
		this.config = config;
		this.parent = parent;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 226) / 2);
		for (int i = 1; i < Voice.STYLES.length; i++) {
			int effect = i;
			add("+ " + Voice.STYLES[i], (i - 1) % 4 * 79, 16 + (i - 1) / 4 * 20, 75, () -> {
				if (config.ttsStack.length >= MOST) return;
				config.ttsStack = Arrays.copyOf(config.ttsStack, config.ttsStack.length + 1);
				config.ttsStack[config.ttsStack.length - 1] = effect;
			});
		}
		add("Undo last", 0, 188, 100, () -> config.ttsStack =
				Arrays.copyOf(config.ttsStack, Math.max(0, config.ttsStack.length - 1)));
		add("Clear all", 106, 188, 100, () -> config.ttsStack = new int[0]);
		add("Test", 212, 188, 100, () -> Voice.speak("This is what my stacked voice sounds like.", true));
		add("Done", 106, 208, 100, this::onClose);
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> {
			action.run();
			config.save();
		}).bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Click to stack. Click twice for double.", left + W / 2, top + 3, 0xFFFFFFFF);
		StringBuilder line = new StringBuilder("Stack (" + config.ttsStack.length + "/" + MOST + "): ");
		for (int i = 0; i < config.ttsStack.length; i++) {
			if (i > 0) line.append(" > ");
			line.append(Voice.STYLES[config.ttsStack[i]]);
		}
		if (config.ttsStack.length == 0) line.append("empty");
		int y = top + 118;
		String rest = line.toString();
		// Wraps the list over as many short lines as it needs.
		while (!rest.isEmpty() && y < top + 186) {
			String part = font.plainSubstrByWidth(rest, W);
			g.text(font, part, left, y, 0xFF22E288, true);
			rest = rest.substring(Math.max(1, part.length()));
			y += 10;
		}
	}
}
