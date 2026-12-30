package dev.layerblinker;

import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.saveddata.maps.MapId;

import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;

/** Hover a shulker box or ender chest to see inside, drawn with the normal inventory slots. */
public final class Shulker {
	public record Preview(String title, List<ItemStack> items) implements TooltipComponent { }

	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");

	/** The last preview a tooltip asked for, so Ctrl knows what you are hovering. */
	private static Preview hovered;
	private static long hoveredAt;

	private Shulker() { }

	public static void register() {
		ClientTooltipComponentCallback.EVENT.register(data ->
				data instanceof Preview preview ? new Grid(preview) : null);
	}

	/** Null when this isn't a container with something to show. */
	public static Preview preview(ItemStack stack) {
		if (Config.current == null) return null;
		Preview preview = null;
		if (Config.current.shulker && isShulker(stack)) {
			List<ItemStack> items = contents(stack);
			if (items != null) preview = new Preview(stack.getHoverName().getString(), items);
		} else if (Config.current.enderPreview && stack.is(Items.ENDER_CHEST)) {
			List<ItemStack> items = EnderMemory.items();
			if (items != null) preview = new Preview("Ender Chest (last time opened)", items);
		}
		if (preview != null) {
			hovered = preview;
			hoveredAt = System.currentTimeMillis();
		}
		return preview;
	}

	/** What was hovered a moment ago, or null. */
	static Preview hovered() {
		return System.currentTimeMillis() - hoveredAt < 150 ? hovered : null;
	}

	static void forgetHovered() {
		hovered = null;
	}

	/** A shulker box or a bundle: something whose contents can be listed. */
	static boolean isContainer(ItemStack stack) {
		return isShulker(stack) || stack.get(DataComponents.BUNDLE_CONTENTS) != null;
	}

	static boolean isShulker(ItemStack stack) {
		return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock;
	}

	/** The 27 slots of a shulker box item, or null when it's empty. */
	static List<ItemStack> contents(ItemStack stack) {
		var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null) {
			List<ItemStack> inside = bundle.items().stream().map(template -> template.create()).toList();
			return inside.isEmpty() ? null : inside;
		}
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null) return null;
		NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		contents.copyInto(items);
		return items.stream().allMatch(ItemStack::isEmpty) ? null : items;
	}

	static int rows(List<ItemStack> items) {
		return Math.max(1, (items.size() + 8) / 9);
	}

	/** An inventory-style panel with real slot textures. Takes up 9*18+8 by rows*18+8. */
	static void panel(GuiGraphicsExtractor g, Font font, List<ItemStack> items, int x, int y) {
		panel(g, font, items, x, y, true);
	}

	/** Without the background only the items are drawn. */
	static void panel(GuiGraphicsExtractor g, Font font, List<ItemStack> items, int x, int y, boolean back) {
		int w = 9 * 18 + 8;
		int h = rows(items) * 18 + 8;
		if (back) {
			g.fill(x, y, x + w, y + h, 0xFF000000);
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
			g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
			g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
		}
		for (int i = 0; i < rows(items) * 9; i++) {
			int sx = x + 4 + i % 9 * 18;
			int sy = y + 4 + i / 9 * 18;
			if (back) g.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, sx, sy, 18, 18);
			if (i >= items.size() || items.get(i).isEmpty()) continue;
			g.item(items.get(i), sx + 1, sy + 1);
			g.itemDecorations(font, items.get(i), sx + 1, sy + 1);
		}
	}

	private record Grid(Preview preview) implements ClientTooltipComponent {
		private static final int BIG = 40;

		/** The first eight different maps inside, shown larger under the grid. */
		private List<MapId> maps() {
			if (Config.current == null || !Config.current.maps) return List.of();
			return preview.items().stream().filter(stack -> Maps.preview(stack) != null)
					.map(stack -> stack.get(DataComponents.MAP_ID)).distinct().limit(8).toList();
		}

		private boolean hint() {
			return Config.current != null && Config.current.ctrlPreview;
		}

		private static float scale() {
			return Config.current == null ? 1 : Config.current.previewScale / 100f;
		}

		@Override
		public int getWidth(Font font) {
			return Math.round((9 * 18 + 8) * scale());
		}

		@Override
		public int getHeight(Font font) {
			return Math.round((rows(preview.items()) * 18 + 10 + (maps().size() + 3) / 4 * (BIG + 1) + (hint() ? 10 : 0)) * scale());
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(scale(), scale());
			draw(font, 0, 0, g);
			g.pose().popMatrix();
		}

		private void draw(Font font, int x, int y, GuiGraphicsExtractor g) {
			panel(g, font, preview.items(), x, y);
			int under = y + rows(preview.items()) * 18 + 10;
			List<MapId> maps = maps();
			for (int i = 0; i < maps.size(); i++) {
				int mx = x + 1 + i % 4 * (BIG + 1);
				int my = under + i / 4 * (BIG + 1);
				g.fill(mx - 1, my - 1, mx + BIG + 1, my + BIG + 1, 0xFF101010);
				Maps.draw(g, maps.get(i), mx, my, BIG);
			}
			if (hint()) g.text(font, "Tap Ctrl to look inside", x, under + (maps.size() + 3) / 4 * (BIG + 1), 0xFFAAAAAA, true);
		}
	}
}
