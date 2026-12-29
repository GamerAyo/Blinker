package dev.layerblinker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

/** The 27 slots of your inventory, visible while you play. */
final class InventoryHud {
	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");

	private InventoryHud() { }

	static void register(Config config) {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("layerblinker", "inventory"), (g, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (!config.invHud || client.player == null || client.debugEntries.isOverlayVisible()
					|| client.gui.screen() instanceof HudEditScreen) return;
			int[] box = Layout.box(config, Layout.INVENTORY, g.guiWidth(), g.guiHeight(), false);
			g.pose().pushMatrix();
			g.pose().translate(box[0], box[1]);
			g.pose().scale(Layout.scaleX(config, Layout.INVENTORY) / 100f, Layout.scaleY(config, Layout.INVENTORY) / 100f);
			draw(g, config);
			g.pose().popMatrix();
		});
	}

	private static int cell(Config config) {
		return config.invMini ? 16 : 18;
	}

	/** {width, height} before scaling. */
	static int[] size(Config config) {
		int across = config.invVertical ? 3 : 9;
		int down = config.invVertical ? 9 : 3;
		return new int[] {across * cell(config) + 4, down * cell(config) + 4};
	}

	static void draw(GuiGraphicsExtractor g, Config config) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		int[] size = size(config);
		int alpha = config.invAlpha * 255 / 100;
		int cell = cell(config);
		boolean back = config.invBack && config.backgrounds;
		if (back) g.fill(0, 0, size[0], size[1], (alpha * 9 / 16) << 24);
		for (int i = 0; i < 27; i++) {
			// Upright, each row of the inventory becomes a column.
			int column = config.invVertical ? i / 9 : i % 9;
			int row = config.invVertical ? i % 9 : i / 9;
			int x = 2 + column * cell;
			int y = 2 + row * cell;
			if (back && !config.invMini && alpha > 8) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, x, y, 18, 18, alpha << 24 | 0xFFFFFF);
			}
			ItemStack stack = client.player.getInventory().getItem(9 + i);
			if (stack.isEmpty()) continue;
			int inset = config.invMini ? 0 : 1;
			g.item(stack, x + inset, y + inset);
			g.itemDecorations(client.font, stack, x + inset, y + inset);
		}
	}
}
