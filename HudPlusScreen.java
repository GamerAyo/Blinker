package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Settings for the armor, potion and inventory displays, including which effects to hide. */
public final class HudPlusScreen extends Screen {
	private static final String[] PAGES = {"Armor", "Look", "Potions", "Inventory", "Effects", "Clock"};
	private static final int W = 312;
	private static int page;

	private final Config config;
	private final Screen parent;
	private int left;
	private int top;
	private int count;

	public HudPlusScreen(Config config, Screen parent) {
		super(Component.literal("HUD+"));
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
		top = Math.max(2, (height - 204) / 2);
		count = 0;
		for (int i = 0; i < PAGES.length; i++) {
			int index = i;
			add((i == page ? "\u00a7e\u00a7n" : "") + PAGES[i], i * 52, 14, 50, () -> page = index);
		}
		if (page == 0) {
			flag("Armor HUD", config.armor, () -> config.armor = !config.armor);
			flag("Move as one", config.armorMoveAll, () -> config.armorMoveAll = !config.armorMoveAll);
			flag("Armor", config.armorWorn, () -> config.armorWorn = !config.armorWorn);
			flag("Main hand", config.armorHeld, () -> config.armorHeld = !config.armorHeld);
			flag("Off hand", config.armorOffhand, () -> config.armorOffhand = !config.armorOffhand);
			flag("Arrow count", config.armorArrows, () -> config.armorArrows = !config.armorArrows);
			flag("Arrows without bow", config.armorArrowsAlways, () -> config.armorArrowsAlways = !config.armorArrowsAlways);
			flag("Free slots", config.armorFree, () -> config.armorFree = !config.armorFree);
			stepper("Hide above: " + config.armorHideAbove + "%", () -> config.armorHideAbove = Math.max(5, config.armorHideAbove - 5),
					() -> config.armorHideAbove = Math.min(100, config.armorHideAbove + 5));
			flag("With F3", config.armorDebug, () -> config.armorDebug = !config.armorDebug);
		} else if (page == 1) {
			option("Numbers: " + Overlays.ARMOR_TEXT[Math.floorMod(config.armorText, 4)], () -> config.armorText = (config.armorText + 1) % 4);
			option("Numbers side: " + (config.armorTextLeft ? "Left" : "Right"), () -> config.armorTextLeft = !config.armorTextLeft);
			flag("Bars", config.armorBars, () -> config.armorBars = !config.armorBars);
			flag("Color by wear", config.armorColor, () -> config.armorColor = !config.armorColor);
			flag("Background", config.armorBack, () -> config.armorBack = !config.armorBack);
			flag("Empty slots", config.armorEmpty, () -> config.armorEmpty = !config.armorEmpty);
			flag("Item count", config.armorCount, () -> config.armorCount = !config.armorCount);
			option("Layout: " + (config.armorColumns ? "Two columns" : config.armorVertical ? "Vertical" : "Horizontal"), () -> {
				if (config.armorColumns) {
					config.armorColumns = false;
					config.armorVertical = true;
				} else if (config.armorVertical) {
					config.armorVertical = false;
				} else {
					config.armorColumns = true;
				}
			});
			flag("Reverse order", config.armorReverse, () -> config.armorReverse = !config.armorReverse);
			stepper("Gap: " + config.armorGap, () -> config.armorGap = Math.max(0, config.armorGap - 1),
					() -> config.armorGap = Math.min(20, config.armorGap + 1));
		} else if (page == 2) {
			flag("Potion HUD", config.potions, () -> config.potions = !config.potions);
			flag("Background", config.potionBack, () -> config.potionBack = !config.potionBack);
			flag("Mini mode", config.potionMini, () -> config.potionMini = !config.potionMini);
			flag("Horizontal", config.potionHorizontal, () -> config.potionHorizontal = !config.potionHorizontal);
			flag("Effect names", config.potionNames, () -> config.potionNames = !config.potionNames);
			flag("Levels", config.potionLevels, () -> config.potionLevels = !config.potionLevels);
			flag("Show hidden", config.potionHidden, () -> config.potionHidden = !config.potionHidden);
			stepper("Opacity: " + config.potionAlpha + "%", () -> config.potionAlpha = Math.max(10, config.potionAlpha - 10),
					() -> config.potionAlpha = Math.min(100, config.potionAlpha + 10));
			stepper("Gap: " + config.potionGap, () -> config.potionGap = Math.max(0, config.potionGap - 1),
					() -> config.potionGap = Math.min(30, config.potionGap + 1));
			stepper("Full bar: " + config.potionBar + "s", () -> config.potionBar = Math.max(30, config.potionBar - 30),
					() -> config.potionBar = Math.min(1200, config.potionBar + 30));
			flag("With F3", config.potionDebug, () -> config.potionDebug = !config.potionDebug);
		} else if (page == 3) {
			flag("Inventory HUD", config.invHud, () -> config.invHud = !config.invHud);
			flag("Background", config.invBack, () -> config.invBack = !config.invBack);
			flag("Mini mode", config.invMini, () -> config.invMini = !config.invMini);
			flag("Vertical", config.invVertical, () -> config.invVertical = !config.invVertical);
			stepper("Opacity: " + config.invAlpha + "%", () -> config.invAlpha = Math.max(0, config.invAlpha - 10),
					() -> config.invAlpha = Math.min(100, config.invAlpha + 10));
		} else if (page == 5) {
			option("Show: " + new String[] {"Real time", "Game time", "Both"}[config.clockMode], () -> config.clockMode = (config.clockMode + 1) % 3);
			option("Format: " + (config.clock24 ? "24 hour" : "12 hour"), () -> config.clock24 = !config.clock24);
			flag("Clock on screen", config.extraOn[3], () -> config.extraOn[3] = !config.extraOn[3]);
			stepper("Peek range: " + config.peekRange, () -> config.peekRange = Math.max(3, config.peekRange - 1),
					() -> config.peekRange = Math.min(32, config.peekRange + 1));
		} else {
			for (String id : config.seenEffects.stream().sorted().limit(14).toList()) {
				boolean hidden = config.hiddenEffects.contains(id);
				option(PotionHud.name(id) + ": " + (hidden ? "\u00a7cHidden" : "\u00a7aShown"), () -> {
					if (!config.hiddenEffects.remove(id)) config.hiddenEffects.add(id);
				});
			}
		}
		add("Move / resize", 0, 184, 154, () -> minecraft.gui.setScreen(new HudEditScreen(config, this)));
		add("Done", 158, 184, 154, this::onClose);
	}

	private void flag(String name, boolean on, Runnable action) {
		option(name + ": " + (on ? "\u00a7aON" : "\u00a7cOFF"), action);
	}

	private void option(String label, Runnable action) {
		add(label, count % 2 * 158, 36 + count / 2 * 18, 154, action);
		count++;
	}

	private void stepper(String label, Runnable down, Runnable up) {
		int x = count % 2 * 158;
		int y = 36 + count / 2 * 18;
		add("-", x, y, 18, down);
		add(label, x + 19, y, 116, up);
		add("+", x + 136, y, 18, up);
		count++;
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), b -> {
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 17).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Armor, potions and inventory", left + W / 2, top + 2, 0xFFFFFFFF);
		if (page == 4 && config.seenEffects.isEmpty()) {
			g.centeredText(font, "Effects appear here once you've had them with the Potion HUD on.",
					left + W / 2, top + 60, 0xFFAAAAAA);
		}
	}
}
