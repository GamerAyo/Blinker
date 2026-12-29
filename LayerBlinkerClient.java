package dev.layerblinker;

import java.util.Arrays;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

public final class LayerBlinkerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Config config = Config.load();
		Engine engine = new Engine(config);
		Profiles profiles = new Profiles(engine, config);

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("layerblinker", "main"));
		KeyMapping open = key("open", InputConstants.KEY_K, category);
		KeyMapping play = key("play", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping stop = key("stop", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping[] layers = new KeyMapping[Engine.PARTS.length];
		for (int i = 0; i < layers.length; i++) {
			layers[i] = key("layer" + i, InputConstants.UNKNOWN.getValue(), category);
		}

		KeyMapping sticky = key("sticky", InputConstants.KEY_U, category);
		KeyMapping copy = key("copy", InputConstants.KEY_C, category);
		Config.current = config;
		Voice.init(config);
		if (config.tts) Voice.warm();
		Maps.register();
		Shulker.register();
		Overlays.register(config);
		PotionHud.register(config);
		InventoryHud.register(config);
		Freelook.register(config, key("freelook", InputConstants.KEY_LALT, category));
		Zoom.register(config, key("zoom", InputConstants.KEY_Z, category));
		Utility.register(config);
		Notifier.register(config);
		EnderMemory.register();
		ChestView.register();
		KeyMapping mods = key("mods", InputConstants.KEY_RSHIFT, category);
		Social.register(config);
		KeyMapping hand = key("hand", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping tts = key("tts", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping speak = key("speak", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping rejoin = key("reconnect", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping reload = key("reload", InputConstants.UNKNOWN.getValue(), category);
		KeyMapping recall = key("recall", InputConstants.KEY_R, category);
		KeyMapping insert = key("insert", InputConstants.KEY_P, category);
		Extras.register(engine, config, sticky, recall, insert);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				if (client.player != null) client.gui.setScreen(new HubScreen(engine, config, profiles, null));
			}
			while (mods.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) client.gui.setScreen(new ModsScreen(config, null));
			}
			while (play.consumeClick()) {
				if (client.player != null) engine.togglePlay(client);
			}
			while (stop.consumeClick()) {
				if (client.player != null) engine.stopEverything(client);
			}
			for (int i = 0; i < layers.length; i++) {
				while (layers[i].consumeClick()) {
					if (client.player != null) engine.toggle(client, i);
				}
			}
			while (copy.consumeClick()) {
				// Only with the F3 screen open and Ctrl held.
				if (config.copyKey && client.player != null && client.hasControlDown() && client.debugEntries.isOverlayVisible()) {
					Extras.copyCoordinates(client, config);
				}
			}
			// These three only do something inside the chat screen.
			while (sticky.consumeClick()) { }
			while (recall.consumeClick()) { }
			while (insert.consumeClick()) { }
			while (reload.consumeClick()) {
				client.reloadResourcePacks();
			}
			while (hand.consumeClick()) {
				if (client.gui.screen() == null) client.gui.setScreen(new HandScreen(config, null));
			}
			while (tts.consumeClick()) {
				config.tts = !config.tts;
				config.save();
			}
			while (speak.consumeClick()) {
				Social.speakLast();
			}
			while (rejoin.consumeClick()) {
				if (client.player == null) Social.reconnect(client, client.gui.screen());
			}
			profiles.tick(client);
			engine.tick(client);
		});

		// Menu button on the title screen and the pause menu.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof OptionsScreen) {
				if (!config.optionsButton) return;
				addOptionsButton(screen, width, height,
						button -> client.gui.setScreen(new HubScreen(engine, config, profiles, screen)));
				return;
			}
			boolean wanted = screen instanceof TitleScreen && config.titleButton
					|| screen instanceof PauseScreen && config.pauseButton;
			if (!wanted) return;
			int corner = Math.floorMod(config.buttonCorner, 4);
			int x = corner % 2 == 0 ? 4 : width - 94;
			int y = corner < 2 ? 4 : height - 34;
			Screens.getWidgets(screen).add(Button.builder(Component.literal("Toolbox"),
					button -> client.gui.setScreen(new HubScreen(engine, config, profiles, screen)))
					.bounds(x, y, 90, 20).build());
		});

		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			// Before profiles, so a profile still applies on top of this server's settings.
			config.enterServer(serverAddress(client));
			profiles.joined();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
			Voice.stopCapture();
			Voice.silence();
			engine.halt(client);
			profiles.left(client);
			if (!config.resumeTimers) Arrays.fill(config.intervals, 0);
			config.leaveServer();
		}));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			Voice.stopCapture();
			engine.halt(client);
		});
	}

	/** Null in singleplayer. */
	static String serverAddress(Minecraft client) {
		return client.getCurrentServer() == null ? null : client.getCurrentServer().ip.toLowerCase(java.util.Locale.ROOT);
	}

	/** Goes under "Telemetry Data" if that spot is free, so it never covers another button. */
	private static void addOptionsButton(Screen screen, int width, int height, Button.OnPress open) {
		String telemetry = Component.translatable("options.telemetry").getString();
		AbstractWidget anchor = null;
		for (AbstractWidget widget : Screens.getWidgets(screen)) {
			if (widget.getMessage().getString().startsWith(telemetry)) anchor = widget;
		}
		int x = 4;
		int y = 4;
		int w = 90;
		if (anchor != null) {
			int below = anchor.getY() + anchor.getHeight() + 4;
			boolean free = below + 20 <= height;
			for (AbstractWidget widget : Screens.getWidgets(screen)) {
				if (widget.getX() < anchor.getX() + anchor.getWidth() && widget.getX() + widget.getWidth() > anchor.getX()
						&& widget.getY() < below + 20 && widget.getY() + widget.getHeight() > below) {
					free = false;
				}
			}
			if (free) {
				x = anchor.getX();
				y = below;
				w = anchor.getWidth();
			}
		}
		Screens.getWidgets(screen).add(Button.builder(Component.literal("Toolbox"), open).bounds(x, y, w, 20).build());
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category category) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.layerblinker." + name, InputConstants.Type.KEYBOARD, code, category));
	}
}
