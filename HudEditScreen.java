package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag FPS, ping, armor status and the scoreboard to where you want them. */
public final class HudEditScreen extends Screen {
	private static final int SCORE = Overlays.COUNT;
	private static final int PICK = SCORE + 1;
	private static final int DROP = SCORE + 2;

	private final Config config;
	private final Screen parent;
	private int dragging = -1;
	private double grabX;
	private double grabY;

	public HudEditScreen(Config config, Screen parent) {
		super(Component.literal("Move HUD"));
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

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(width / 2 - 104, height / 2 + 20, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Reset places"), b -> {
			config.resetPlaces();
			config.save();
		}).bounds(width / 2 + 4, height / 2 + 20, 100, 20).build());
	}

	/** A stand-in box for the scoreboard, which the server only shows sometimes. */
	private int[] box(int id) {
		if (id == PICK || id == DROP) return Notifier.box(config, id == DROP, width, height);
		if (id != SCORE) return Overlays.box(config, id, width, height, true);
		int w = 80 * config.scoreScale / 100;
		int h = 60 * config.scoreScale / 100;
		return new int[] {width + config.scoreX * width / 1000 - w, height / 2 + config.scoreY * height / 1000 - h / 2, w, h};
	}

	private boolean on(int id) {
		if (id == PICK) return config.pickups;
		if (id == DROP) return config.drops;
		return id == SCORE ? config.scoreboard : Overlays.shown(config, id);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		for (int id = DROP; id >= 0; id--) {
			if (!on(id)) continue;
			int[] box = box(id);
			if (event.x() >= box[0] && event.x() < box[0] + box[2] && event.y() >= box[1] && event.y() < box[1] + box[3]) {
				dragging = id;
				grabX = event.x() - box[0];
				grabY = event.y() - box[1];
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging < 0) return super.mouseDragged(event, dx, dy);
		int[] box = box(dragging);
		double x = event.x() - grabX;
		double y = event.y() - grabY;
		if (dragging == SCORE) {
			config.scoreX = clamp((int) Math.round((x + box[2] - width) * 1000 / width), -900, 0);
			config.scoreY = clamp((int) Math.round((y + box[3] / 2.0 - height / 2.0) * 1000 / height), -450, 450);
		} else if (dragging == PICK || dragging == DROP) {
			int px = clamp((int) Math.round(x * 1000 / Math.max(1, width - box[2])), 0, 1000);
			int py = clamp((int) Math.round(y * 1000 / Math.max(1, height - box[3])), 0, 1000);
			if (dragging == PICK) {
				config.pickX = px;
				config.pickY = py;
			} else {
				config.dropX = px;
				config.dropY = py;
			}
		} else {
			int px = clamp((int) Math.round(x * 1000 / Math.max(1, width - box[2])), 0, 1000);
			int py = clamp((int) Math.round(y * 1000 / Math.max(1, height - box[3])), 0, 1000);
			Overlays.move(config, dragging, px, py);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging < 0) return super.mouseReleased(event);
		dragging = -1;
		config.save();
		return true;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		for (int id = 0; id <= DROP; id++) {
			if (!on(id)) continue;
			int[] box = box(id);
			g.fill(box[0] - 1, box[1] - 1, box[0] + box[2] + 1, box[1] + box[3] + 1, 0x5522E288);
			if (id == PICK || id == DROP) Notifier.drawSample(g, config, id == DROP);
			else if (id == SCORE) g.text(font, "Scoreboard", box[0] + 3, box[1] + 3, 0xFFFFFFFF, true);
			else Overlays.draw(g, config, id, true);
		}
		g.centeredText(font, "Drag to move. Turn things on in the Mods menu.", width / 2, height / 2 + 6, 0xFFFFFFFF);
	}
}
