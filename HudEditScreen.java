package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Drag the middle of anything to move it. A corner or the mouse wheel resizes it evenly; a side
 * stretches just that direction.
 */
public final class HudEditScreen extends Screen {
	private static final String[] NAMES = {"Scoreboard", "", "", "", "", "", "Peek panel"};

	private static final int CLOCK = 6; // FPS, ping, armor, then the fourth extra

	private final Config config;
	private final Screen parent;
	private int dragging = -1;
	private int handleX; // -1 left side, 1 right side, 0 neither
	private int handleY; // -1 top, 1 bottom, 0 neither
	private int[] start;
	private int startScaleX;
	private int startScaleY;
	private double pressX;
	private double pressY;
	private String readout = "";
	private int selected = -1; // the last thing clicked
	private Button resetOne;
	private Button option;
	private Button option2;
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
				.bounds(width / 2 - 104, height / 2 + 46, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Reset all"), b -> {
			config.resetPlaces();
			config.save();
		}).bounds(width / 2 + 4, height / 2 + 46, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Armor / Potion / Inventory"), b -> {
			config.save();
			minecraft.gui.setScreen(new HudPlusScreen(config, parent));
		}).bounds(width / 2 - 104, height / 2 + 68, 208, 20).build());
		// These act on whatever you clicked last.
		resetOne = addRenderableWidget(Button.builder(Component.literal("Reset selected"), b -> {
			Layout.reset(config, selected);
			config.save();
		}).bounds(width / 2 - 154, height / 2 + 90, 100, 20).build());
		option = addRenderableWidget(Button.builder(Component.literal(""), b -> {
			if (selected == Layout.SCORE) config.nextScoreMode();
			else config.clockMode = (config.clockMode + 1) % 3;
			config.save();
		}).bounds(width / 2 - 50, height / 2 + 90, 100, 20).build());
		option2 = addRenderableWidget(Button.builder(Component.literal(""), b -> {
			config.clock24 = !config.clock24;
			config.save();
		}).bounds(width / 2 + 54, height / 2 + 90, 100, 20).build());
	}

	private int[] box(int id) {
		return Layout.box(config, id, width, height, true);
	}

	/** The topmost thing under the mouse, or -1. */
	private int under(double x, double y) {
		for (int id = Layout.ALL - 1; id >= 0; id--) {
			if (!Layout.on(config, id)) continue;
			int[] box = box(id);
			if (x >= box[0] - 1 && x < box[0] + box[2] + 4 && y >= box[1] - 1 && y < box[1] + box[3] + 4) return id;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		int id = under(event.x(), event.y());
		if (id < 0) return false;
		int[] box = box(id);
		selected = id;
		dragging = id;
		handleX = side(event.x(), box[0], box[2]);
		handleY = side(event.y(), box[1], box[3]);
		start = box;
		startScaleX = id == Layout.SCORE ? config.scoreScale : Layout.scaleX(config, id);
		startScaleY = id == Layout.SCORE ? config.scoreScale : Layout.scaleY(config, id);
		pressX = event.x();
		pressY = event.y();
		grabX = event.x() - box[0];
		grabY = event.y() - box[1];
		return true;
	}

	/** Which edge the mouse is on, along one direction. The grip is thinner on small things. */
	private static int side(double mouse, int from, int length) {
		double grip = Math.min(4, length / 4.0);
		if (mouse < from + grip) return -1;
		return mouse >= from + length - grip ? 1 : 0;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging < 0) return super.mouseDragged(event, dx, dy);
		if (handleX == 0 && handleY == 0) {
			Layout.move(config, dragging, event.x() - grabX, event.y() - grabY, width, height);
			return true;
		}
		// How far the pulled edges have gone outwards.
		double outX = (event.x() - pressX) * handleX;
		double outY = (event.y() - pressY) * handleY;
		double w = Math.max(1, start[2]);
		double h = Math.max(1, start[3]);
		double fx = 1;
		double fy = 1;
		if (handleX != 0 && handleY != 0) {
			// A corner: one factor for both, taken along the diagonal.
			double factor = 1 + (outX * w + outY * h) / (w * w + h * h);
			fx = fy = Layout.even(dragging, start, startScaleX, startScaleY, factor, width, height);
		} else if (handleX != 0) {
			fx = Math.max(0.01, (w + outX) / w);
		} else {
			fy = Math.max(0.01, (h + outY) / h);
		}
		Layout.resize(config, dragging, start, startScaleX, startScaleY, handleX, handleY, fx, fy, width, height);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging < 0) return super.mouseReleased(event);
		dragging = -1;
		config.save();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double across, double down) {
		int id = under(x, y);
		if (down != 0 && id < 0 && config.crosshair && Math.abs(x - width / 2.0) < 14 && Math.abs(y - height / 2.0) < 14) {
			// The crosshair stays in the middle; only its size changes.
			config.chScale = Math.max(25, Math.min(800, config.chScale + (down > 0 ? 10 : -10)));
			config.save();
			return true;
		}
		if (id < 0 || down == 0) return super.mouseScrolled(x, y, across, down);
		Layout.step(config, id, down > 0 ? 1 : -1, width, height);
		config.save();
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		boolean clock = selected == CLOCK;
		resetOne.active = selected >= 0;
		option.visible = clock || selected == Layout.SCORE;
		option2.visible = clock;
		if (selected == Layout.SCORE) option.setMessage(Component.literal(config.scoreMode()));
		if (clock) {
			option.setMessage(Component.literal(new String[] {"Real time", "Game time", "Both times"}[config.clockMode]));
			option2.setMessage(Component.literal(config.clock24 ? "24 hour" : "12 hour"));
		}
		super.extractRenderState(g, mouseX, mouseY, delta);
		if (selected >= 0 && Layout.on(config, selected)) {
			int[] box = box(selected);
			g.fill(box[0] - 2, box[1] - 2, box[0] + box[2] + 2, box[1] - 1, 0xFFFFFF55);
			g.fill(box[0] - 2, box[1] + box[3] + 1, box[0] + box[2] + 2, box[1] + box[3] + 2, 0xFFFFFF55);
		}
		if (config.crosshair) Overlays.crosshair(g, config, width / 2, height / 2, false);
		int pointed = dragging >= 0 ? dragging : under(mouseX, mouseY);
		readout = "";
		if (pointed == Layout.SCORE) {
			int[] box = box(pointed);
			readout = "Scoreboard  " + box[2] + " x " + box[3];
		} else if (pointed >= 0) {
			readout = "Width " + Layout.scaleX(config, pointed) + "%  Height " + Layout.scaleY(config, pointed) + "%";
		}
		g.centeredText(font, readout, width / 2, height / 2 + 22, 0xFFFFFF55);
		for (int id = 0; id < Layout.ALL; id++) {
			if (!Layout.on(config, id)) continue;
			int[] box = box(id);
			g.fill(box[0] - 1, box[1] - 1, box[0] + box[2] + 1, box[1] + box[3] + 1, 0x4422E288);
			sample(g, id, box);
			if (id != pointed) continue;
			for (int hx = 0; hx <= 2; hx++) {
				for (int hy = 0; hy <= 2; hy++) {
					if (hx == 1 && hy == 1) continue;
					int x = box[0] + box[2] * hx / 2;
					int y = box[1] + box[3] * hy / 2;
					// White corners resize evenly, yellow sides stretch.
					g.fill(x - 2, y - 2, x + 2, y + 2, hx != 1 && hy != 1 ? 0xFFFFFFFF : 0xFFFFFF55);
				}
			}
		}
		g.centeredText(font, "Middle: move. Corner or scroll: resize. Side: stretch.", width / 2, height / 2 + 34, 0xFFFFFFFF);
	}

	private void sample(GuiGraphicsExtractor g, int id, int[] box) {
		if (id < Layout.SCORE) {
			Overlays.draw(g, config, id, true);
		} else if (id == Layout.PICK || id == Layout.DROP) {
			Notifier.drawSample(g, config, id == Layout.DROP);
		} else {
			boolean plain = id == Layout.SCORE || id == Layout.PEEK;
			g.pose().pushMatrix();
			g.pose().translate(box[0], box[1]);
			if (!plain) g.pose().scale(Layout.scaleX(config, id) / 100f, Layout.scaleY(config, id) / 100f);
			if (id == Layout.POTIONS) {
				PotionHud.sample(g, config);
			} else if (id == Layout.INVENTORY) {
				InventoryHud.draw(g, config);
			} else if (id >= Layout.PIECE) {
				ArmorHud.drawPiece(g, config, id - Layout.PIECE, true);
			} else {
				String text = id == Layout.INDICATOR ? "Indicator"
						: id == Layout.DURABILITY ? Layout.DURABILITY_SAMPLE
						: id == Layout.TOTAL ? "x128" : NAMES[id - Layout.SCORE];
				g.text(font, text, 1, 1, 0xFFFFFFFF, true);
			}
			g.pose().popMatrix();
		}
	}
}
