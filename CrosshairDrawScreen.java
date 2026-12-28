package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Draw your own crosshair pixel by pixel: one for normal, one for when a mob is in reach. */
public final class CrosshairDrawScreen extends Screen {
	private static final int N = Config.GRID;
	private static final int CELL = 9;

	private final Config config;
	private final Screen parent;
	private boolean onMob;
	private boolean painting;
	private boolean paint;
	private int gridX;
	private int gridY;

	public CrosshairDrawScreen(Config config, Screen parent, boolean onMob) {
		super(Component.literal("Draw crosshair"));
		this.config = config;
		this.parent = parent;
		this.onMob = onMob;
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
	protected void init() {
		gridX = (width - N * CELL) / 2;
		gridY = Math.max(24, (height - N * CELL - 50) / 2 + 20);
		int y = gridY + N * CELL + 6;
		add(onMob ? "Drawing: On mob" : "Drawing: Normal", width / 2 - 154, y, 104, () -> onMob = !onMob);
		add("Clear", width / 2 - 46, y, 44, () -> set(new String(new char[N * N]).replace('\0', '0')));
		add("Use it", width / 2 + 2, y, 50, () -> {
			config.crosshair = true;
			if (onMob) {
				config.chHit = true;
				config.chHitShape = Overlays.DRAWN;
			} else {
				config.chShape = Overlays.DRAWN;
			}
		});
		add("Done", width / 2 + 56, y, 98, this::onClose);
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), b -> {
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(x, y, w, 18).build());
	}

	private String drawing() {
		return onMob ? config.chDrawHit : config.chDraw;
	}

	private void set(String value) {
		if (onMob) config.chDrawHit = value;
		else config.chDraw = value;
	}

	/** The square under the mouse, or -1. */
	private int cell(double x, double y) {
		int cx = (int) Math.floor((x - gridX) / CELL);
		int cy = (int) Math.floor((y - gridY) / CELL);
		return cx >= 0 && cy >= 0 && cx < N && cy < N ? cy * N + cx : -1;
	}

	private void put(int index) {
		char[] pixels = drawing().toCharArray();
		pixels[index] = paint ? '1' : '0';
		set(new String(pixels));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int index = cell(event.x(), event.y());
		if (index < 0) return super.mouseClicked(event, doubleClick);
		painting = true;
		paint = drawing().charAt(index) != '1'; // starting on a filled square erases
		put(index);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!painting) return super.mouseDragged(event, dx, dy);
		int index = cell(event.x(), event.y());
		if (index >= 0) put(index);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (!painting) return super.mouseReleased(event);
		painting = false;
		config.save();
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Click or drag to paint", width / 2, gridY - 12, 0xFFFFFFFF);
		for (int i = 0; i < N * N; i++) {
			int x = gridX + i % N * CELL;
			int y = gridY + i / N * CELL;
			boolean middle = i % N == N / 2 || i / N == N / 2;
			g.fill(x, y, x + CELL - 1, y + CELL - 1,
					drawing().charAt(i) == '1' ? Overlays.color(onMob ? config.chHitColor : config.chColor)
							: middle ? 0xFF4A4A58 : 0xFF2A2A34);
		}
	}
}
