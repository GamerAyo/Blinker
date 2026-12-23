package dev.layerblinker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

public final class Config {
	public static final class Step {
		public boolean show;
		public int part;
		public int ms;

		public Step(boolean show, int part, int ms) {
			this.show = show;
			this.part = part;
			this.ms = ms;
		}
	}

	public int[] intervals = new int[Engine.PARTS.length];
	public List<Step> steps = new ArrayList<>();
	public boolean loop = true;
	public boolean resumeTimers = false;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("layerblinker.json");
	}

	public static Config load() {
		Config config = null;
		try {
			if (Files.exists(path())) {
				config = GSON.fromJson(Files.readString(path()), Config.class);
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Layer Blinker] Could not read config, using defaults: " + e);
		}
		if (config == null) config = new Config();
		if (config.intervals == null) config.intervals = new int[Engine.PARTS.length];
		config.intervals = Arrays.copyOf(config.intervals, Engine.PARTS.length);
		if (config.steps == null) config.steps = new ArrayList<>();
		config.steps.removeIf(s -> s == null || s.part < 0 || s.part > Engine.ALL);
		return config;
	}

	public void save() {
		try {
			Files.writeString(path(), GSON.toJson(this));
		} catch (IOException e) {
			System.err.println("[Layer Blinker] Could not save config: " + e);
		}
	}
}
