package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Every setting in one searchable list. */
public final class SettingsScreen extends Screen {
	private static final int W = 312;
	private static final int ROWS = 7;

	/** value: what to show. change: step by -1 or +1. reset: back to the default. */
	private record Entry(String category, String name, java.util.function.Supplier<String> value,
			IntConsumer change, Runnable reset) { }

	private String search = "";
	/** Empty means every category. */
	private final String category;

	private final Engine engine;
	private final Config config;
	private final Profiles profiles;
	private final Screen parent;
	private final Config defaults = new Config();
	private final List<Entry> all = new ArrayList<>();
	private final List<Entry> matches = new ArrayList<>();
	private final Button[] lower = new Button[ROWS];
	private final Button[] values = new Button[ROWS];
	private final Button[] higher = new Button[ROWS];
	private final Button[] resets = new Button[ROWS];
	private boolean confirmReset;
	private int page = 0;
	private int left;
	private int top;

	public SettingsScreen(Engine engine, Config config, Profiles profiles, Screen parent, String category) {
		super(Component.literal("Settings"));
		this.category = category;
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
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 234) / 2);
		build();

		EditBox box = new EditBox(font, left, top + 12, W, 18, Component.literal("Search"));
		box.setMaxLength(40);
		box.setValue(search);
		box.setResponder(value -> {
			search = value;
			page = 0;
			refresh();
		});
		addRenderableWidget(box);

		for (int i = 0; i < ROWS; i++) {
			int row = i;
			int y = 34 + i * 19;
			lower[i] = button("<", 152, y, 18, b -> change(row, -1));
			values[i] = button("", 172, y, 80, b -> change(row, 1));
			higher[i] = button(">", 254, y, 18, b -> change(row, 1));
			resets[i] = button("Reset", 274, y, 38, b -> {
				Entry entry = entry(row);
				if (entry == null) return;
				entry.reset().run();
				config.save();
				refresh();
			});
		}

		button("Prev", 0, 169, 50, b -> {
			page--;
			refresh();
		});
		button("Next", 52, 169, 50, b -> {
			page++;
			refresh();
		});
		button("Reset all shown", 212, 169, 100, b -> {
			// Two clicks, so a whole category isn't wiped by accident.
			if (!confirmReset) {
				confirmReset = true;
				b.setMessage(Component.literal("Click to confirm"));
				return;
			}
			confirmReset = false;
			b.setMessage(Component.literal("Reset all shown"));
			for (Entry entry : matches) entry.reset().run();
			config.save();
			refresh();
		});

		if (category.isEmpty() || category.equals("HUD") || category.equals("Appearance")) {
			button("HUD text and colors", 80, 192, 152, b -> open(new AdvancedScreen(config, this)));
		}
		button("Done", 106, 214, 100, b -> onClose());
		refresh();
	}

	private void open(Screen screen) {
		minecraft.gui.setScreen(screen);
	}

	private Button button(String label, int x, int y, int w, Consumer<Button> action) {
		Button button = Button.builder(Component.literal(label), action::accept).bounds(left + x, top + y, w, 18).build();
		addRenderableWidget(button);
		return button;
	}

	private Entry entry(int row) {
		int index = page * ROWS + row;
		return index < matches.size() ? matches.get(index) : null;
	}

	private void change(int row, int direction) {
		Entry entry = entry(row);
		if (entry == null) return;
		entry.change().accept(direction);
		config.save();
		refresh();
	}

	private void refresh() {
		matches.clear();
		String wanted = search.toLowerCase().trim();
		for (Entry entry : all) {
			if (!category.isEmpty() && !entry.category().equals(category)) continue;
			if ((entry.category() + " " + entry.name()).toLowerCase().contains(wanted)) matches.add(entry);
		}
		page = Math.max(0, Math.min(page, Math.max(0, matches.size() - 1) / ROWS));
		for (int row = 0; row < ROWS; row++) {
			Entry entry = entry(row);
			lower[row].visible = entry != null;
			values[row].visible = entry != null;
			higher[row].visible = entry != null;
			resets[row].visible = entry != null;
			if (entry != null) values[row].setMessage(Component.literal(entry.value().get()));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.text(font, (category.isEmpty() ? "All settings" : category) + " (type to search)", left, top, 0xFFFFFFFF, true);
		for (int row = 0; row < ROWS; row++) {
			Entry entry = entry(row);
			if (entry == null) continue;
			String label = entry.name();
			while (font.width(label) > 148 && label.length() > 1) label = label.substring(0, label.length() - 1);
			g.text(font, label, left, top + 39 + row * 19, 0xFFFFFFFF, true);
		}
		String where = matches.isEmpty() ? "Nothing found" : matches.get(page * ROWS).category();
		g.text(font, where, left + 108, top + 174, 0xFF9AA1AF, true);
	}

	private void toggle(String category, String name, Function<Config, Boolean> get, java.util.function.BiConsumer<Config, Boolean> set) {
		all.add(new Entry(category, name, () -> get.apply(config) ? "On" : "Off",
				d -> set.accept(config, !get.apply(config)),
				() -> set.accept(config, get.apply(defaults))));
	}

	private void choice(String category, String name, String[] names, Function<Config, Integer> get,
			java.util.function.BiConsumer<Config, Integer> set) {
		all.add(new Entry(category, name, () -> names[Math.floorMod(get.apply(config), names.length)],
				d -> set.accept(config, Math.floorMod(get.apply(config) + d, names.length)),
				() -> set.accept(config, get.apply(defaults))));
	}

	private void number(String category, String name, int step, int min, int max, Function<Config, Integer> get,
			java.util.function.BiConsumer<Config, Integer> set) {
		all.add(new Entry(category, name, () -> Integer.toString(get.apply(config)),
				d -> set.accept(config, Math.max(min, Math.min(max, get.apply(config) + d * step))),
				() -> set.accept(config, get.apply(defaults))));
	}

	private void build() {
		all.clear();
		for (int i = 0; i < Engine.PARTS.length; i++) {
			int part = i;
			all.add(new Entry("Blinker", Engine.NAMES[i] + " shown",
					() -> engine.isShown(minecraft, part) ? "Shown" : "Hidden",
					d -> engine.toggle(minecraft, part),
					() -> engine.setManual(minecraft, part, true)));
			all.add(new Entry("Blinker", Engine.NAMES[i] + " speed",
					() -> config.intervals[part] == 0 ? "Off" : config.intervals[part] + "ms",
					d -> engine.changeSpeed(minecraft, part, d),
					() -> engine.changeSpeed(minecraft, part, -Engine.SPEEDS.length)));
		}
		toggle("Blinker", "Resume timers on join", c -> c.resumeTimers, (c, v) -> c.resumeTimers = v);
		toggle("Blinker", "Random timer speed", c -> c.randomTiming, (c, v) -> c.randomTiming = v);
		toggle("Blinker", "Sync all layers", c -> c.syncParts, (c, v) -> c.syncParts = v);
		toggle("Blinker", "Pause while sneaking", c -> c.pauseSneaking, (c, v) -> c.pauseSneaking = v);
		number("Blinker", "Hidden time ms (0 = same)", 100, 0, 5000, c -> c.blinkMs, (c, v) -> c.blinkMs = v);
		number("Blinker", "Random minimum %", 10, 10, 400, c -> c.randomMin, (c, v) -> c.randomMin = v);
		number("Blinker", "Random maximum %", 10, 10, 400, c -> c.randomMax, (c, v) -> c.randomMax = v);

		choice("Animation", "Play mode", Engine.MODES, c -> c.mode, (c, v) -> c.mode = v);
		choice("Animation", "Animation speed", new String[] {"50%", "75%", "100%", "150%", "200%"},
				c -> c.tempo, (c, v) -> c.tempo = v);

		toggle("HUD", "HUD indicator", c -> c.hud, (c, v) -> c.hud = v);
		choice("HUD", "HUD position", Extras.HUD_PLACES, c -> c.hudPlace, (c, v) -> c.hudPlace = v);
		number("HUD", "HUD size %", 10, 50, 200, c -> c.hudScale, (c, v) -> c.hudScale = v);
		number("HUD", "HUD background %", 10, 0, 100, c -> c.hudOpacity, (c, v) -> c.hudOpacity = v);

		choice("Appearance", "Accent color", BlinkerScreen.ACCENT_NAMES, c -> c.accent, (c, v) -> c.accent = v);
		choice("Appearance", "Theme", BlinkerScreen.THEME_NAMES, c -> c.theme, (c, v) -> c.theme = v);
		choice("Appearance", "Menu size", BlinkerScreen.SIZE_NAMES, c -> c.size, (c, v) -> c.size = v);
		choice("Appearance", "Background dim", BlinkerScreen.DIM_NAMES, c -> c.dim, (c, v) -> c.dim = v);
		choice("Appearance", "Menu effect", BlinkerScreen.EFFECTS, c -> c.effect, (c, v) -> c.effect = v);
		choice("Appearance", "Menu button corner", BlinkerScreen.CORNER_NAMES, c -> c.buttonCorner, (c, v) -> c.buttonCorner = v);
		toggle("Appearance", "Rounded corners", c -> c.roundCorners, (c, v) -> c.roundCorners = v);
		toggle("Appearance", "Skin previews", c -> c.showIcons, (c, v) -> c.showIcons = v);
		toggle("General", "Title screen button", c -> c.titleButton, (c, v) -> c.titleButton = v);
		toggle("General", "Pause menu button", c -> c.pauseButton, (c, v) -> c.pauseButton = v);

		choice("World & Server", "Copy coordinates as", Extras.FORMATS, c -> c.copyFormat, (c, v) -> c.copyFormat = v);
		toggle("World & Server", "Clickable chat coordinates", c -> c.clickCoords, (c, v) -> c.clickCoords = v);
		toggle("World & Server", "Reconnect button", c -> c.reconnectButton, (c, v) -> c.reconnectButton = v);

		toggle("Voice", "Send my sounds", c -> c.voiceMaster, (c, v) -> c.voiceMaster = v);
		toggle("Voice", "Only with push-to-talk", c -> c.voicePtt, (c, v) -> c.voicePtt = v);
		toggle("Voice", "Speak my chat", c -> c.tts, (c, v) -> c.tts = v);
		choice("Voice", "Voice style", Voice.STYLES, c -> c.ttsStyle, (c, v) -> c.ttsStyle = v);
		toggle("Voice", "Hear my own speech", c -> c.ttsHear, (c, v) -> c.ttsHear = v);
		number("Voice", "Delay before speaking ms", 250, 0, 10000, c -> c.ttsDelay, (c, v) -> c.ttsDelay = v);
		number("Voice", "Speech speed", 1, -10, 10, c -> c.ttsRate, (c, v) -> c.ttsRate = v);
		number("Voice", "Speech volume %", 10, 10, 200, c -> c.ttsVolume, (c, v) -> c.ttsVolume = v);
		number("Voice", "Device audio volume %", 10, 0, 200, c -> c.appVolume, (c, v) -> c.appVolume = v);
	}
}
