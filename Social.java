package dev.layerblinker;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

/** Clickable coordinates, reconnect and chat speech. */
public final class Social {
	private static final Pattern COORDS = Pattern.compile(
			"(?<![\\w.])(?:[Xx][:=] ?)?(-?\\d{1,7})[, ]+(?:[Yy][:=] ?)?(-?\\d{1,4})[, ]+(?:[Zz][:=] ?)?(-?\\d{1,7})(?![\\w.])");

	private static final String MARKER = "[Click to copy ";
	private static final Map<String, Long> RECENT = new ConcurrentHashMap<>();

	public static volatile boolean speechMode;
	private static ServerData lastServer;
	private static String lastMessage = "";

	private Social() { }

	public static void register(Config config) {
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> offer(config, message.getString()));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) offer(config, message.getString());
		});

		// In speech mode the message is spoken and never sent. If it can't be spoken it still isn't sent,
		// so something meant for voice never lands in public chat.
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
			if (!speechMode) return true;
			if (!config.tts) {
				speechMode = false;
				tell("Text-to-speech is off. Not sent.");
			} else if (!Voice.canSpeak()) {
				tell("Voice chat isn't ready. Not sent.");
			} else if (Voice.muted) {
				tell("You're muted in voice chat. Not said or sent.");
			} else {
				lastMessage = message;
				Voice.speak(message, false);
				tell((config.voicePtt ? "Hold push-to-talk to play: " : "Said: ") + message);
			}
			return false;
		});

		// Only messages that were actually sent. Commands use a separate event, so they are never spoken.
		ClientSendMessageEvents.CHAT.register(message -> {
			lastMessage = message;
			if (config.tts) Voice.speak(message, false);
		});

		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			speechMode = false;
			RECENT.clear();
			if (config.tts) Voice.warm();
			if (client.getCurrentServer() != null) lastServer = client.getCurrentServer();
		});

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof DisconnectedScreen && config.reconnectButton && lastServer != null) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("Reconnect"),
						button -> reconnect(client, screen)).bounds(4, 4, 90, 20).build());
			}
		});
	}

	private static void offer(Config config, String text) {
		// Never answer our own line: adding it fires the chat event again, which would loop forever.
		if (!config.clickCoords || text.contains(MARKER) || text.startsWith("Copied") || text.startsWith("[Toolbox]")) return;
		Set<String> found = new LinkedHashSet<>();
		Matcher match = COORDS.matcher(text);
		long now = System.currentTimeMillis();
		RECENT.values().removeIf(time -> now - time > 10_000);
		while (match.find() && found.size() < 3) {
			String coords = match.group(1) + " " + match.group(2) + " " + match.group(3);
			// The same spot is offered once per 10 seconds, so chat spam can't flood you.
			if (RECENT.size() < 8 && RECENT.putIfAbsent(coords, now) == null) found.add(coords);
		}
		if (found.isEmpty()) return;
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> {
			if (client.player == null) return;
			for (String coords : found) {
				client.player.sendSystemMessage(Component.literal(MARKER + coords + "]")
						.withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(coords)).withUnderlined(true)));
			}
		});
	}

	/** Ctrl+T in chat. Only turns on while text-to-speech is enabled. */
	public static void toggleSpeechMode(Config config) {
		if (speechMode) {
			speechMode = false;
		} else if (config.tts) {
			speechMode = true;
			Voice.warm();
		} else {
			tell("Turn on \"Speak my chat\" first");
		}
	}

	private static void tell(String text) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null) client.player.sendSystemMessage(Component.literal("[Toolbox] " + text));
	}

	public static void reconnect(Minecraft client, Screen parent) {
		if (lastServer == null) return;
		ConnectScreen.startConnecting(parent, client, ServerAddress.parseString(lastServer.ip), lastServer, false, null);
	}

	public static void speakLast() {
		if (!lastMessage.isEmpty()) Voice.speak(lastMessage, false);
	}
}
