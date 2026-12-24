package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Exact numbers for timing, the HUD indicator and the accent colour. */
public final class AdvancedScreen extends Screen {
	private static final int W = 312;
	private static final String[] LABELS = {
		"Hidden time, ms (0 = same)", "Random minimum, %", "Random maximum, %",
		"HUD size, %", "HUD background, %", "HUD text color (hex)",
		"HUD text {mode} {count}", "Accent color (hex, or empty)"
	};

	private final Config config;
	private final Screen parent;
	private final String[] values;
	private boolean sync;
	private int left;
	private int top;

	public AdvancedScreen(Config config, Screen parent) {
		super(Component.literal("Advanced"));
		this.config = config;
		this.parent = parent;
		this.sync = config.syncParts;
		this.values = new String[] {
			Integer.toString(config.blinkMs), Integer.toString(config.randomMin), Integer.toString(config.randomMax),
			Integer.toString(config.hudScale), Integer.toString(config.hudOpacity), config.hudColor,
			config.hudText, config.customAccent
		};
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
		top = Math.max(2, (height - 214) / 2);
		for (int i = 0; i < values.length; i++) {
			int index = i;
			EditBox box = new EditBox(font, left + 190, top + 14 + i * 19, 122, 17, Component.literal(LABELS[i]));
			box.setMaxLength(48);
			box.setValue(values[i]);
			box.setResponder(value -> values[index] = value);
			addRenderableWidget(box);
		}
		addRenderableWidget(Button.builder(Component.literal(sync ? "Sync all layers: On" : "Sync all layers: Off"), button -> {
			sync = !sync;
			rebuildWidgets();
		}).bounds(left, top + 168, W, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Save"), button -> {
			save();
			onClose();
		}).bounds(left, top + 190, 154, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
				.bounds(left + 158, top + 190, 154, 18).build());
	}

	/** Anything that isn't a number keeps the old value; numbers are kept in range. */
	private static int number(String text, int old, int min, int max) {
		try {
			return Math.max(min, Math.min(max, Integer.parseInt(text.trim())));
		} catch (NumberFormatException e) {
			return old;
		}
	}

	private void save() {
		int hidden = number(values[0], config.blinkMs, 0, 5000);
		config.blinkMs = hidden == 0 ? 0 : Math.max(100, hidden);
		config.randomMin = number(values[1], config.randomMin, 10, 400);
		config.randomMax = number(values[2], config.randomMax, config.randomMin, 400);
		config.hudScale = number(values[3], config.hudScale, 50, 200);
		config.hudOpacity = number(values[4], config.hudOpacity, 0, 100);
		config.hudColor = values[5].trim();
		config.hudText = values[6];
		config.customAccent = values[7].trim();
		config.syncParts = sync;
		config.save();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.text(font, "Advanced", left, top, 0xFFFFFFFF, true);
		for (int i = 0; i < LABELS.length; i++) {
			g.text(font, LABELS[i], left, top + 19 + i * 19, 0xFFFFFFFF, true);
		}
	}
}
