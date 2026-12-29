package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Worn armor, held items, arrows and free slots with their durability. Shown as one group that
 * moves together, or with every piece placed and sized on its own.
 */
final class ArmorHud {
	static final String[] PIECES = {"Helmet", "Chestplate", "Leggings", "Boots", "Main hand", "Off hand", "Arrows", "Free slots"};
	private static final String[] EMPTY = {"helmet", "chestplate", "leggings", "boots", "sword", "shield"};
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int[] ORDER = {0, 1, 2, 3, 4, 5, 7, 6};
	private static final int ARROWS = 6;
	private static final int FREE = 7;

	/** What one cell shows. A null stack is an empty-slot placeholder. */
	private record Entry(int piece, ItemStack stack, String count) { }

	private ArmorHud() { }

	static boolean enabled(Config config, int piece) {
		if (piece < 4) return config.armorWorn;
		if (piece == 4) return config.armorHeld;
		if (piece == 5) return config.armorOffhand;
		if (piece == ARROWS) return config.armorArrows;
		return config.armorFree;
	}

	static int cellWidth(Config config) {
		return Math.floorMod(config.armorText, Overlays.ARMOR_TEXT.length) < 3 ? 46 : 18;
	}

	/** Null when this piece has nothing to show right now. */
	private static Entry entry(Config config, int piece, boolean preview) {
		if (!enabled(config, piece)) return null;
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return null;
		if (piece == ARROWS) {
			boolean weapon = isBow(player.getMainHandItem()) || isBow(player.getOffhandItem());
			if (!weapon && !config.armorArrowsAlways && !preview) return null;
			int arrows = 0;
			Inventory inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack stack = inventory.getItem(i);
				if (stack.is(Items.ARROW) || stack.is(Items.TIPPED_ARROW) || stack.is(Items.SPECTRAL_ARROW)) arrows += stack.getCount();
			}
			return new Entry(piece, new ItemStack(Items.ARROW), Integer.toString(arrows));
		}
		if (piece == FREE) {
			int free = 0;
			for (int i = 0; i < 36; i++) {
				if (player.getInventory().getItem(i).isEmpty()) free++;
			}
			return new Entry(piece, new ItemStack(Items.BUNDLE), Integer.toString(free));
		}
		ItemStack stack = piece < 4 ? player.getItemBySlot(WORN[piece])
				: piece == 4 ? player.getMainHandItem() : player.getOffhandItem();
		if (stack.isEmpty()) return config.armorEmpty || preview ? new Entry(piece, null, null) : null;
		// "Hide above": gear in better shape than this stays off screen.
		if (!preview && config.armorHideAbove < 100 && stack.isDamageableItem()
				&& percent(stack) > config.armorHideAbove) return null;
		String count = null;
		if (config.armorCount && !stack.isDamageableItem()) {
			int total = 0;
			Inventory inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				if (ItemStack.isSameItemSameComponents(inventory.getItem(i), stack)) total += inventory.getItem(i).getCount();
			}
			count = Integer.toString(total);
		}
		return new Entry(piece, stack, count);
	}

	private static boolean isBow(ItemStack stack) {
		return stack.is(Items.BOW) || stack.is(Items.CROSSBOW);
	}

	private static int percent(ItemStack stack) {
		return (stack.getMaxDamage() - stack.getDamageValue()) * 100 / Math.max(1, stack.getMaxDamage());
	}

	private static List<Entry> group(Config config, boolean preview) {
		List<Entry> entries = new ArrayList<>();
		for (int piece : ORDER) {
			Entry entry = entry(config, piece, preview);
			if (entry != null) entries.add(entry);
		}
		if (config.armorReverse) java.util.Collections.reverse(entries);
		return entries;
	}

	/** Armor goes in the right column, everything else in the left, top to bottom. */
	private static boolean right(Entry entry) {
		return entry.piece() < 4;
	}

	/** {width, height} of the whole group, before scaling. */
	static int[] groupSize(Config config, boolean preview) {
		List<Entry> entries = group(config, preview);
		int cell = cellWidth(config);
		int gap = config.armorGap;
		if (config.armorColumns) {
			int armor = (int) entries.stream().filter(ArmorHud::right).count();
			int rows = Math.max(1, Math.max(armor, entries.size() - armor));
			return new int[] {cell * 2 + gap, 18 * rows + gap * (rows - 1)};
		}
		int count = Math.max(1, entries.size());
		return config.armorVertical ? new int[] {cell, 18 * count + gap * (count - 1)}
				: new int[] {cell * count + gap * (count - 1), 18};
	}

	static void drawGroup(GuiGraphicsExtractor g, Config config, boolean preview) {
		List<Entry> entries = group(config, preview);
		int cell = cellWidth(config);
		int gap = config.armorGap;
		int leftRow = 0;
		int rightRow = 0;
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			int x;
			int y;
			if (config.armorColumns) {
				x = right(entry) ? cell + gap : 0;
				y = (right(entry) ? rightRow++ : leftRow++) * (18 + gap);
			} else {
				x = config.armorVertical ? 0 : i * (cell + gap);
				y = config.armorVertical ? i * (18 + gap) : 0;
			}
			cell(g, config, entry, x, y);
		}
	}

	static void drawPiece(GuiGraphicsExtractor g, Config config, int piece, boolean preview) {
		Entry entry = entry(config, piece, preview);
		if (entry != null) cell(g, config, entry, 0, 0);
	}

	/** Numbers on the left sit right up against their icon. */
	private static int beside(int x, int icon, boolean textFirst, String text) {
		return textFirst ? icon - 3 - Minecraft.getInstance().font.width(text) : x + 20;
	}

	private static void cell(GuiGraphicsExtractor g, Config config, Entry entry, int x, int y) {
		Minecraft client = Minecraft.getInstance();
		int width = cellWidth(config);
		int style = Math.floorMod(config.armorText, Overlays.ARMOR_TEXT.length);
		if (config.armorBack && config.backgrounds) g.fill(x, y, x + width, y + 18, 0x90000000);
		boolean textFirst = config.armorTextLeft && width > 18;
		int icon = textFirst ? x + width - 17 : x + 1;
		if (entry.stack() == null) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED,
					Identifier.withDefaultNamespace("container/slot/" + EMPTY[entry.piece()]), icon, y + 1, 16, 16);
			return;
		}
		ItemStack stack = entry.stack();
		g.item(stack, icon, y + 1);
		if (entry.count() != null) {
			if (width > 18) g.text(client.font, entry.count(), beside(x, icon, textFirst, entry.count()), y + 5, 0xFFFFFFFF, true);
			else g.text(client.font, entry.count(), icon + 17 - client.font.width(entry.count()), y + 9, 0xFFFFFFFF, true);
			return;
		}
		if (!stack.isDamageableItem()) {
			if (stack.getCount() > 1) g.itemDecorations(client.font, stack, icon, y + 1);
			return;
		}
		int percent = percent(stack);
		int tint = !config.armorColor ? 0xFFFFFFFF : percent > 50 ? 0xFF4CFF4C : percent > 20 ? 0xFFFFE14A : 0xFFFF4A4A;
		if (config.armorBars) {
			g.fill(icon + 1, y + 15, icon + 15, y + 17, 0xFF000000);
			g.fill(icon + 1, y + 15, icon + 1 + 14 * percent / 100, y + 16, tint);
		}
		if (style == 3) return;
		String text = style == 0 ? Integer.toString(stack.getMaxDamage() - stack.getDamageValue())
				: style == 1 ? percent + "%" : Integer.toString(stack.getDamageValue());
		g.text(client.font, text, width > 18 ? beside(x, icon, textFirst, text) : x, y + 5, tint, true);
	}
}
