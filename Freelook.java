package dev.layerblinker;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Look around with the camera while your character keeps facing the same way. */
public final class Freelook {
	private static boolean active;
	private static boolean toggled;
	/** True once the camera is really following us, so the mouse is never taken without it. */
	private static boolean hooked;
	private static float yaw;
	private static float pitch;
	private static CameraType before;

	private Freelook() { }

	public static void register(Config config, KeyMapping key) {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) {
				if (config.freelookToggle) toggled = !toggled;
			}
			if (!config.freelook || !config.freelookToggle || client.player == null) toggled = false;
			boolean want = config.freelook && client.player != null && client.gui.screen() == null
					&& (config.freelookToggle ? toggled : key.isDown());
			if (want && !active) {
				yaw = client.player.getYRot();
				pitch = client.player.getXRot();
				before = client.options.getCameraType();
				client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				active = true;
			} else if (!want && active) {
				active = false;
				hooked = false;
				client.options.setCameraType(before);
			}
		});
	}

	public static float yaw(float normal) {
		if (!active) return normal;
		hooked = true;
		return yaw;
	}

	public static float pitch(float normal) {
		return active ? pitch : normal;
	}

	/** True if the mouse movement was used for the camera instead of turning you. */
	public static boolean turn(double x, double y) {
		if (!active || !hooked || Minecraft.getInstance().gui.screen() != null) return false;
		yaw += (float) x * 0.15f;
		pitch = Math.max(-90, Math.min(90, pitch + (float) y * 0.15f));
		return true;
	}
}
