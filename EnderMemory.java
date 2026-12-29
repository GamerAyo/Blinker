package dev.layerblinker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The game only knows what is in your ender chest while it is open, so this remembers what you saw
 * the last time. On servers it is saved per server address; in singleplayer it lasts until you leave.
 */
public final class EnderMemory {
	private static List<ItemStack> items;
	private static boolean loaded;
	private static int openTicks;

	private EnderMemory() { }

	public static void register() {
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> forget());
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(EnderMemory::forget));
		ClientTickEvents.END_CLIENT_TICK.register(EnderMemory::watch);
	}

	private static void forget() {
		items = null;
		loaded = false;
		openTicks = 0;
	}

	/** Null when this ender chest hasn't been opened yet, or has nothing in it. */
	static List<ItemStack> items() {
		if (!loaded) load(Minecraft.getInstance());
		return items == null || items.stream().allMatch(ItemStack::isEmpty) ? null : items;
	}

	private static void watch(Minecraft client) {
		if (client.player != null && client.gui.screen() instanceof AbstractContainerScreen<?> screen && isEnderChest(screen)) {
			// The contents arrive just after the screen opens, so wait a few ticks.
			if (++openTicks < 5) return;
			List<Slot> slots = screen.getMenu().slots;
			List<ItemStack> now = new ArrayList<>();
			for (int i = 0; i < slots.size() - 36; i++) now.add(slots.get(i).getItem().copy());
			items = now;
			loaded = true;
		} else {
			if (openTicks >= 5 && client.player != null) save(client);
			openTicks = 0;
		}
	}

	private static boolean isEnderChest(AbstractContainerScreen<?> screen) {
		int size = screen.getMenu().slots.size() - 36;
		if (size < 9 || size > 54 || size % 9 != 0) return false;
		String title = screen.getTitle().getString();
		return title.equals(Component.translatable("container.enderchest").getString())
				|| title.toLowerCase(java.util.Locale.ROOT).contains("ender chest");
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("layerblinker-enderchest.json");
	}

	private static JsonObject file() {
		try {
			if (Files.exists(path())) return JsonParser.parseString(Files.readString(path())).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			System.err.println("[Toolbox] Could not read the ender chest memory: " + e);
		}
		return new JsonObject();
	}

	private static String server(Minecraft client) {
		return client.getCurrentServer() == null ? null : client.getCurrentServer().ip;
	}

	private static void load(Minecraft client) {
		String server = server(client);
		if (client.player == null || server == null) return;
		loaded = true;
		try {
			JsonArray saved = file().getAsJsonArray(server);
			if (saved == null) return;
			DynamicOps<JsonElement> ops = client.player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
			List<ItemStack> read = new ArrayList<>();
			for (JsonElement element : saved) {
				read.add(element.isJsonNull() ? ItemStack.EMPTY
						: ItemStack.OPTIONAL_CODEC.parse(ops, element).result().orElse(ItemStack.EMPTY));
			}
			items = read;
		} catch (RuntimeException e) {
			System.err.println("[Toolbox] Could not read the ender chest memory: " + e);
		}
	}

	private static void save(Minecraft client) {
		String server = server(client);
		if (server == null || items == null) return;
		try {
			DynamicOps<JsonElement> ops = client.player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
			JsonArray out = new JsonArray();
			for (ItemStack stack : items) {
				out.add(stack.isEmpty() ? JsonNull.INSTANCE
						: ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).result().orElse(JsonNull.INSTANCE));
			}
			JsonObject all = file();
			all.add(server, out);
			Files.writeString(path(), new Gson().toJson(all));
		} catch (IOException | RuntimeException e) {
			System.err.println("[Toolbox] Could not save the ender chest memory: " + e);
		}
	}
}
