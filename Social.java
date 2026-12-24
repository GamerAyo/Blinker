package dev.layerblinker;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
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

/** Clickable coordinates, reconnect, the resource pack button and chat speech. */
public final class Social {
	private static final Pattern COORDS = Pattern.compile(
			"(?<![\\w.])(?:[Xx][:=] ?)?(-?\\d{1,7})[, ]+(?:[Yy][:=] ?)?(-?\\d{1,4})[, ]+(?:[Zz][:=] ?)?(-?\\d{1,7})(?![\\w.])");

	private static ServerData lastServer;
	private static String lastMessage = "";

	private Social() { }

	public static void register(Config config) {
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> offer(config, message.getString()));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) offer(config, message.getString());
		});

		// Only messages that were actually sent. Commands use a separate event, so they are never spoken.
		ClientSendMessageEvents.CHAT.register(message -> {
			lastMessage = message;
			if (config.tts) Voice.speak(message, false);
		});

		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			if (client.getCurrentServer() != null) lastServer = client.getCurrentServer();
		});

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof DisconnectedScreen && config.reconnectButton && lastServer != null) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("Reconnect"),
						button -> reconnect(client, screen)).bounds(4, 4, 90, 20).build());
			}
			if (screen instanceof ConfirmScreen) relabelPackPrompt(screen);
		});
	}

	/**
	 * Optional packs already let you decline and join; this just says so on the button.
	 * Required packs are left exactly as the game shows them.
	 */
	private static void relabelPackPrompt(Screen screen) {
		if (!screen.getTitle().getString().equals(Component.translatable("multiplayer.texturePrompt.line1").getString())) {
			return;
		}
		String no = Component.translatable("gui.no").getString();
		for (AbstractWidget widget : Screens.getWidgets(screen)) {
			if (widget.getMessage().getString().equals(no)) {
				widget.setMessage(Component.literal("Decline & Try Joining Anyway"));
			}
		}
	}

	private static void offer(Config config, String text) {
		if (!config.clickCoords) return;
		Set<String> found = new LinkedHashSet<>();
		Matcher match = COORDS.matcher(text);
		while (match.find() && found.size() < 3) {
			found.add(match.group(1) + " " + match.group(2) + " " + match.group(3));
		}
		if (found.isEmpty()) return;
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> {
			if (client.player == null) return;
			for (String coords : found) {
				client.player.sendSystemMessage(Component.literal("[Click to copy " + coords + "]")
						.withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(coords)).withUnderlined(true)));
			}
		});
	}

	public static void reconnect(Minecraft client, Screen parent) {
		if (lastServer == null) return;
		ConnectScreen.startConnecting(parent, client, ServerAddress.parseString(lastServer.ip), lastServer, false, null);
	}

	public static void speakLast() {
		if (!lastMessage.isEmpty()) Voice.speak(lastMessage, false);
	}
}
