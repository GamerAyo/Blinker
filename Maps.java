package dev.layerblinker;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ExtractItemDecorationsCallback;

/** Filled maps drawn in their slot, and enlarged when hovered. */
public final class Maps {
	/** What an item's tooltip carries; turned into the picture below. */
	public record Preview(MapId id) implements TooltipComponent { }

	/** Maps seen since joining. Servers don't send the picture for a map that is packed in a shulker box. */
	private static final Map<MapId, MapItemSavedData> SEEN = new HashMap<>();

	private Maps() { }

	public static void register() {
		// Note down every map you carry, so it still shows once you pack it away.
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) return;
			Inventory inventory = client.player.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack stack = inventory.getItem(i);
				if (!stack.is(Items.FILLED_MAP)) continue;
				MapId id = stack.get(DataComponents.MAP_ID);
				if (id != null) data(id);
			}
		});
		// Map numbers belong to one server.
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(SEEN::clear));
		ExtractItemDecorationsCallback.EVENT.register((graphics, font, stack, x, y) -> {
			if (!enabled() || !stack.is(Items.FILLED_MAP)) return;
			if (draw(graphics, stack.get(DataComponents.MAP_ID), x, y, 16) && stack.getCount() > 1) {
				String count = Integer.toString(stack.getCount());
				graphics.text(font, count, x + 17 - font.width(count), y + 9, 0xFFFFFFFF, true);
			}
		});
		ClientTooltipComponentCallback.EVENT.register(data ->
				data instanceof Preview preview ? new Picture(preview.id()) : null);
	}

	private static boolean enabled() {
		return Config.current != null && Config.current.maps;
	}

	/** Null when this item has no map to show. */
	public static Preview preview(ItemStack stack) {
		if (!enabled() || !stack.is(Items.FILLED_MAP)) return null;
		MapId id = stack.get(DataComponents.MAP_ID);
		return id == null || data(id) == null ? null : new Preview(id);
	}

	private static MapItemSavedData data(MapId id) {
		Minecraft client = Minecraft.getInstance();
		MapItemSavedData data = client.level == null ? null : client.level.getMapData(id);
		if (data == null) return SEEN.get(id);
		SEEN.put(id, data);
		return data;
	}

	/** False if the server hasn't sent this map yet, so the normal icon stays. */
	static boolean draw(GuiGraphicsExtractor g, MapId id, int x, int y, int size) {
		if (id == null) return false;
		MapItemSavedData data = data(id);
		if (data == null) return false;
		MapRenderState state = new MapRenderState();
		Minecraft.getInstance().getMapRenderer().extractRenderState(id, data, state);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 128f, size / 128f);
		g.map(state);
		g.pose().popMatrix();
		return true;
	}

	private record Picture(MapId id) implements ClientTooltipComponent {
		private static int size() {
			int room = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 60;
			return Math.max(64, Math.min(Config.current == null ? 128 : Config.current.mapSize, room));
		}

		@Override
		public int getWidth(Font font) {
			return size() + 4;
		}

		@Override
		public int getHeight(Font font) {
			return size() + 4;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			int size = size();
			g.fill(x, y, x + size + 4, y + size + 4, 0xFF101010);
			draw(g, id, x + 2, y + 2, size);
		}
	}
}
