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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
			if (config.duraWarn) durability(g, client, config);
			if (config.itemTotal) total(g, client, config);
			peek(g, client, config);
		});
	}

	/** Names whichever worn or held item is closest to breaking, once it is at 10% or less. */
	private static void durability(GuiGraphicsExtractor g, Minecraft client, Config config) {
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
		int[] box = Layout.box(config, Layout.DURABILITY, g.guiWidth(), g.guiHeight(), false);
		g.pose().pushMatrix();
		g.pose().translate(box[0] + box[2] / 2f, box[1]);
		g.pose().scale(Layout.scaleX(config, Layout.DURABILITY) / 100f, Layout.scaleY(config, Layout.DURABILITY) / 100f);
		g.centeredText(client.font, text, 0, 0, 0xFFFF5555);
		g.pose().popMatrix();
	}

	/** How many of the held item you carry altogether, next to the hotbar. */
	private static void total(GuiGraphicsExtractor g, Minecraft client, Config config) {
		ItemStack held = client.player.getMainHandItem();
		if (held.isEmpty()) return;
		Inventory inventory = client.player.getInventory();
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (ItemStack.isSameItemSameComponents(stack, held)) total += stack.getCount();
		}
		if (total > held.getCount()) {
			int[] box = Layout.box(config, Layout.TOTAL, g.guiWidth(), g.guiHeight(), false);
			g.pose().pushMatrix();
			g.pose().translate(box[0], box[1]);
			g.pose().scale(Layout.scaleX(config, Layout.TOTAL) / 100f, Layout.scaleY(config, Layout.TOTAL) / 100f);
			g.text(client.font, "x" + total, 0, 0, 0xFFFFFFFF, true);
			g.pose().popMatrix();
		}
	}

	/** Looking at a placed ender chest, or a player holding a shulker box, shows what is inside. */
	private static void peek(GuiGraphicsExtractor g, Minecraft client, Config config) {
		Player other = config.holderPeek ? lookedAt(client, config.peekRange) : null;
		if (other != null) {
			// Reads the contents stored on the item the server sent for their hand.
			ItemStack held = other.getMainHandItem();
			if (!Shulker.isContainer(held)) held = other.getOffhandItem();
			if (Shulker.isContainer(held)) {
				List<ItemStack> inside = Shulker.contents(held);
				String title = other.getName().getString() + ": " + held.getHoverName().getString();
				if (inside == null) {
					inside = java.util.Collections.nCopies(9, ItemStack.EMPTY);
					title += " (empty or hidden by server)";
				}
				panel(g, client, config, title, inside);
				return;
			}
		}
		if (!config.enderLook || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		if (client.level == null || !client.level.getBlockState(hit.getBlockPos()).is(Blocks.ENDER_CHEST)) return;
		List<ItemStack> items = EnderMemory.items();
		if (items != null) panel(g, client, config, "Ender Chest (last time opened)", items);
	}

	/** The nearest visible player under the crosshair, never through a wall. */
	private static Player lookedAt(Minecraft client, int range) {
		if (client.level == null) return null;
		Vec3 eye = client.player.getEyePosition();
		Vec3 end = eye.add(client.player.getViewVector(1f).scale(range));
		HitResult wall = client.player.pick(range, 1f, false);
		double nearest = wall.getType() == HitResult.Type.MISS ? range : eye.distanceTo(wall.getLocation());
		Player found = null;
		for (Player player : client.level.players()) {
			if (player == client.player || player.isInvisible() || player.isSpectator()) continue;
			Vec3 hit = player.getBoundingBox().inflate(0.15).clip(eye, end).orElse(null);
			if (hit != null && eye.distanceTo(hit) <= nearest) {
				nearest = eye.distanceTo(hit);
				found = player;
			}
		}
		return found;
	}

	private static void panel(GuiGraphicsExtractor g, Minecraft client, Config config, String title, List<ItemStack> items) {
		int[] box = Layout.box(config, Layout.PEEK, g.guiWidth(), g.guiHeight(), false);
		g.pose().pushMatrix();
		g.pose().translate(box[0], box[1]);
		g.pose().scale(Layout.scaleX(config, Layout.PEEK) / 100f, Layout.scaleY(config, Layout.PEEK) / 100f);
		g.text(client.font, title, 0, 0, 0xFFFFFFFF, true);
		Shulker.panel(g, client.font, items, 0, 10, config.backgrounds);
		g.pose().popMatrix();
	}
}
