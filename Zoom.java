package dev.layerblinker;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;

/** Hold (or toggle) a key to zoom; scroll to change how far. */
public final class Zoom {
	private static KeyMapping key;
	private static boolean toggled;
	private static boolean wasActive;
	private static double level = 4;
	private static double current = 1;
	private static long last;

	private Zoom() { }

	public static void register(Config config, KeyMapping zoomKey) {
		key = zoomKey;
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) {
				if (config.zoomToggle) toggled = !toggled;
			}
			if (!config.zoom || !config.zoomToggle || client.player == null) toggled = false;
		});
		// While zoomed, the wheel changes the zoom instead of your hotbar slot.
		ClientHotbarScrollEvents.ALLOW.register((inventory, slot, next, x, y) -> {
			if (!active(config) || !config.zoomScroll || y == 0) return true;
			level = Math.max(1.5, Math.min(30, level * (y > 0 ? 1.2 : 1 / 1.2)));
			return false;
		});
	}

	private static boolean active(Config config) {
		return config.zoom && key != null && Minecraft.getInstance().gui.screen() == null
				&& (config.zoomToggle ? toggled : key.isDown());
	}

	/** How many times to magnify right now. Called every frame. */
	public static double factor() {
		Config config = Config.current;
		if (config == null) return 1;
		boolean active = active(config);
		if (active && !wasActive) level = config.zoomLevel;
		wasActive = active;
		double target = active ? level : 1;
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - last) / 1e9);
		last = now;
		current = config.zoomSmooth ? current + (target - current) * Math.min(1, seconds * 14) : target;
		if (Math.abs(current - target) < 0.005) current = target;
		return current;
	}

	/** Mouse speed multiplier, so aiming stays steady when zoomed in. */
	public static double mouseScale() {
		Config config = Config.current;
		return config != null && config.zoomSlow && current > 1 ? 1 / current : 1;
	}
}
