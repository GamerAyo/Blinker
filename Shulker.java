package dev.layerblinker;

import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;

/** Hover a shulker box to see its 27 slots. */
public final class Shulker {
	public record Preview(List<ItemStack> items) implements TooltipComponent { }

	private Shulker() { }

	public static void register() {
		ClientTooltipComponentCallback.EVENT.register(data ->
				data instanceof Preview preview ? new Grid(preview.items()) : null);
	}

	/** Null when this isn't a shulker box with something in it. */
	public static Preview preview(ItemStack stack) {
		if (Config.current == null || !Config.current.shulker) return null;
		if (!(stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock)) return null;
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null) return null;
		NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		contents.copyInto(items);
		return items.stream().allMatch(ItemStack::isEmpty) ? null : new Preview(items);
	}

	private record Grid(List<ItemStack> items) implements ClientTooltipComponent {
		@Override
		public int getWidth(Font font) {
			return 9 * 18 + 2;
		}

		@Override
		public int getHeight(Font font) {
			return 3 * 18 + 4;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			g.fill(x, y, x + 9 * 18 + 2, y + 3 * 18 + 2, 0xFF101010);
			for (int i = 0; i < items.size(); i++) {
				int sx = x + 1 + i % 9 * 18;
				int sy = y + 1 + i / 9 * 18;
				g.fill(sx, sy, sx + 17, sy + 17, 0xFF3A3A46);
				ItemStack stack = items.get(i);
				if (stack.isEmpty()) continue;
				g.item(stack, sx, sy);
				g.itemDecorations(font, stack, sx, sy);
			}
		}
	}
}
