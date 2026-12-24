package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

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
	private static final int GREEN = 0xFF22E288;
	private static final int RED = 0xFFFF6B6B;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFF7C8496;
	private static final String[] TABS = {"Layers", "Auto", "Animate", "More", "Style"};
	private static final String[] ACCENT_NAMES = {"Blue", "Purple", "Pink", "Green", "Orange", "Red"};
	private static final int[] ACCENTS = {0xFF5B9BFF, 0xFF9B6BFF, 0xFFFF6BB5, 0xFF1FB574, 0xFFE8892B, 0xFFE05252};
	private static final String[] THEME_NAMES = {"Slate", "Black", "Navy", "Plum", "Vanilla", "Minimal", "Neon", "Cyberpunk", "Glitch"};
	// Panel, inset and button colours for each theme.
	private static final int[][] THEMES = {
		{0xFF181C25, 0xFF12151C, 0xFF262B37},
		{0xFF0C0C0E, 0xFF000000, 0xFF1D1D21},
		{0xFF111C36, 0xFF0B1326, 0xFF1F2E52},
		{0xFF221729, 0xFF18101E, 0xFF35243F},
		{0xFF3A3A3A, 0xFF242424, 0xFF6B6B6B},
		{0xD0101010, 0x60000000, 0x40FFFFFF},
		{0xFF07121A, 0xFF02080D, 0xFF0F4C5C},
		{0xFF1D1030, 0xFF120820, 0xFF5A1E5E},
		{0xFF111111, 0xFF050505, 0xFF23402F}
	};
	private static final String[] SIZE_NAMES = {"Small", "Normal", "Large"};
	private static final float[] SIZES = {0.8f, 1f, 1.25f};
	private static final String[] DIM_NAMES = {"None", "Light", "Dark"};
	private static final int[] DIMS = {0x00000000, 0x50000000, 0x90000000};
	private static final String[] CORNER_NAMES = {"Top left", "Top right", "Bottom left", "Bottom right"};
	private static final int VISIBLE_STEPS = 4;
	private static final String[] EFFECTS = {"No effect", "Scanlines", "VHS", "Glitch", "Tint"};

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
	private final Profiles profiles;
	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private float scale = 1;
	private float left;
	private float top;
	private double hoverX;
	private double hoverY;
	private int scroll;

	public BlinkerScreen(Engine engine, Config config, Profiles profiles, Screen parent) {
		super(Component.literal("Layer Blinker"));
		this.engine = engine;
		this.config = config;
		this.profiles = profiles;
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
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		// On the title screen there is no world behind the menu, so paint over it.
		g.fill(0, 0, width, height, minecraft.player == null ? 0xFF101014 : DIMS[Math.floorMod(config.dim, DIMS.length)]);
	}

	private int accent() {
		return Config.color(config.customAccent, ACCENTS[Math.floorMod(config.accent, ACCENTS.length)]);
	}

	private int[] theme() {
		return THEMES[Math.floorMod(config.theme, THEMES.length)];
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		hits.clear();
		float fit = Math.min((width - 8) / (float) W, (height - 8) / (float) H);
		scale = Math.min(SIZES[Math.floorMod(config.size, SIZES.length)], fit);
		left = (width - W * scale) / 2f;
		top = (height - H * scale) / 2f;
		hoverX = (mouseX - left) / scale;
		hoverY = (mouseY - top) / scale;

		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(scale, scale);

		round(g, -1, -1, W + 2, H + 2, theme()[2]);
		round(g, 0, 0, W, H, theme()[0]);
		int textX = 16;
		if (minecraft.player != null && config.showIcons) {
			// The player's own face, hat layer included.
			Identifier skin = minecraft.player.getSkin().body().texturePath();
			g.blit(RenderPipelines.GUI_TEXTURED, skin, 16, 11, 8, 8, 24, 24, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin, 16, 11, 40, 8, 24, 24, 8, 8, 64, 64);
			textX = 48;
		}
		g.text(font, "Layer Blinker", textX, 14, WHITE, false);
		g.text(font, "Skin layer animator", textX, 26, GREY, false);
		g.text(font, "x", W - 20, 14, GREY, false);
		hit(W - 26, 8, 18, 18, this::onClose);

		int x = 14;
		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int w = font.width(TABS[i]);
			g.text(font, TABS[i], x, 45, tab == i ? WHITE : GREY, false);
			if (tab == i) g.fill(x - 2, 58, x + w + 2, 60, accent());
			hit(x - 4, 40, w + 8, 20, () -> tab = index);
			x += w + 11;
		}
		g.fill(16, 60, W - 16, 61, theme()[2]);

		switch (tab) {
			case 0 -> layers(g);
			case 1 -> auto(g);
			case 2 -> animate(g);
			case 3 -> more(g);
			default -> style(g);
		}

		if (tab < 2) {
			g.text(font, "• " + engine.status(), 16, 287, engine.statusHiding() ? RED : GREEN, false);
			String count = engine.shownCount(minecraft) + "/" + Engine.PARTS.length + " shown";
			g.text(font, count, W - 16 - font.width(count), 287, GREY, false);
		}

		effect(g);

		g.pose().popMatrix();
	}

	/** Drawn over this menu only, using plain rectangles so it stays cheap. */
	private void effect(GuiGraphicsExtractor g) {
		int kind = Math.floorMod(config.effect, EFFECTS.length);
		long time = System.currentTimeMillis();
		if (kind == 1 || kind == 2) {
			for (int y = 0; y < H; y += 3) g.fill(0, y, W, y + 1, 0x30000000);
		}
		if (kind == 2) {
			int band = (int) (time / 12 % H);
			g.fill(0, band, W, Math.min(H, band + 8), 0x18FFFFFF);
		}
		if (kind == 3) {
			// A new set of slices a few times a second.
			long frame = time / 180;
			for (int i = 0; i < 3; i++) {
				int y = (int) Math.floorMod(frame * 71 + i * 97, H - 4);
				int shift = (int) Math.floorMod(frame * 13 + i * 29, 60);
				g.fill(shift, y, W - 60 + shift, y + 2, i % 2 == 0 ? 0x4000FFFF : 0x40FF00AA);
			}
		}
		if (kind == 4) g.fill(0, 0, W, H, (accent() & 0x00FFFFFF) | 0x20000000);
	}

	private void layers(GuiGraphicsExtractor g) {
		for (int i = 0; i < Engine.PARTS.length; i++) {
			int part = i;
			int y = 66 + i * 27;
			boolean shown = engine.isShown(minecraft, i);
			int textX = icon(g, i, 16, y);
			g.text(font, Engine.NAMES[i], textX, y + 8, shown ? WHITE : GREY, false);
			toggle(g, W - 48, y + 4, shown);
			if (hovered(16, y, W - 32, 24)) g.fill(textX, y + 25, W - 16, y + 26, accent());
			hit(16, y, W - 32, 24, () -> engine.setManual(minecraft, part, !shown));
		}
		button(g, 16, 258, 91, 24, "Show all", accent(), () -> engine.setAll(minecraft, true));
		button(g, 113, 258, 91, 24, "Hide all", theme()[2], () -> engine.setAll(minecraft, false));
	}

	private void auto(GuiGraphicsExtractor g) {
		for (int i = 0; i < Engine.PARTS.length; i++) {
			int part = i;
			int y = 66 + i * 27;
			int ms = config.intervals[i];
			int textX = icon(g, i, 16, y);
			g.text(font, Engine.NAMES[i], textX, y + 8, ms > 0 ? WHITE : GREY, false);
			button(g, 120, y + 2, 20, 20, "-", theme()[2], () -> engine.changeSpeed(minecraft, part, -1));
			g.fill(141, y + 2, 183, y + 22, theme()[1]);
			g.centeredText(font, ms > 0 ? ms + "ms" : "Off", 162, y + 8, ms > 0 ? accent() : WHITE);
			button(g, 184, y + 2, 20, 20, "+", theme()[2], () -> engine.changeSpeed(minecraft, part, 1));
		}
		button(g, 16, 258, 91, 24, "Stop timers", theme()[2], () -> engine.stopTimers(minecraft));
		button(g, 113, 258, 91, 24, "Advanced", theme()[2],
				() -> minecraft.gui.setScreen(new AdvancedScreen(config, this)));
	}

	private void animate(GuiGraphicsExtractor g) {
		String[] presets = {"Blink", "Wave", "Strobe", "Heart", "Sides", "Build", "Disco", "Cape"};
		g.text(font, "PRESETS", 16, 68, GREY, false);
		for (int i = 0; i < presets.length; i++) {
			int kind = i;
			button(g, 16 + (i % 4) * 48, 79 + (i / 4) * 21, 44, 18, presets[i], theme()[2], () -> preset(kind));
		}

		g.text(font, "BUILD YOUR OWN", 16, 124, GREY, false);
		button(g, 16, 134, 48, 18, addShow ? "SHOW" : "HIDE", theme()[2], () -> addShow = !addShow);
		button(g, 68, 134, 84, 18, Engine.partName(addPart), theme()[2], () -> addPart = (addPart + 1) % (Engine.ALL + 1));
		button(g, 156, 134, 48, 18, "+ Add", accent(), () -> {
			config.steps.add(new Config.Step(addShow, addPart, addMs));
			scroll = Math.max(0, config.steps.size() - VISIBLE_STEPS);
			config.save();
		});

		g.text(font, "STEPS", 16, 160, GREY, false);
		button(g, 118, 155, 18, 17, "-", theme()[2], () -> addMs = Math.max(100, addMs - 50));
		g.centeredText(font, addMs + "ms", 170, 160, WHITE);
		button(g, 186, 155, 18, 17, "+", theme()[2], () -> addMs = Math.min(5000, addMs + 50));

		g.fill(16, 175, W - 16, 234, theme()[1]);
		if (config.steps.isEmpty()) {
			g.centeredText(font, "No steps yet", W / 2, 192, GREY);
			g.centeredText(font, "Pick a preset or add one", W / 2, 206, GREY);
		}
		scroll = Math.max(0, Math.min(scroll, config.steps.size() - VISIBLE_STEPS));
		for (int row = 0; row < VISIBLE_STEPS && scroll + row < config.steps.size(); row++) {
			int index = scroll + row;
			Config.Step step = config.steps.get(index);
			int y = 180 + row * 13;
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

		button(g, 16, 237, W - 32, 17, "Edit and save patterns", theme()[2],
				() -> minecraft.gui.setScreen(new PatternScreen(engine, config, this)));

		button(g, 16, 258, 91, 24, engine.isPlaying() ? "Stop" : "Play", accent(), () -> engine.togglePlay(minecraft));
		cycle(g, 113, 258, 91, 24, Engine.MODES, config.mode, value -> config.mode = value);
	}

	private void more(GuiGraphicsExtractor g) {
		switchRow(g, 68, "Resume timers on join", config.resumeTimers, () -> config.resumeTimers = !config.resumeTimers);
		switchRow(g, 90, "Random timer speed", config.randomTiming, () -> config.randomTiming = !config.randomTiming);
		switchRow(g, 112, "Pause while sneaking", config.pauseSneaking, () -> config.pauseSneaking = !config.pauseSneaking);

		g.text(font, "Animation speed", 16, 140, WHITE, false);
		String[] tempos = new String[Engine.TEMPOS.length];
		for (int i = 0; i < tempos.length; i++) tempos[i] = Engine.TEMPOS[i] + "%";
		cycle(g, 140, 135, 64, 18, tempos, config.tempo, value -> config.tempo = value);

		switchRow(g, 162, "HUD indicator", config.hud, () -> config.hud = !config.hud);
		cycleRow(g, 184, "HUD position", Extras.HUD_PLACES, config.hudPlace, value -> config.hudPlace = value);
		cycleRow(g, 205, "Copy coords as", Extras.FORMATS, config.copyFormat, value -> config.copyFormat = value);

		button(g, 16, 228, 91, 24, "Profiles", theme()[2],
				() -> minecraft.gui.setScreen(new ProfileScreen(profiles, config, this)));
		button(g, 113, 228, 91, 24, "Clear steps", theme()[2], () -> {
			engine.stopAnimation(minecraft);
			config.steps.clear();
			config.save();
		});
		button(g, 16, 258, 91, 24, "Chat & points", theme()[2],
				() -> minecraft.gui.setScreen(new ToolsScreen(config, this)));
		button(g, 113, 258, 91, 24, "Stop all", accent(), () -> engine.stopEverything(minecraft));
	}

	private void style(GuiGraphicsExtractor g) {
		cycleRow(g, 66, "Accent color", ACCENT_NAMES, config.accent, value -> config.accent = value);
		cycleRow(g, 87, "Theme", THEME_NAMES, config.theme, value -> config.theme = value);
		cycleRow(g, 108, "Menu size", SIZE_NAMES, config.size, value -> config.size = value);
		cycleRow(g, 129, "Background dim", DIM_NAMES, config.dim, value -> config.dim = value);
		cycleRow(g, 150, "Menu button at", CORNER_NAMES, config.buttonCorner, value -> config.buttonCorner = value);
		switchRow(g, 172, "Rounded corners", config.roundCorners, () -> config.roundCorners = !config.roundCorners);
		switchRow(g, 193, "Skin previews", config.showIcons, () -> config.showIcons = !config.showIcons);
		switchRow(g, 214, "Title screen button", config.titleButton, () -> config.titleButton = !config.titleButton);
		switchRow(g, 235, "Pause menu button", config.pauseButton, () -> config.pauseButton = !config.pauseButton);
		cycle(g, 16, 258, 91, 24, EFFECTS, config.effect, value -> config.effect = value);
		button(g, 113, 258, 91, 24, "Reset style", theme()[2], () -> {
			config.resetLooks();
			config.save();
		});
	}

	private void preset(int kind) {
		engine.stopAnimation(minecraft);
		config.steps.clear();
		switch (kind) {
			case 0 -> {
				step(false, Engine.ALL, 150);
				step(true, Engine.ALL, 1500);
			}
			case 1 -> {
				for (int part = 0; part < Engine.PARTS.length; part++) step(false, part, 150);
				for (int part = 0; part < Engine.PARTS.length; part++) step(true, part, 150);
			}
			case 2 -> {
				step(false, Engine.ALL, 100);
				step(true, Engine.ALL, 100);
			}
			case 3 -> {
				step(false, Engine.ALL, 120);
				step(true, Engine.ALL, 150);
				step(false, Engine.ALL, 120);
				step(true, Engine.ALL, 900);
			}
			case 4 -> {
				// Left sleeve and leg swap with the right ones.
				step(false, 2, 100);
				step(false, 4, 100);
				step(true, 3, 100);
				step(true, 5, 400);
				step(true, 2, 100);
				step(true, 4, 100);
				step(false, 3, 100);
				step(false, 5, 400);
			}
			case 5 -> {
				step(false, Engine.ALL, 400);
				for (int part : new int[] {4, 5, 1, 2, 3, 0, 6}) step(true, part, 200);
				step(true, Engine.ALL, 1000);
			}
			case 6 -> {
				ThreadLocalRandom random = ThreadLocalRandom.current();
				for (int i = 0; i < 24; i++) step(random.nextBoolean(), random.nextInt(Engine.PARTS.length), 100);
			}
			default -> {
				step(false, 6, 250);
				step(true, 6, 250);
			}
		}
		config.mode = 0;
		scroll = 0;
		config.save();
		engine.togglePlay(minecraft);
	}

	private void step(boolean show, int part, int ms) {
		config.steps.add(new Config.Step(show, part, ms));
	}

	/** Draws the layer preview and returns where the layer's name should start. */
	private int icon(GuiGraphicsExtractor g, int part, int x, int y) {
		if (!config.showIcons) return x;
		g.fill(x, y, x + 24, y + 24, theme()[1]);
		if (minecraft.player == null) {
			// No skin is loaded on the title screen.
			g.centeredText(font, Engine.NAMES[part].substring(0, 1), x + 12, y + 8, GREY);
			return x + 30;
		}
		PlayerSkin skin = minecraft.player.getSkin();
		if (part < REGIONS.length) {
			int[] r = REGIONS[part];
			Identifier texture = skin.body().texturePath();
			int w = r[4] == 8 && r[5] == 8 ? 16 : r[4] * 20 / 12;
			int h = r[4] == 8 && r[5] == 8 ? 16 : 20;
			int dx = x + (24 - w) / 2;
			int dy = y + (24 - h) / 2;
			g.blit(RenderPipelines.GUI_TEXTURED, texture, dx, dy, r[0], r[1], w, h, r[4], r[5], 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, texture, dx, dy, r[2], r[3], w, h, r[4], r[5], 64, 64);
		} else if (skin.cape() != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.cape().texturePath(), x + 6, y + 2, 1, 1, 12, 20, 10, 16, 64, 32);
		} else {
			g.centeredText(font, "-", x + 12, y + 8, GREY);
		}
		return x + 30;
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		round(g, x, y, 32, 16, on ? GREEN : 0xFF3A4050);
		round(g, on ? x + 18 : x + 2, y + 2, 12, 12, WHITE);
	}

	private void switchRow(GuiGraphicsExtractor g, int y, String label, boolean on, Runnable flip) {
		g.text(font, label, 16, y + 5, WHITE, false);
		toggle(g, W - 48, y + 1, on);
		hit(16, y, W - 32, 18, () -> {
			flip.run();
			config.save();
		});
	}

	private void cycleRow(GuiGraphicsExtractor g, int y, String label, String[] names, int value, java.util.function.IntConsumer set) {
		g.text(font, label, 16, y + 5, WHITE, false);
		cycle(g, 124, y, 80, 18, names, value, set);
	}

	/** A button that steps through a list of choices. */
	private void cycle(GuiGraphicsExtractor g, int x, int y, int w, int h, String[] names, int value, java.util.function.IntConsumer set) {
		int current = Math.floorMod(value, names.length);
		button(g, x, y, w, h, names[current], theme()[2], () -> {
			set.accept((current + 1) % names.length);
			config.save();
		});
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int color, Runnable action) {
		round(g, x, y, w, h, color);
		if (hovered(x, y, w, h)) round(g, x, y, w, h, 0x22FFFFFF);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, WHITE);
		hit(x, y, w, h, action);
	}

	/** A rectangle, with its corners trimmed if rounded corners are on. */
	private void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		if (!config.roundCorners) {
			g.fill(x, y, x + w, y + h, color);
			return;
		}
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
