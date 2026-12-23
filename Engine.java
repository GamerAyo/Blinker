package dev.layerblinker;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Owns layer visibility: manual toggles, per-layer blink timers and the step animation. */
public final class Engine {
	public static final PlayerModelPart[] PARTS = {
		PlayerModelPart.HAT, PlayerModelPart.JACKET,
		PlayerModelPart.LEFT_SLEEVE, PlayerModelPart.RIGHT_SLEEVE,
		PlayerModelPart.LEFT_PANTS_LEG, PlayerModelPart.RIGHT_PANTS_LEG,
		PlayerModelPart.CAPE
	};
	public static final String[] NAMES = {
		"Hat", "Jacket", "Left Sleeve", "Right Sleeve", "Left Pants", "Right Pants", "Cape"
	};
	/** Step target meaning every layer at once. */
	public static final int ALL = PARTS.length;
	/** Blink speeds in ms; 0 is off. Nothing under 100 ms, to avoid flooding the server. */
	public static final int[] SPEEDS = {0, 100, 150, 200, 250, 300, 400, 500, 750, 1000, 1500, 2000, 3000, 5000};

	private final Config config;
	private final boolean[] manual = new boolean[PARTS.length];
	private final boolean[] flipped = new boolean[PARTS.length];
	private final long[] nextFlip = new long[PARTS.length];
	private final Boolean[] animated = new Boolean[PARTS.length];

	private boolean active;
	private boolean playing;
	private int stepIndex;
	private long nextStep;
	private String status = "Ready";
	private boolean statusHiding;

	public Engine(Config config) {
		this.config = config;
	}

	public static String partName(int part) {
		return part == ALL ? "All" : NAMES[part];
	}

	public boolean isPlaying() {
		return playing;
	}

	public String status() {
		return status;
	}

	public boolean statusHiding() {
		return statusHiding;
	}

	public boolean isShown(Minecraft client, int part) {
		return client.options.isModelPartEnabled(PARTS[part]);
	}

	public int shownCount(Minecraft client) {
		int count = 0;
		for (int i = 0; i < PARTS.length; i++) {
			if (isShown(client, i)) count++;
		}
		return count;
	}

	public void setManual(Minecraft client, int part, boolean shown) {
		sync(client);
		manual[part] = shown;
		flipped[part] = false;
		animated[part] = null;
		setStatus(part, shown);
		apply(client);
		client.options.save();
	}

	public void setAll(Minecraft client, boolean shown) {
		stopAll(client);
		sync(client);
		Arrays.fill(manual, shown);
		setStatus(ALL, shown);
		apply(client);
		client.options.save();
	}

	public void changeSpeed(Minecraft client, int part, int direction) {
		sync(client);
		int index = 0;
		for (int i = 0; i < SPEEDS.length; i++) {
			if (SPEEDS[i] <= config.intervals[part]) index = i;
		}
		index = Math.max(0, Math.min(SPEEDS.length - 1, index + direction));
		config.intervals[part] = SPEEDS[index];
		flipped[part] = false;
		nextFlip[part] = now();
		config.save();
		refresh(client);
	}

	public void stopTimers(Minecraft client) {
		Arrays.fill(config.intervals, 0);
		Arrays.fill(flipped, false);
		config.save();
		refresh(client);
	}

	public void togglePlay(Minecraft client) {
		if (playing) {
			stopAnimation(client);
		} else if (!config.steps.isEmpty()) {
			sync(client);
			playing = true;
			stepIndex = 0;
			nextStep = now();
		}
	}

	public void stopAnimation(Minecraft client) {
		playing = false;
		Arrays.fill(animated, null);
		refresh(client);
	}

	/** Stops everything and puts the layers back how the player left them. Saved timer speeds are kept. */
	public void halt(Minecraft client) {
		playing = false;
		Arrays.fill(animated, null);
		Arrays.fill(flipped, false);
		if (active) {
			active = false;
			write(client, manual);
			client.options.save();
		}
	}

	private void stopAll(Minecraft client) {
		stopAnimation(client);
		stopTimers(client);
	}

	public void tick(Minecraft client) {
		if (client.player == null) return;
		if (!playing && !hasTimers()) return;
		sync(client);
		long now = now();

		for (int i = 0; i < PARTS.length; i++) {
			int interval = config.intervals[i];
			if (interval > 0 && now >= nextFlip[i]) {
				flipped[i] = !flipped[i];
				// Keep a steady beat, but don't try to catch up after a lag spike.
				nextFlip[i] = Math.max(nextFlip[i] + interval, now + interval / 2);
				setStatus(i, flipped[i] != manual[i]);
			}
		}

		if (playing && now >= nextStep) {
			if (stepIndex >= config.steps.size()) {
				if (config.loop && !config.steps.isEmpty()) {
					stepIndex = 0;
				} else {
					stopAnimation(client);
					return;
				}
			}
			Config.Step step = config.steps.get(stepIndex++);
			for (int i = 0; i < PARTS.length; i++) {
				if (step.part == ALL || step.part == i) animated[i] = step.show;
			}
			setStatus(step.part, step.show);
			nextStep = now + Math.max(100, step.ms);
		}

		apply(client);
	}

	private boolean hasTimers() {
		for (int interval : config.intervals) {
			if (interval > 0) return true;
		}
		return false;
	}

	/** While nothing is running, the game's own settings are the truth. */
	private void sync(Minecraft client) {
		if (active) return;
		for (int i = 0; i < PARTS.length; i++) {
			manual[i] = isShown(client, i);
		}
		active = playing || hasTimers();
	}

	private void refresh(Minecraft client) {
		if (playing || hasTimers()) {
			sync(client);
			active = true;
			apply(client);
		} else {
			halt(client);
		}
	}

	private void apply(Minecraft client) {
		boolean[] wanted = new boolean[PARTS.length];
		for (int i = 0; i < PARTS.length; i++) {
			if (animated[i] != null) {
				wanted[i] = animated[i];
			} else {
				wanted[i] = config.intervals[i] > 0 && flipped[i] ? !manual[i] : manual[i];
			}
		}
		active = playing || hasTimers();
		write(client, wanted);
	}

	/** Sends at most one settings packet, however many layers changed. */
	private void write(Minecraft client, boolean[] shown) {
		boolean changed = false;
		for (int i = 0; i < PARTS.length; i++) {
			if (isShown(client, i) != shown[i]) {
				client.options.setModelPart(PARTS[i], shown[i]);
				changed = true;
			}
		}
		if (changed) client.options.broadcastOptions();
	}

	private void setStatus(int part, boolean shown) {
		statusHiding = !shown;
		status = (shown ? "Showing " : "Hiding ") + partName(part);
	}

	private static long now() {
		return System.nanoTime() / 1_000_000L;
	}
}
