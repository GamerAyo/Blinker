package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

public final class BlinkerScreen extends Screen {
	private static final int W = 220;
	private static final int H = 300;
	private static final int PANEL = 0xFF181C25;
	private static final int DARK = 0xFF12151C;
	private static final int BUTTON = 0xFF212530;
	private static final int PURPLE = 0xFF242033;
	private static final int BLUE = 0xFF5B9BFF;
	private static final int GREEN = 0xFF22E288;
	private static final int RED = 0xFFFF6B6B;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFF6B7282;
	private static final String[] TABS = {"Layers", "Auto", "Animate", "More"};
	private static final int VISIBLE_STEPS = 7;

	// Front faces on the 64x64 skin: base u, v, overlay u, v, width, height.
	private static final int[][] REGIONS = {
		{8, 8, 40, 8, 8, 8},
		{20, 20, 20, 36, 8, 12},
		{36, 52, 52, 52, 4, 12},
		{44, 20, 44, 36, 4, 12},
		{20, 52, 4, 52, 4, 12},
		{4, 20, 4, 36, 4, 12}
	};

	private record Hit(int x, int y, int w, int h, Runnable action) { }

	// Remembered between openings.
	private static int tab = 0;
	private static boolean addShow = true;
	private static int addPart = 1;
	private static int addMs = 250;

	private final Engine engine;
	private final Config config;
	private final List<Hit> hits = new ArrayList<>();
	private float scale = 1;
	private float left;
	private float top;
	private double hoverX;
	private double hoverY;
	private int scroll;

	public BlinkerScreen(Engine engine, Config config) {
		super(Component.literal("Layer Blinker"));
		this.engine = engine;
		this.config = config;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x90000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		hits.clear();
		scale = Math.min(1f, Math.min((width - 8) / (float) W, (height - 8) / (float) H));
		left = (width - W * scale) / 2f;
		top = (height - H * scale) / 2f;

		hoverX = (mouseX - left) / scale;
		hoverY = (mouseY - top) / scale;

		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(scale, scale);

		round(g, -1, -1, W + 2, H + 2, 0xFF2A2F3B);
		round(g, 0, 0, W, H, PANEL);
		// The player's own face, hat layer included.
		Identifier skin = minecraft.player.getSkin().body().texturePath();
		g.blit(RenderPipelines.GUI_TEXTURED, skin, 16, 11, 8, 8, 24, 24, 8, 8, 64, 64);
		g.blit(RenderPipelines.GUI_TEXTURED, skin, 16, 11, 40, 8, 24, 24, 8, 8, 64, 64);
		g.text(font, "Layer Blinker", 48, 14, WHITE, false);
		g.text(font, "Skin layer animator", 48, 26, GREY, false);
		g.text(font, "x", W - 20, 14, GREY, false);
		hit(W - 26, 8, 18, 18, this::onClose);

		int x = 16;
		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int w = font.width(TABS[i]);
			g.text(font, TABS[i], x, 45, tab == i ? WHITE : GREY, false);
			if (tab == i) g.fill(x - 2, 58, x + w + 2, 60, BLUE);
			hit(x - 4, 40, w + 8, 20, () -> tab = index);
			x += w + 20;
		}
		g.fill(16, 60, W - 16, 61, BUTTON);

		switch (tab) {
			case 0 -> layers(g);
			case 1 -> auto(g);
			case 2 -> animate(g);
			default -> more(g);
		}

		if (tab < 2) {
			g.text(font, "• " + engine.status(), 16, 287, engine.statusHiding() ? RED : GREEN, false);
			String count = engine.shownCount(minecraft) + "/" + Engine.PARTS.length + " shown";
			g.text(font, count, W - 16 - font.width(count), 287, GREY, false);
		}

		g.pose().popMatrix();
	}

	private void layers(GuiGraphicsExtractor g) {
		for (int i = 0; i < Engine.PARTS.length; i++) {
			int part = i;
			int y = 66 + i * 27;
			boolean shown = engine.isShown(minecraft, i);
			icon(g, i, 16, y);
			g.text(font, Engine.NAMES[i], 46, y + 8, shown ? WHITE : GREY, false);
			toggle(g, W - 48, y + 4, shown);
			if (hovered(16, y, W - 32, 24)) g.fill(42, y + 25, W - 16, y + 26, BLUE);
			hit(16, y, W - 32, 24, () -> engine.setManual(minecraft, part, !shown));
		}
		button(g, 16, 258, 91, 24, "Show all", BLUE, () -> engine.setAll(minecraft, true));
		button(g, 113, 258, 91, 24, "Hide all", BUTTON, () -> engine.setAll(minecraft, false));
	}

	private void auto(GuiGraphicsExtractor g) {
		for (int i = 0; i < Engine.PARTS.length; i++) {
			int part = i;
			int y = 66 + i * 27;
			int ms = config.intervals[i];
			icon(g, i, 16, y);
			g.text(font, Engine.NAMES[i], 46, y + 8, ms > 0 ? WHITE : GREY, false);
			button(g, 120, y + 2, 20, 20, "-", BUTTON, () -> engine.changeSpeed(minecraft, part, -1));
			g.fill(141, y + 2, 183, y + 22, ms > 0 ? 0xFF1C2742 : DARK);
			g.centeredText(font, ms > 0 ? ms + "ms" : "Off", 162, y + 8, ms > 0 ? BLUE : WHITE);
			button(g, 184, y + 2, 20, 20, "+", BUTTON, () -> engine.changeSpeed(minecraft, part, 1));
		}
		button(g, 16, 258, W - 32, 24, "Stop all timers", BUTTON, () -> engine.stopTimers(minecraft));
	}

	private void animate(GuiGraphicsExtractor g) {
		g.text(font, "QUICK PRESETS", 16, 68, GREY, false);
		button(g, 16, 79, 60, 20, "Blink", PURPLE, () -> preset(0));
		button(g, 80, 79, 60, 20, "Wave", PURPLE, () -> preset(1));
		button(g, 144, 79, 60, 20, "Strobe", PURPLE, () -> preset(2));

		g.text(font, "BUILD YOUR OWN", 16, 105, GREY, false);
		button(g, 16, 116, 48, 20, addShow ? "SHOW" : "HIDE", BUTTON, () -> addShow = !addShow);
		button(g, 68, 116, 84, 20, Engine.partName(addPart), BUTTON, () -> addPart = (addPart + 1) % (Engine.ALL + 1));
		button(g, 156, 116, 48, 20, "+ Add", BLUE, () -> {
			config.steps.add(new Config.Step(addShow, addPart, addMs));
			scroll = Math.max(0, config.steps.size() - VISIBLE_STEPS);
			config.save();
		});

		g.text(font, "STEPS", 16, 146, GREY, false);
		button(g, 118, 141, 18, 17, "-", BUTTON, () -> addMs = Math.max(100, addMs - 50));
		g.centeredText(font, addMs + "ms", 170, 146, WHITE);
		button(g, 186, 141, 18, 17, "+", BUTTON, () -> addMs = Math.min(5000, addMs + 50));

		g.fill(16, 161, W - 16, 252, DARK);
		if (config.steps.isEmpty()) {
			g.centeredText(font, "No steps yet", W / 2, 195, GREY);
			g.centeredText(font, "Tap a preset or build one above", W / 2, 208, GREY);
		}
		scroll = Math.max(0, Math.min(scroll, config.steps.size() - VISIBLE_STEPS));
		for (int row = 0; row < VISIBLE_STEPS && scroll + row < config.steps.size(); row++) {
			int index = scroll + row;
			Config.Step step = config.steps.get(index);
			int y = 165 + row * 12;
			String label = (index + 1) + ". " + (step.show ? "Show " : "Hide ") + Engine.partName(step.part);
			g.text(font, label, 22, y, step.show ? GREEN : RED, false);
			g.text(font, step.ms + "ms", 150, y, GREY, false);
			g.text(font, "x", 192, y, GREY, false);
			hit(186, y - 2, 18, 12, () -> {
				engine.stopAnimation(minecraft);
				config.steps.remove(index);
				config.save();
			});
		}

		button(g, 16, 258, 91, 24, engine.isPlaying() ? "Stop" : "Play", BLUE, () -> engine.togglePlay(minecraft));
		button(g, 113, 258, 91, 24, config.loop ? "Loop: On" : "Loop: Off", BUTTON, () -> {
			config.loop = !config.loop;
			config.save();
		});
	}

	private void more(GuiGraphicsExtractor g) {
		g.text(font, "Resume timers on join", 16, 76, WHITE, false);
		toggle(g, W - 48, 72, config.resumeTimers);
		hit(16, 70, W - 32, 20, () -> {
			config.resumeTimers = !config.resumeTimers;
			config.save();
		});

		g.text(font, "Keys can be changed in", 16, 108, GREY, false);
		g.text(font, "Options > Controls.", 16, 120, GREY, false);
		g.text(font, "Default menu key: K", 16, 138, GREY, false);
		g.text(font, "Very fast blinking may be", 16, 168, GREY, false);
		g.text(font, "against some server rules.", 16, 180, GREY, false);

		button(g, 16, 228, W - 32, 24, "Clear animation steps", BUTTON, () -> {
			engine.stopAnimation(minecraft);
			config.steps.clear();
			config.save();
		});
		button(g, 16, 258, W - 32, 24, "Stop everything", BUTTON, () -> {
			engine.stopAnimation(minecraft);
			engine.stopTimers(minecraft);
		});
	}

	private void preset(int kind) {
		engine.stopAnimation(minecraft);
		config.steps.clear();
		if (kind == 1) {
			for (boolean show : new boolean[] {false, true}) {
				for (int part = 0; part < Engine.PARTS.length; part++) {
					config.steps.add(new Config.Step(show, part, 150));
				}
			}
		} else {
			config.steps.add(new Config.Step(false, Engine.ALL, kind == 0 ? 150 : 100));
			config.steps.add(new Config.Step(true, Engine.ALL, kind == 0 ? 1500 : 100));
		}
		config.loop = true;
		scroll = 0;
		config.save();
		engine.togglePlay(minecraft);
	}

	private void icon(GuiGraphicsExtractor g, int part, int x, int y) {
		g.fill(x, y, x + 24, y + 24, DARK);
		PlayerSkin skin = minecraft.player.getSkin();
		if (part < REGIONS.length) {
			int[] r = REGIONS[part];
			Identifier texture = skin.body().texturePath();
			int unit = r[5] == 8 ? 2 : 1;
			int scaleUp = r[5] == 8 ? 10 : 20;
			int w = r[5] == 8 ? r[4] * unit : r[4] * scaleUp / 12;
			int h = r[5] == 8 ? r[5] * unit : scaleUp;
			int dx = x + (24 - w) / 2;
			int dy = y + (24 - h) / 2;
			g.blit(RenderPipelines.GUI_TEXTURED, texture, dx, dy, r[0], r[1], w, h, r[4], r[5], 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, texture, dx, dy, r[2], r[3], w, h, r[4], r[5], 64, 64);
		} else if (skin.cape() != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.cape().texturePath(), x + 6, y + 2, 1, 1, 12, 20, 10, 16, 64, 32);
		} else {
			g.centeredText(font, "-", x + 12, y + 8, GREY);
		}
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		round(g, x, y, 32, 16, on ? GREEN : 0xFF343A48);
		int knob = on ? x + 18 : x + 2;
		round(g, knob, y + 2, 12, 12, WHITE);
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int color, Runnable action) {
		round(g, x, y, w, h, color);
		if (hovered(x, y, w, h)) round(g, x, y, w, h, 0x22FFFFFF);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, WHITE);
		hit(x, y, w, h, action);
	}

	/** A rectangle with its corners trimmed. */
	private static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 2, y, x + w - 2, y + 1, color);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
		g.fill(x, y + 2, x + w, y + h - 2, color);
		g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
		g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
	}

	private boolean hovered(int x, int y, int w, int h) {
		return hoverX >= x && hoverX < x + w && hoverY >= y && hoverY < y + h;
	}

	private void hit(int x, int y, int w, int h, Runnable action) {
		hits.add(new Hit(x, y, w, h, action));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			double x = (event.x() - left) / scale;
			double y = (event.y() - top) / scale;
			for (Hit hit : hits) {
				if (x >= hit.x && x < hit.x + hit.w && y >= hit.y && y < hit.y + hit.h) {
					hit.action.run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (tab == 2) {
			scroll = Math.max(0, scroll - (int) Math.signum(vertical));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}
}
