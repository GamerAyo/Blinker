package dev.layerblinker;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Named snapshots of every setting, including where everything sits and how big it is. */
public final class SavesScreen extends Screen {
	private static final int W = 312;
	private static final int ROWS = 6;

	private final Config config;
	private final Screen parent;
	private String name = "";
	private String message = "";
	private String confirmDelete;
	private int page;
	private int left;
	private int top;

	public SavesScreen(Config config, Screen parent) {
		super(Component.literal("Setting saves"));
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
		top = Math.max(2, (height - 212) / 2);
		EditBox box = new EditBox(font, left, top + 16, 208, 18, Component.literal("Save name"));
		box.setMaxLength(32);
		box.setValue(name);
		box.setResponder(value -> name = value);
		addRenderableWidget(box);
		add("Save current", 212, 15, 100, () -> {
			String wanted = name.trim();
			if (wanted.isEmpty()) {
				message = "Type a name first";
			} else if (config.savedNames().contains(wanted)) {
				message = "That name is taken. Use Replace on it.";
			} else {
				config.saveAs(wanted);
				message = "Saved \"" + wanted + "\"";
				name = "";
			}
		});
		List<String> names = config.savedNames();
		int pages = Math.max(1, (names.size() + ROWS - 1) / ROWS);
		page = Math.min(page, pages - 1);
		for (int i = 0; i < ROWS && page * ROWS + i < names.size(); i++) {
			String save = names.get(page * ROWS + i);
			int y = 40 + i * 21;
			add("Load " + save, 0, y, 188, () -> {
				config.loadSave(save);
				message = "Loaded \"" + save + "\"";
			});
			add("Replace", 192, y, 58, () -> {
				config.saveAs(save);
				message = "Replaced \"" + save + "\"";
			});
			add(save.equals(confirmDelete) ? "\u00a7cSure?" : "Delete", 254, y, 58, () -> {
				if (save.equals(confirmDelete)) {
					config.deleteSave(save);
					message = "Deleted \"" + save + "\"";
					confirmDelete = null;
				} else {
					confirmDelete = save;
				}
			});
		}
		if (pages > 1) add("Page " + (page + 1) + " of " + pages, 0, 188, 154, () -> page = (page + 1) % pages);
		add("Done", 158, 188, 154, this::onClose);
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), b -> {
			action.run();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Setting saves", left + W / 2, top + 2, 0xFFFFFFFF);
		g.centeredText(font, message, left + W / 2, top + 176, 0xFFAAAAAA);
	}
}
