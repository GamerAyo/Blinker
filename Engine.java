package dev.layerblinker;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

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
	public static final String[] MODES = {"Loop", "Once", "Bounce", "Shuffle"};
	public static final int[] TEMPOS = {50, 75, 100, 150, 200};

	private final Config config;
	private final boolean[] manual = new boolean[PARTS.length];
	private final boolean[] flipped = new boolean[PARTS.length];
	private final long[] nextFlip = new long[PARTS.length];
	private final Boolean[] animated = new Boolean[PARTS.length];

	private boolean active;
	private boolean playing;
	private boolean paused;
	private int stepIndex;
	private int direction = 1;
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

	public boolean isPaused() {
		return paused;
	}

	public void togglePause() {
		paused = playing && !paused;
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

	public void toggle(Minecraft client, int part) {
		setManual(client, part, !isShown(client, part));
	}

	public void setAll(Minecraft client, boolean shown) {
		stopEverything(client);
		sync(client);
		Arrays.fill(manual, shown);
		setStatus(ALL, shown);
		apply(client);
		client.options.save();
	}

	public void changeSpeed(Minecraft client, int part, int change) {
		sync(client);
		int index = 0;
		for (int i = 0; i < SPEEDS.length; i++) {
			if (SPEEDS[i] <= config.intervals[part]) index = i;
		}
		index = Math.max(0, Math.min(SPEEDS.length - 1, index + change));
		long start = now();
		for (int i = 0; i < PARTS.length; i++) {
			// With sync on, every layer takes the new speed and starts together.
			if (i == part || config.syncParts) {
				config.intervals[i] = SPEEDS[index];
				flipped[i] = false;
				nextFlip[i] = start;
			}
		}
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
			paused = false;
			stepIndex = 0;
			direction = 1;
			nextStep = now();
		}
	}

	public void stopAnimation(Minecraft client) {
		playing = false;
		paused = false;
		Arrays.fill(animated, null);
		refresh(client);
	}

	public void stopEverything(Minecraft client) {
		stopAnimation(client);
		stopTimers(client);
	}

	/** Stops everything and puts the layers back how the player left them. Saved timer speeds are kept. */
	public void halt(Minecraft client) {
		playing = false;
		paused = false;
		Arrays.fill(animated, null);
		Arrays.fill(flipped, false);
		if (active) {
			active = false;
			write(client, manual);
			client.options.save();
		}
	}

	/** The layers as the player set them, ignoring anything a timer or animation is hiding. */
	public boolean[] manualLayers(Minecraft client) {
		boolean[] out = new boolean[PARTS.length];
		for (int i = 0; i < PARTS.length; i++) out[i] = active ? manual[i] : isShown(client, i);
		return out;
	}

	/** Sets which layers are visible. Call only after halt. */
	public void useLayers(Minecraft client, boolean[] shown) {
		write(client, shown);
		client.options.save();
	}

	public void tick(Minecraft client) {
		if (client.player == null) return;
		if (!config.blinking) {
			// Puts your layers back; saved blink speeds are kept for when it's turned on again.
			if (active || playing) halt(client);
			return;
		}
		if (!playing && !hasTimers()) return;
		sync(client);
		if (config.pauseSneaking && client.player.isShiftKeyDown()) {
			write(client, manual);
			return;
		}
		long now = now();

		// Synced layers share one random number so they stay together.
		double shared = randomFactor();
		for (int i = 0; i < PARTS.length; i++) {
			int interval = config.intervals[i];
			if (interval > 0 && now >= nextFlip[i]) {
				flipped[i] = !flipped[i];
				if (flipped[i] && config.blinkMs > 0) interval = Math.max(100, config.blinkMs);
				if (config.randomTiming) {
					double factor = config.syncParts ? shared : randomFactor();
					interval = Math.max(100, (int) (interval * factor));
				}
				// Keep a steady beat, but don't try to catch up after a lag spike.
				nextFlip[i] = Math.max(nextFlip[i] + interval, now + interval / 2);
				setStatus(i, flipped[i] != manual[i]);
			}
		}

		if (playing && !paused && now >= nextStep) {
			Config.Step step = takeStep();
			if (step == null) {
				stopAnimation(client);
				return;
			}
			for (int i = 0; i < PARTS.length; i++) {
				if (step.part == ALL || step.part == i) animated[i] = step.show;
			}
			setStatus(step.part, step.show);
			int tempo = TEMPOS[Math.floorMod(config.tempo, TEMPOS.length)];
			nextStep = now + Math.max(100, step.ms * 100 / tempo);
		}

		apply(client);
	}

	private double randomFactor() {
		int low = Math.max(10, config.randomMin);
		int high = Math.max(low, config.randomMax);
		return ThreadLocalRandom.current().nextInt(low, high + 1) / 100.0;
	}

	/** The next step for the chosen play mode, or null when the animation is over. */
	private Config.Step takeStep() {
		int size = config.steps.size();
		if (size == 0) return null;
		int mode = Math.floorMod(config.mode, MODES.length);
		if (mode == 3) return config.steps.get(ThreadLocalRandom.current().nextInt(size));
		if (mode == 2) {
			if (stepIndex >= size) {
				direction = -1;
				stepIndex = Math.max(0, size - 2);
			} else if (stepIndex < 0) {
				direction = 1;
				stepIndex = Math.min(1, size - 1);
			}
			Config.Step step = config.steps.get(stepIndex);
			stepIndex += direction;
			return step;
		}
		if (stepIndex >= size) {
			if (mode == 1) return null;
			stepIndex = 0;
		}
		return config.steps.get(stepIndex++);
	}

	public boolean hasTimers() {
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
