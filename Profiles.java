package dev.layerblinker;

import java.util.Arrays;

import net.minecraft.client.Minecraft;

/** Saving, loading and per-server switching of profiles. */
public final class Profiles {
	private final Engine engine;
	private final Config config;
	/** Set on joining a server, handled once the player exists. */
	private boolean joining;
	/** What to go back to after leaving a server that switched profiles. */
	private Config.Profile beforeServer;

	public Profiles(Engine engine, Config config) {
		this.engine = engine;
		this.config = config;
	}

	public static String serverKey(Minecraft client) {
		return client.getCurrentServer() == null ? "singleplayer" : client.getCurrentServer().ip.toLowerCase(java.util.Locale.ROOT);
	}

	/** The current settings and visible layers. Patterns and locked chat text are shared, not per profile. */
	public Config.Profile capture(Minecraft client, String name) {
		// Reading the settings must not stop a running animation.
		boolean[] layers = engine.manualLayers(client);
		Config settings = new Config();
		settings.copySettings(config);
		return new Config.Profile(name, settings, layers);
	}

	/** Switches to a profile, keeping the old settings so the switch can be undone. */
	public void load(Minecraft client, Config.Profile profile) {
		config.previous = capture(client, "previous");
		use(client, profile);
	}

	public void undo(Minecraft client) {
		if (config.previous != null) load(client, config.previous);
	}

	private void use(Minecraft client, Config.Profile profile) {
		engine.stopAnimation(client);
		engine.halt(client);
		config.copySettings(profile.settings);
		engine.useLayers(client, Arrays.copyOf(profile.layers, Engine.PARTS.length));
		config.save();
	}

	public Config.Profile find(String name) {
		for (Config.Profile profile : config.profiles) {
			if (profile.name.equalsIgnoreCase(name)) return profile;
		}
		return null;
	}

	public void joined() {
		joining = true;
	}

	public void tick(Minecraft client) {
		if (!joining || client.player == null) return;
		joining = false;
		String wanted = config.servers.get(serverKey(client));
		Config.Profile profile = wanted == null ? null : find(wanted);
		if (profile != null) {
			beforeServer = capture(client, "previous");
			config.previous = beforeServer;
			use(client, profile);
		}
	}

	public void left(Minecraft client) {
		joining = false;
		if (beforeServer == null) return;
		// Changes made on that server stay recoverable through "Undo load".
		load(client, beforeServer);
		beforeServer = null;
	}
}
