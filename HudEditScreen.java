package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag anything to move it. Resize with the mouse wheel, or by dragging its white corner. */
public final class HudEditScreen extends Screen {
	private static final String[] NAMES = {"Scoreboard", "", "", "", "", "", "Peek panel"};

	private final Config config;
	private final Screen parent;
	private int dragging = -1;
	private boolean sizing;
	private String readout = "";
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
		dragging = id;
		// The corner handle resizes; anywhere else moves.
		sizing = event.x() >= box[0] + box[2] - 4 && event.y() >= box[1] + box[3] - 4;
		grabX = event.x() - (sizing ? box[0] + box[2] : box[0]);
		grabY = event.y() - (sizing ? box[1] + box[3] : box[1]);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging < 0) return super.mouseDragged(event, dx, dy);
		double x = event.x() - grabX;
		double y = event.y() - grabY;
		if (sizing) {
			int[] box = box(dragging);
			Layout.resize(config, dragging, x - box[0], y - box[1], width, height);
		} else {
			Layout.move(config, dragging, x, y, width, height);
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
		super.extractRenderState(g, mouseX, mouseY, delta);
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
			g.fill(box[0] + box[2] - 3, box[1] + box[3] - 3, box[0] + box[2] + 2, box[1] + box[3] + 2, 0xFFFFFFFF);
		}
		g.centeredText(font, "Drag to move. Scroll or drag the white corner to resize.", width / 2, height / 2 + 34, 0xFFFFFFFF);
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
