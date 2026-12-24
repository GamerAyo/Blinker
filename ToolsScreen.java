package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Saved chat snippets and waypoints. */
public final class ToolsScreen extends Screen {
	private static final int W = 312;
	private static final int ROWS = 6;
	private static final int MAX_SNIPPETS = 54;

	private static boolean waypoints = false;

	private final Config config;
	private final Screen parent;
	private String typed = "";
	private String message = "";
	private String confirm = "";
	private int page = 0;
	private int left;
	private int top;

	public ToolsScreen(Config config, Screen parent) {
		super(Component.literal("Chat and waypoints"));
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

	/** Waypoints are kept separately for each server. */
	private List<Config.Waypoint> points() {
		return config.waypoints.computeIfAbsent(Profiles.serverKey(minecraft), key -> new ArrayList<>());
	}

	private int size() {
		return waypoints ? points().size() : config.snippets.size();
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 220) / 2);
		int pages = Math.max(1, (size() + ROWS - 1) / ROWS);
		page = Math.max(0, Math.min(page, pages - 1));

		add("Snippets", 0, 12, 154, () -> {
			waypoints = false;
			page = 0;
			typed = "";
		});
		add("Waypoints", 158, 12, 154, () -> {
			waypoints = true;
			page = 0;
			typed = "";
		});

		EditBox box = new EditBox(font, left, top + 34, 238, 18,
				Component.literal(waypoints ? "Waypoint name" : "Snippet text"));
		box.setMaxLength(waypoints ? 24 : 256);
		box.setValue(typed);
		box.setResponder(value -> typed = value);
		addRenderableWidget(box);
		add(waypoints ? "Add here" : "Add", 242, 34, 70, this::addEntry);

		for (int row = 0; row < ROWS && page * ROWS + row < size(); row++) {
			int index = page * ROWS + row;
			int y = 58 + row * 20;
			add("Copy", 226, y, 44, () -> copy(index));
			add("Del", 274, y, 38, () -> delete(index));
		}

		add("<", 0, 182, 24, () -> page--);
		add(">", 288, 182, 24, () -> page++);
		add("Done", 106, 200, 100, this::onClose);
		if (!waypoints) {
			add("As copy format", 210, 200, 102, () -> {
				if (typed.contains("{x}") || typed.contains("{y}") || typed.contains("{z}")) {
					config.customFormat = typed;
					message = "Set. Pick Custom in More";
				} else {
					message = "Type a format with {x} {y} {z}";
				}
			});
		}
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> {
			message = "";
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.text(font, waypoints ? "Waypoints" : "Snippets", left, top, 0xFFFFFFFF, true);
		g.text(font, message, left + 72, top, 0xFFFFD75E, true);

		for (int row = 0; row < ROWS && page * ROWS + row < size(); row++) {
			int index = page * ROWS + row;
			String line = waypoints ? describe(points().get(index)) : (index + 1) + ". " + config.snippets.get(index);
			while (font.width(line) > 220 && line.length() > 1) line = line.substring(0, line.length() - 1);
			g.text(font, line, left, top + 63 + row * 20, 0xFFFFFFFF, true);
		}

		String help = waypoints
				? (minecraft.player == null ? "Join a world to use waypoints" : "Saved separately for each server")
				: "Ctrl+1 to 9 in chat. {x} {y} {z} work.";
		g.centeredText(font, help, left + W / 2, top + 187, 0xFF9AA1AF);
	}

	private String describe(Config.Waypoint point) {
		String line = point.name + ": " + point.x + " " + point.y + " " + point.z;
		if (minecraft.player == null || minecraft.level == null) return line;
		if (!minecraft.level.dimension().toString().equals(point.dimension)) return line + " (other world)";
		BlockPos here = minecraft.player.blockPosition();
		long dx = point.x - here.getX();
		long dz = point.z - here.getZ();
		return line + " (" + Math.round(Math.sqrt(dx * dx + dz * dz)) + "m)";
	}

	private void addEntry() {
		if (!waypoints) {
			if (typed.isBlank() || config.snippets.size() >= MAX_SNIPPETS) return;
			config.snippets.add(typed);
		} else {
			if (minecraft.player == null || minecraft.level == null) return;
			BlockPos pos = minecraft.player.blockPosition();
			String name = typed.isBlank() ? "Point " + (points().size() + 1) : typed.trim();
			points().add(new Config.Waypoint(name, pos.getX(), pos.getY(), pos.getZ(),
					minecraft.level.dimension().toString()));
		}
		typed = "";
		page = (size() - 1) / ROWS;
	}

	private void copy(int index) {
		if (waypoints) {
			Config.Waypoint point = points().get(index);
			minecraft.keyboardHandler.setClipboard(point.x + " " + point.y + " " + point.z);
		} else {
			minecraft.keyboardHandler.setClipboard(config.snippets.get(index));
		}
		message = "Copied";
	}

	private void delete(int index) {
		String action = (waypoints ? "w" : "s") + index;
		if (!confirm.equals(action)) {
			confirm = action;
			message = "Click Del again to confirm";
			return;
		}
		confirm = "";
		if (waypoints) {
			points().remove(index);
		} else {
			config.snippets.remove(index);
		}
	}
}
