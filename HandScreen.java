package dev.layerblinker;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Size, position and angle of what you hold, previewed live in the world behind the sliders. */
public final class HandScreen extends Screen {
	private static final int W = 312;
	private static final String[] NAMES = {"Size", "Left / right", "Down / up", "Near / far",
			"Tilt", "Turn", "Roll"};

	private final Config config;
	private final Screen parent;
	private boolean offHand;
	private int left;

	public HandScreen(Config config, Screen parent) {
		super(Component.literal("Hand View"));
		this.config = config;
		this.parent = parent;
	}

	@Override
	public void onClose() {
		config.save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** No blur or dimming, so you can see your hands while you drag. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		button(offHand ? "Editing: Off hand" : "Editing: Main hand", 0, 14, W, () -> offHand = !offHand);
		int[] hand = offHand ? config.offHand : config.mainHand;
		for (int i = 0; i < NAMES.length; i++) {
			int index = i;
			int min = i == 0 ? 10 : i < 4 ? -200 : -180;
			int max = i == 0 ? 300 : i < 4 ? 200 : 180;
			slider(i % 2 * 158, 34 + i / 2 * 20, min, max, hand[i], v -> hand[index] = v,
					v -> NAMES[index] + ": " + (index == 0 ? v + "%" : index < 4 ? Double.toString(v / 100.0) : v + "\u00b0"));
		}
		button("Reset this hand", 158, 94, 154, () -> Config.resetHand(hand));
		button("Empty hand: " + (config.hideArm ? "Hidden" : "Shown"), 0, 116, 102, () -> config.hideArm = !config.hideArm);
		button("Swing: " + (config.noSwing ? "Off" : "On"), 105, 116, 102, () -> config.noSwing = !config.noSwing);
		button("Swap anim: " + (config.noEquip ? "Off" : "On"), 210, 116, 102, () -> config.noEquip = !config.noEquip);
		button("Eating anim: " + (config.stillEat ? "Off" : "On"), 0, 136, 154, () -> config.stillEat = !config.stillEat);
		button("Done", 158, 136, 154, this::onClose);
		button("Bobbing: " + (config.handBobOnly ? "Hands only" : "Normal"), 0, 156, 154,
				() -> config.handBobOnly = !config.handBobOnly);
		slider(158, 156, 0, 200, config.handBob, v -> config.handBob = v, v -> "Hand bob: " + v + "%");
	}

	private void slider(int x, int y, int min, int max, int start, IntConsumer set, IntFunction<String> label) {
		addRenderableWidget(new AbstractSliderButton(left + x, y, 154, 18,
				Component.literal(label.apply(start)), (start - min) / (double) (max - min)) {
			private int current = start;

			@Override
			protected void updateMessage() {
				setMessage(Component.literal(label.apply(current)));
			}

			@Override
			protected void applyValue() {
				current = (int) Math.round(min + value * (max - min));
				set.accept(current); // saved when the screen closes, not on every drag step
			}
		});
	}

	private void button(String text, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(text), b -> {
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, minecraft.player == null ? "Join a world to see your changes" : "Hand View",
				left + W / 2, 3, 0xFFFFFFFF);
		if (!config.handView) {
			g.centeredText(font, "Hand View is off in Mods: sliders have no effect", left + W / 2, 190, 0xFFFF6B6B);
		}
		if (config.handBobOnly) {
			g.centeredText(font, "Needs View Bobbing turned on in Minecraft's options", left + W / 2, 178, 0xFFFFD75E);
		}
	}
}
