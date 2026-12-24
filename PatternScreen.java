package dev.layerblinker;

import java.util.List;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Timeline editor and saved patterns. Sized to fit the smallest GUI (320 x 240). */
public final class PatternScreen extends Screen {
	private static final int W = 312;
	private static final int MAX_STEPS = 200;
	private static final Gson GSON = new Gson();

	private final Engine engine;
	private final Config config;
	private final Screen parent;

	private int selected = 0;
	private int browsing = 0;
	private String name = "My pattern";
	private String message = "";
	/** The action waiting for a second click, so nothing is lost by accident. */
	private String confirm = "";
	private int left;
	private int top;

	public PatternScreen(Engine engine, Config config, Screen parent) {
		super(Component.literal("Patterns"));
		this.engine = engine;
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
		top = Math.max(2, (height - 232) / 2);
		selected = Math.max(0, Math.min(selected, config.steps.size() - 1));
		browsing = Math.max(0, Math.min(browsing, config.patterns.size() - 1));

		EditBox box = new EditBox(font, left, top + 12, 120, 18, Component.literal("Pattern name"));
		box.setMaxLength(32);
		box.setValue(name);
		box.setResponder(value -> name = value);
		addRenderableWidget(box);

		add("Save", 124, 12, 44, this::savePattern);
		add("Rename", 170, 12, 48, this::renamePattern);
		add("Duplicate", 220, 12, 56, this::duplicatePattern);
		add("Del", 278, 12, 34, this::deletePattern);

		add("<", 0, 34, 18, () -> browse(-1));
		add(">", 142, 34, 18, () -> browse(1));
		add("Load", 164, 34, 44, this::loadPattern);
		add("Set default", 210, 34, 102, this::setDefault);

		add("Export", 0, 56, 60, this::exportPattern);
		add("Import", 62, 56, 60, this::importPattern);
		add(engine.isPlaying() ? "Stop" : "Play", 154, 56, 78, () -> engine.togglePlay(minecraft));
		add(engine.isPaused() ? "Resume" : "Pause", 234, 56, 78, engine::togglePause);

		add("Show / Hide", 0, 158, 74, () -> edit(step -> step.show = !step.show));
		add("Layer", 76, 158, 50, () -> edit(step -> step.part = (step.part + 1) % (Engine.ALL + 1)));
		add("-100", 130, 158, 36, () -> edit(step -> step.ms = Math.max(100, step.ms - 100)));
		add("-10", 168, 158, 30, () -> edit(step -> step.ms = Math.max(100, step.ms - 10)));
		add("+10", 200, 158, 30, () -> edit(step -> step.ms = Math.min(5000, step.ms + 10)));
		add("+100", 232, 158, 36, () -> edit(step -> step.ms = Math.min(5000, step.ms + 100)));

		add("Add", 0, 180, 40, this::addStep);
		add("Copy step", 42, 180, 62, this::copyStep);
		add("Delete step", 106, 180, 70, this::deleteStep);
		add("Move left", 178, 180, 66, () -> move(-1));
		add("Move right", 246, 180, 66, () -> move(1));

		add("Done", 106, 208, 100, this::onClose);
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> {
			message = "";
			action.run();
			config.save();
			// Done closes this screen, so there is nothing to rebuild then.
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.text(font, "Patterns", left, top, 0xFFFFFFFF, true);
		g.text(font, message, left + 60, top, 0xFFFFD75E, true);

		String saved = "No saved patterns";
		if (!config.patterns.isEmpty()) {
			Config.Pattern pattern = config.patterns.get(browsing);
			saved = (pattern.name.equals(config.defaultPattern) ? "* " : "") + pattern.name;
		}
		g.centeredText(font, saved, left + 80, top + 39, 0xFFFFFFFF);

		drawTimeline(g);

		String info = "No steps. Press Add.";
		if (!config.steps.isEmpty()) {
			Config.Step step = config.steps.get(selected);
			info = "Step " + (selected + 1) + "/" + config.steps.size() + ": "
					+ (step.show ? "Show " : "Hide ") + Engine.partName(step.part) + ", " + step.ms + "ms";
		}
		g.text(font, info, left, top + 145, 0xFFFFFFFF, true);
	}

	/** One column per step, one row per layer: green is visible, red is hidden. */
	private void drawTimeline(GuiGraphicsExtractor g) {
		int y = top + 78;
		g.fill(left, y, left + W, y + 63, 0xFF12151C);
		String[] rows = {"Hat", "Jkt", "L.Ar", "R.Ar", "L.Lg", "R.Lg", "Cape"};
		for (int i = 0; i < rows.length; i++) {
			g.text(font, rows[i], left + 2, y + i * 9 + 1, 0xFF7C8496, false);
		}
		boolean[] shown = {true, true, true, true, true, true, true};
		for (int s = 0; s < config.steps.size(); s++) {
			Config.Step step = config.steps.get(s);
			for (int i = 0; i < shown.length; i++) {
				if (step.part == Engine.ALL || step.part == i) shown[i] = step.show;
			}
			int x1 = stepX(s);
			int x2 = Math.max(x1 + 1, stepX(s + 1) - 1);
			if (s == selected) g.fill(x1, y, x2, y + 63, 0x44FFFFFF);
			for (int i = 0; i < shown.length; i++) {
				g.fill(x1, y + i * 9 + 2, x2, y + i * 9 + 8, shown[i] ? 0xFF22E288 : 0xFFFF6B6B);
			}
		}
	}

	/** Where a step starts on screen. Widths follow the step durations. */
	private int stepX(int index) {
		long total = 0;
		long before = 0;
		for (int i = 0; i < config.steps.size(); i++) {
			if (i < index) before += config.steps.get(i).ms;
			total += config.steps.get(i).ms;
		}
		int start = left + 28;
		return start + (total == 0 ? 0 : (int) (before * (W - 30) / total));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.y() >= top + 78 && event.y() < top + 141) {
			for (int s = 0; s < config.steps.size(); s++) {
				if (event.x() >= stepX(s) && event.x() < stepX(s + 1)) {
					selected = s;
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private interface Change {
		void apply(Config.Step step);
	}

	private void edit(Change change) {
		if (!config.steps.isEmpty()) change.apply(config.steps.get(selected));
	}

	private void addStep() {
		if (config.steps.size() >= MAX_STEPS) return;
		int at = config.steps.isEmpty() ? 0 : selected + 1;
		config.steps.add(at, new Config.Step(false, Engine.ALL, 250));
		selected = at;
	}

	private void copyStep() {
		if (config.steps.isEmpty() || config.steps.size() >= MAX_STEPS) return;
		Config.Step step = config.steps.get(selected);
		config.steps.add(++selected, new Config.Step(step.show, step.part, step.ms));
	}

	private void deleteStep() {
		if (!config.steps.isEmpty()) config.steps.remove(selected);
	}

	private void move(int change) {
		int to = selected + change;
		if (to < 0 || to >= config.steps.size()) return;
		Config.Step step = config.steps.remove(selected);
		config.steps.add(to, step);
		selected = to;
	}

	private int find(String wanted) {
		List<Config.Pattern> list = config.patterns;
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).name.equalsIgnoreCase(wanted)) return i;
		}
		return -1;
	}

	private boolean confirmed(String action) {
		if (confirm.equals(action)) {
			confirm = "";
			return true;
		}
		confirm = action;
		message = "Click again to confirm";
		return false;
	}

	private void savePattern() {
		String clean = name.trim();
		if (clean.isEmpty() || config.steps.isEmpty()) {
			message = "Need a name and steps";
			return;
		}
		int at = find(clean);
		if (at >= 0) {
			if (!confirmed("save:" + clean)) return;
			config.patterns.get(at).steps = Config.copy(config.steps);
			browsing = at;
		} else {
			config.patterns.add(new Config.Pattern(clean, Config.copy(config.steps)));
			browsing = config.patterns.size() - 1;
		}
		message = "Saved";
	}

	private void renamePattern() {
		if (config.patterns.isEmpty()) return;
		String clean = name.trim();
		if (clean.isEmpty() || find(clean) >= 0) {
			message = "Type a new, unused name";
			return;
		}
		Config.Pattern pattern = config.patterns.get(browsing);
		if (pattern.name.equals(config.defaultPattern)) config.defaultPattern = clean;
		pattern.name = clean;
		message = "Renamed";
	}

	private void duplicatePattern() {
		if (config.patterns.isEmpty()) return;
		Config.Pattern pattern = config.patterns.get(browsing);
		config.patterns.add(new Config.Pattern(unusedName(pattern.name), Config.copy(pattern.steps)));
		browsing = config.patterns.size() - 1;
		name = config.patterns.get(browsing).name;
		message = "Duplicated";
	}

	private String unusedName(String base) {
		String result = base;
		for (int n = 2; find(result) >= 0; n++) result = base + " " + n;
		return result;
	}

	private void deletePattern() {
		if (config.patterns.isEmpty()) return;
		Config.Pattern pattern = config.patterns.get(browsing);
		if (!confirmed("delete:" + pattern.name)) return;
		if (pattern.name.equals(config.defaultPattern)) config.defaultPattern = "";
		config.patterns.remove(browsing);
		message = "Deleted";
	}

	private void browse(int change) {
		if (config.patterns.isEmpty()) return;
		browsing = Math.floorMod(browsing + change, config.patterns.size());
		name = config.patterns.get(browsing).name;
		confirm = "";
	}

	private void loadPattern() {
		if (config.patterns.isEmpty()) return;
		engine.stopAnimation(minecraft);
		Config.Pattern pattern = config.patterns.get(browsing);
		config.steps = Config.copy(pattern.steps);
		name = pattern.name;
		selected = 0;
		message = "Loaded";
	}

	private void setDefault() {
		if (config.patterns.isEmpty()) return;
		config.defaultPattern = config.patterns.get(browsing).name;
		message = "Loads when the game starts";
	}

	private void exportPattern() {
		if (config.steps.isEmpty()) return;
		minecraft.keyboardHandler.setClipboard(GSON.toJson(new Config.Pattern(name.trim(), config.steps)));
		message = "Copied to clipboard";
	}

	/** Adds the pattern on the clipboard as a new one. Existing patterns are never replaced. */
	private void importPattern() {
		Config.Pattern pattern = null;
		try {
			pattern = GSON.fromJson(minecraft.keyboardHandler.getClipboard(), Config.Pattern.class);
		} catch (RuntimeException e) {
			// Not a pattern; handled below.
		}
		if (pattern == null || pattern.steps == null || pattern.steps.isEmpty() || pattern.steps.size() > MAX_STEPS) {
			message = "Clipboard has no pattern";
			return;
		}
		List<Config.Step> steps = Config.clean(pattern.steps);
		String base = pattern.name == null || pattern.name.isBlank() ? "Imported" : pattern.name.trim();
		if (base.length() > 32) base = base.substring(0, 32);
		config.patterns.add(new Config.Pattern(unusedName(base), steps));
		browsing = config.patterns.size() - 1;
		name = config.patterns.get(browsing).name;
		message = "Imported. Press Load";
	}
}
