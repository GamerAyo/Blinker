package dev.layerblinker;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pick an open window; that program's sound goes into voice chat. */
public final class AppScreen extends Screen {
	private static final int W = 312;
	private static final int ROWS = 8;

	private final Screen parent;
	private List<AppAudio.Window> shown = List.of();
	private int page;
	private int left;
	private int top;

	public AppScreen(Screen parent) {
		super(Component.literal("Pick a window"));
		this.parent = parent;
		AppAudio.refresh();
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
		top = Math.max(2, (height - 222) / 2);
		shown = AppAudio.windows;
		int pages = Math.max(1, (shown.size() + ROWS - 1) / ROWS);
		page = Math.floorMod(page, pages);
		for (int i = 0; i < ROWS && page * ROWS + i < shown.size(); i++) {
			AppAudio.Window window = shown.get(page * ROWS + i);
			String label = window.program() + ": " + window.title();
			add(font.plainSubstrByWidth(label, W - 10), 0, 24 + i * 20, W, () -> {
				Voice.pickWindow(window.pid(), window.program());
				onClose();
			});
		}
		add("<", 0, 188, 40, () -> { page--; rebuildWidgets(); });
		add(">", 44, 188, 40, () -> { page++; rebuildWidgets(); });
		add("Refresh", 90, 188, 108, AppAudio::refresh);
		add("Back", 212, 188, 100, this::onClose);
	}

	@Override
	public void tick() {
		if (shown != AppAudio.windows) rebuildWidgets();
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
				.bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		String title = !Voice.windows() ? "Window audio needs Windows"
				: AppAudio.loading ? "Looking for windows..." : "Click one to start sending its sound";
		g.centeredText(font, title, left + W / 2, top + 4, 0xFFFFFFFF);
		g.centeredText(font, "Sends the whole program, even with your mic muted.", left + W / 2, top + 212, 0xFFFFD75E);
	}
}
