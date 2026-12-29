package dev.layerblinker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;

/** "+3 Dirt" when you pick something up, "-1 Dirt" when you drop it. Both lists can be moved. */
public final class Notifier {
	private static final int LINES = 5;
	private static final int ROW = 13;
	private static final int WIDTH = 120;

	private static final class Line {
		final String name;
		final ItemStack icon;
		int count;
		long until;

		Line(String name, ItemStack icon) {
			this.name = name;
			this.icon = icon;
		}
	}

	private static final List<Line> PICKED = new ArrayList<>();
	private static final List<Line> DROPPED = new ArrayList<>();

	private static Object lastPlayer;
	private static Object lastMenu;
	private static Map<String, Integer> before = new HashMap<>();
	private static ItemStack carriedBefore = ItemStack.EMPTY;
	private static int settle;
	private static int dropWindow;

	private Notifier() { }

	public static void register(Config config) {
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client, config));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
				if (client.options.keyDrop.matches(event)) dropWindow = 10;
				return true;
			});
		});
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("layerblinker", "pickups"), (g, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null || client.debugEntries.isOverlayVisible()
					|| client.gui.screen() instanceof HudEditScreen) return;
			// Checked every frame, so even a very quick tap of the drop key is noticed.
			if (client.options.keyDrop.isDown()) dropWindow = 10;
			if (config.pickups) draw(g, config, false, PICKED);
			if (config.drops) draw(g, config, true, DROPPED);
		});
	}

	private static void tick(Minecraft client, Config config) {
		if (client.player == null || (!config.pickups && !config.drops)) {
			lastPlayer = null;
			return;
		}
		boolean inMenu = client.gui.screen() instanceof AbstractContainerScreen<?> || client.gui.screen() instanceof ChestView;
		AbstractContainerMenu menu = client.player.containerMenu;
		Object view = inMenu ? menu : null;
		ItemStack carried = menu.getCarried();

		Map<String, Integer> now = new HashMap<>();
		Map<String, ItemStack> icons = new HashMap<>();
		if (inMenu) {
			// Everything in the open menu, so moving things between slots or into a chest changes nothing.
			for (Slot slot : menu.slots) count(now, icons, slot.getItem());
		} else {
			Inventory inventory = client.player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) count(now, icons, inventory.getItem(i));
		}
		count(now, icons, carried);

		if (lastPlayer != client.player) {
			// Joined or respawned: give the server a moment to fill the inventory.
			lastPlayer = client.player;
			settle = 40;
		} else if (lastMenu != view) {
			settle = Math.max(settle, 6);
		}

		if (settle > 0) {
			settle--;
		} else if (inMenu) {
			// Thrown out of the menu: from the cursor, or with the drop key over a slot.
			if (!carriedBefore.isEmpty()) {
				String key = carriedBefore.getHoverName().getString();
				int held = carried.isEmpty() || !carried.getHoverName().getString().equals(key) ? 0 : carried.getCount();
				int gone = Math.min(carriedBefore.getCount() - held, before.getOrDefault(key, 0) - now.getOrDefault(key, 0));
				if (gone > 0) add(DROPPED, key, carriedBefore, gone);
			} else if (dropWindow > 0) {
				losses(now);
			}
		} else {
			for (Map.Entry<String, Integer> entry : now.entrySet()) {
				int more = entry.getValue() - before.getOrDefault(entry.getKey(), 0);
				if (more > 0) add(PICKED, entry.getKey(), icons.get(entry.getKey()), more);
			}
			if (dropWindow > 0) losses(now);
		}

		if (dropWindow > 0) dropWindow--;
		before = now;
		beforeIcons = icons;
		lastMenu = view;
		carriedBefore = carried.copy();
		long time = System.currentTimeMillis();
		PICKED.removeIf(line -> line.until < time);
		DROPPED.removeIf(line -> line.until < time);
	}

	private static Map<String, ItemStack> beforeIcons = new HashMap<>();

	private static void losses(Map<String, Integer> now) {
		for (Map.Entry<String, Integer> entry : before.entrySet()) {
			int fewer = entry.getValue() - now.getOrDefault(entry.getKey(), 0);
			ItemStack icon = beforeIcons.get(entry.getKey());
			if (fewer > 0 && icon != null) add(DROPPED, entry.getKey(), icon, fewer);
		}
	}

	private static void count(Map<String, Integer> totals, Map<String, ItemStack> icons, ItemStack stack) {
		if (stack.isEmpty()) return;
		String name = stack.getHoverName().getString();
		totals.merge(name, stack.getCount(), Integer::sum);
		icons.putIfAbsent(name, stack.copy());
	}

	private static void add(List<Line> lines, String name, ItemStack icon, int count) {
		Line line = null;
		for (Line old : lines) {
			if (old.name.equals(name)) line = old;
		}
		if (line == null) line = new Line(name, icon);
		else lines.remove(line);
		line.count += count;
		line.until = System.currentTimeMillis() + Config.current.noteSeconds * 1000L;
		lines.add(line); // newest at the bottom
		while (lines.size() > LINES) lines.remove(0);
	}

	/** {x, y, width, height}, for drawing and for dragging in the editor. */
	static int[] box(Config config, boolean drop, int screenW, int screenH) {
		int id = drop ? Layout.DROP : Layout.PICK;
		int w = Math.round(WIDTH * Layout.scaleX(config, id) / 100f);
		int h = Math.round(LINES * ROW * Layout.scaleY(config, id) / 100f);
		int px = drop ? config.dropX : config.pickX;
		int py = drop ? config.dropY : config.pickY;
		return new int[] {px * Math.max(0, screenW - w) / 1000, py * Math.max(0, screenH - h) / 1000, w, h};
	}

	/** An example line for the editor. */
	static void drawSample(GuiGraphicsExtractor g, Config config, boolean drop) {
		int[] box = box(config, drop, g.guiWidth(), g.guiHeight());
		int id = drop ? Layout.DROP : Layout.PICK;
		g.pose().pushMatrix();
		g.pose().translate(box[0], box[1]);
		g.pose().scale(Layout.scaleX(config, id) / 100f, Layout.scaleY(config, id) / 100f);
		g.text(Minecraft.getInstance().font, drop ? "-64 Diamond" : "+64 Diamond", 3, 3, drop ? 0xFFFF5555 : 0xFF55FF55, true);
		g.pose().popMatrix();
	}

	private static void draw(GuiGraphicsExtractor g, Config config, boolean drop, List<Line> lines) {
		if (lines.isEmpty()) return;
		Minecraft client = Minecraft.getInstance();
		int[] box = box(config, drop, g.guiWidth(), g.guiHeight());
		int id = drop ? Layout.DROP : Layout.PICK;
		boolean right = box[0] + box[2] / 2 > g.guiWidth() / 2;
		long time = System.currentTimeMillis();
		g.pose().pushMatrix();
		g.pose().translate(box[0], box[1]);
		g.pose().scale(Layout.scaleX(config, id) / 100f, Layout.scaleY(config, id) / 100f);
		int y = 0;
		for (Line line : lines) {
			String text = (drop ? "-" : "+") + line.count + " " + line.name;
			int w = client.font.width(text) + 16;
			int x = right ? WIDTH - w : 0;
			// Fades out over the last half second.
			int alpha = (int) Math.max(16, Math.min(255, (line.until - time) / 2));
			if (config.textBack && config.backgrounds) g.fill(x - 2, y, x + w + 2, y + ROW - 1, (alpha * 9 / 16) << 24);
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(0.75f, 0.75f);
			g.item(line.icon, 0, 0);
			g.pose().popMatrix();
			g.text(client.font, text, x + 15, y + 2, alpha << 24 | (drop ? 0xFF5555 : 0x55FF55), true);
			y += ROW;
		}
		g.pose().popMatrix();
	}
}
