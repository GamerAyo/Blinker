package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** How the crosshair, armor status, low fire and shield, and the text overlays look. */
public final class HudOptionsScreen extends Screen {
	private static final String[] PAGES = {"Crosshair", "On mob", "Armor", "Fire/Shield", "Text/Score"};
	private static final int W = 312;
	private static int page;

	private final Config config;
	private final Screen parent;
	private int left;
	private int top;
	private int count;

	public HudOptionsScreen(Config config, Screen parent) {
		super(Component.literal("Customize"));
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
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 200) / 2);
		count = 0;
		for (int i = 0; i < PAGES.length; i++) {
			int index = i;
			add((i == page ? "\u00a7e\u00a7n" : "") + PAGES[i], i * 63, 14, 60, () -> page = index);
		}
		if (page == 0) {
			option("Custom crosshair: " + onOff(config.crosshair), () -> config.crosshair = !config.crosshair);
			option("Shape: " + Overlays.SHAPES[Math.floorMod(config.chShape, Overlays.SHAPES.length)], () -> config.chShape = (config.chShape + 1) % Overlays.SHAPES.length);
			stepper("Size: " + config.chSize, () -> config.chSize = Math.max(1, config.chSize - 1), () -> config.chSize = Math.min(40, config.chSize + 1));
			stepper("Gap: " + config.chGap, () -> config.chGap = Math.max(0, config.chGap - 1), () -> config.chGap = Math.min(20, config.chGap + 1));
			stepper("Thickness: " + config.chThick, () -> config.chThick = Math.max(1, config.chThick - 1), () -> config.chThick = Math.min(8, config.chThick + 1));
			stepper("Overall: " + config.chScale + "%", () -> config.chScale = Math.max(50, config.chScale - 25), () -> config.chScale = Math.min(400, config.chScale + 25));
			option("Color: " + Overlays.COLORS[Math.floorMod(config.chColor, Overlays.COLORS.length)], () -> config.chColor = (config.chColor + 1) % Overlays.COLORS.length);
			option("Outline: " + onOff(config.chOutline), () -> config.chOutline = !config.chOutline);
			option("Center dot: " + onOff(config.chDot), () -> config.chDot = !config.chDot);
			option("Drawing pixel size: " + config.chPixel, () -> config.chPixel = config.chPixel % 6 + 1);
			option("Draw my own...", () -> minecraft.gui.setScreen(new CrosshairDrawScreen(config, this, false)));
		} else if (page == 1) {
			option("Mob crosshair: " + onOff(config.chHit), () -> config.chHit = !config.chHit);
			option("Shape: " + Overlays.SHAPES[Math.floorMod(config.chHitShape, Overlays.SHAPES.length)], () -> config.chHitShape = (config.chHitShape + 1) % Overlays.SHAPES.length);
			option("Color: " + Overlays.COLORS[Math.floorMod(config.chHitColor, Overlays.COLORS.length)], () -> config.chHitColor = (config.chHitColor + 1) % Overlays.COLORS.length);
			option("Draw my own...", () -> minecraft.gui.setScreen(new CrosshairDrawScreen(config, this, true)));
		} else if (page == 2) {
			option("Armor status: " + onOff(config.armor), () -> config.armor = !config.armor);
			option("Layout: " + (config.armorVertical ? "Vertical" : "Horizontal"), () -> config.armorVertical = !config.armorVertical);
			option("Durability: " + Overlays.ARMOR_TEXT[Math.floorMod(config.armorText, 4)], () -> config.armorText = (config.armorText + 1) % 4);
			option("Size: " + config.armorScale + "%", () -> config.armorScale = next(config.armorScale, 50, 200, 25));
			option("Background: " + onOff(config.armorBack), () -> config.armorBack = !config.armorBack);
			option("Color by wear: " + onOff(config.armorColor), () -> config.armorColor = !config.armorColor);
			option("Main hand: " + onOff(config.armorHeld), () -> config.armorHeld = !config.armorHeld);
			option("Off hand: " + onOff(config.armorOffhand), () -> config.armorOffhand = !config.armorOffhand);
			option("Empty slots: " + onOff(config.armorEmpty), () -> config.armorEmpty = !config.armorEmpty);
			option("Reverse order: " + onOff(config.armorReverse), () -> config.armorReverse = !config.armorReverse);
			option("Numbers: " + (config.armorTextLeft ? "Left" : "Right"), () -> config.armorTextLeft = !config.armorTextLeft);
		} else if (page == 3) {
			option("Low fire: " + onOff(config.lowFire), () -> config.lowFire = !config.lowFire);
			option("Low shield: " + onOff(config.lowShield), () -> config.lowShield = !config.lowShield);
			option("Fire lowered: " + config.fireLow + "%", () -> config.fireLow = next(config.fireLow, 10, 100, 10));
			option("Shield lowered: " + config.shieldLow + "%", () -> config.shieldLow = next(config.shieldLow, 10, 100, 10));
		} else {
			option("FPS: " + onOff(config.fps), () -> config.fps = !config.fps);
			option("Ping: " + onOff(config.ping), () -> config.ping = !config.ping);
			option("Text size: " + config.textScale + "%", () -> config.textScale = next(config.textScale, 50, 200, 25));
			option("Text color: " + Overlays.COLORS[Math.floorMod(config.textColor, Overlays.COLORS.length)], () -> config.textColor = (config.textColor + 1) % Overlays.COLORS.length);
			option("Text background: " + onOff(config.textBack), () -> config.textBack = !config.textBack);
			option("Scoreboard: " + (config.scoreboard ? "Shown" : "Hidden"), () -> config.scoreboard = !config.scoreboard);
			option("FPS/ping colors: " + onOff(config.statColors), () -> config.statColors = !config.statColors);
			option("FPS/ping detail: " + onOff(config.statDetail), () -> config.statDetail = !config.statDetail);
			option("Scoreboard size: " + config.scoreScale + "%", () -> config.scoreScale = next(config.scoreScale, 50, 150, 10));
		}
		add("Move things on screen", 0, 178, 154, () -> minecraft.gui.setScreen(new HudEditScreen(config, this)));
		add("Done", 158, 178, 154, this::onClose);
	}

	/** One cell with a minus and a plus button around the value. */
	private void stepper(String label, Runnable down, Runnable up) {
		int x = count % 2 * 158;
		int y = 38 + count / 2 * 20;
		add("-", x, y, 20, down);
		add(label, x + 21, y, 112, up);
		add("+", x + 134, y, 20, up);
		count++;
	}

	private static int next(int value, int min, int max, int step) {
		return value + step > max ? min : value + step;
	}

	private static String onOff(boolean on) {
		return on ? "\u00a7aON" : "\u00a7cOFF";
	}

	private void option(String label, Runnable action) {
		add(label, count % 2 * 158, 38 + count / 2 * 20, 154, action);
		count++;
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), b -> {
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Customize", left + W / 2, top + 2, 0xFFFFFFFF);
		if (page < 2) {
			// Preview
			int x = left + W * 3 / 4;
			g.fill(x - 40, top + 139, x + 40, top + 175, 0xFF303844);
			Overlays.crosshair(g, config, x, top + 157, page == 1);
		}
		if (page == 1 && minecraft.player != null) {
			String reach = String.format(java.util.Locale.ROOT, "%.1f", minecraft.player.entityInteractionRange());
			g.text(font, "Your reach: " + reach + " blocks", left + 4, top + 153, 0xFFFFFFFF, true);
		}
	}
}
