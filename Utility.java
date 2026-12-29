package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;

/** Scroll locks, death coordinates, the low-durability warning, item totals and the ender chest peek. */
public final class Utility {
	private static boolean wasDead;

	private Utility() { }

	public static void register(Config config) {
		// Registered after zoom, so the wheel still zooms while the hotbar is locked.
		ClientHotbarScrollEvents.ALLOW.register((inventory, slot, next, x, y) -> !config.noHotbarScroll);
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			// The creative menu needs the wheel to move through its list.
			if (!(screen instanceof AbstractContainerScreen<?>) || screen instanceof CreativeModeInventoryScreen) return;
			ScreenMouseEvents.allowMouseScroll(screen).register((current, x, y, across, down) -> !config.noInvScroll);
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) {
				wasDead = false;
				return;
			}
			boolean dead = client.player.isDeadOrDying();
			if (dead && !wasDead && config.deathCoords) {
				BlockPos pos = client.player.blockPosition();
				String coords = pos.getX() + " " + pos.getY() + " " + pos.getZ();
				client.player.sendSystemMessage(Component.literal("[Toolbox] You died at " + coords + " (click to copy)")
						.withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(coords)).withUnderlined(true)));
			}
			wasDead = dead;
		});
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("layerblinker", "utility"), (g, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null || client.debugEntries.isOverlayVisible() || client.gui.screen() != null) return;
			if (config.duraWarn) durability(g, client);
			if (config.itemTotal) total(g, client);
			if (config.enderLook) peek(g, client);
		});
	}

	/** Names whichever worn or held item is closest to breaking, once it is at 10% or less. */
	private static void durability(GuiGraphicsExtractor g, Minecraft client) {
		List<ItemStack> worn = new ArrayList<>();
		worn.add(client.player.getMainHandItem());
		worn.add(client.player.getOffhandItem());
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			worn.add(client.player.getItemBySlot(slot));
		}
		ItemStack worst = null;
		int fewest = 101;
		for (ItemStack stack : worn) {
			if (stack.isEmpty() || !stack.isDamageableItem()) continue;
			int percent = (stack.getMaxDamage() - stack.getDamageValue()) * 100 / Math.max(1, stack.getMaxDamage());
			if (percent <= 10 && percent < fewest) {
				fewest = percent;
				worst = stack;
			}
		}
		if (worst == null) return;
		String text = "Low durability: " + worst.getHoverName().getString() + " (" + (worst.getMaxDamage() - worst.getDamageValue()) + " left)";
		g.centeredText(client.font, text, g.guiWidth() / 2, g.guiHeight() - 72, 0xFFFF5555);
	}

	/** How many of the held item you carry altogether, next to the hotbar. */
	private static void total(GuiGraphicsExtractor g, Minecraft client) {
		ItemStack held = client.player.getMainHandItem();
		if (held.isEmpty()) return;
		Inventory inventory = client.player.getInventory();
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (ItemStack.isSameItemSameComponents(stack, held)) total += stack.getCount();
		}
		if (total > held.getCount()) {
			g.text(client.font, "x" + total, g.guiWidth() / 2 + 120, g.guiHeight() - 14, 0xFFFFFFFF, true);
		}
	}

	/** Looking at a placed ender chest shows what was in yours last time. */
	private static void peek(GuiGraphicsExtractor g, Minecraft client) {
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		if (client.level == null || !client.level.getBlockState(hit.getBlockPos()).is(Blocks.ENDER_CHEST)) return;
		List<ItemStack> items = EnderMemory.items();
		if (items == null) return;
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() / 2f + 14, g.guiHeight() / 2f - 24);
		g.pose().scale(0.75f, 0.75f);
		g.text(client.font, "Ender Chest (last time opened)", 0, -10, 0xFFFFFFFF, true);
		Shulker.panel(g, client.font, items, 0, 0);
		g.pose().popMatrix();
	}
}
