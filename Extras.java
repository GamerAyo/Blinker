package dev.layerblinker;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

/** Sticky Chat, coordinate copying and the on-screen indicator. */
public final class Extras {
	public static final String[] FORMATS = {"X Y Z", "Labeled", "/tp", "Custom"};
	public static final String[] HUD_PLACES = {"Top left", "Top right", "Bottom left", "Bottom right"};

	private Extras() { }

	/** The last thing typed in chat, kept until the game closes. */
	private static String lastText = "";

	public static void register(Engine engine, Config config, KeyMapping sticky, KeyMapping recall, KeyMapping insert) {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof ChatScreen)) return;
			EditBox input = null;
			for (AbstractWidget widget : Screens.getWidgets(screen)) {
				if (widget instanceof EditBox box) input = box;
			}
			if (input == null) return;
			EditBox box = input;

			// Only fills the box. Nothing is ever sent for the player.
			if (config.chatKeys && !config.stickyText.isEmpty() && (box.getValue().isEmpty() || box.getValue().equals("/"))) {
				box.setValue(config.stickyText);
			}

			ScreenEvents.remove(screen).register(current -> {
				if (!box.getValue().isBlank()) lastText = box.getValue();
			});

			ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
				if (!client.hasControlDown()) return true;
				if (InputConstants.getKey(event).getValue() == InputConstants.KEY_T) {
					Social.toggleSpeechMode(config);
					return false;
				}
				if (!config.chatKeys) return true;
				if (sticky.matches(event)) {
					config.stickyText = config.stickyText.isEmpty() ? box.getValue() : "";
					config.save();
					return false;
				}
				if (recall.matches(event)) {
					box.setValue(lastText);
					return false;
				}
				if (insert.matches(event) && client.player != null) {
					BlockPos pos = client.player.blockPosition();
					box.insertText(pos.getX() + " " + pos.getY() + " " + pos.getZ());
					return false;
				}
				// Ctrl + a hotbar number inserts that snippet. It is never sent automatically.
				for (int i = 0; i < client.options.keyHotbarSlots.length && i < config.snippets.size(); i++) {
					if (client.options.keyHotbarSlots[i].matches(event)) {
						box.insertText(client.player == null ? config.snippets.get(i)
								: fill(config.snippets.get(i), client.player.blockPosition()));
						return false;
					}
				}
				return true;
			});
		});

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("layerblinker", "indicator"),
				(graphics, delta) -> {
					drawHud(graphics, engine, config);
					drawSpeechMode(graphics, config);
				});
	}

	private static void drawSpeechMode(GuiGraphicsExtractor g, Config config) {
		if (!Social.speechMode || !config.tts) return;
		Minecraft client = Minecraft.getInstance();
		g.centeredText(client.font, "TEXT-TO-SPEECH MODE - chat is spoken, not sent (Ctrl+T)",
				client.getWindow().getGuiScaledWidth() / 2, 4, 0xFFFFD75E);
	}

	private static void drawHud(GuiGraphicsExtractor g, Engine engine, Config config) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.debugEntries.isOverlayVisible()) return;

		int place = Math.floorMod(config.hudPlace, HUD_PLACES.length);
		int rows = 0;
		if (config.hud) {
			String mode = engine.isPlaying()
					? "Animating (" + Engine.MODES[Math.floorMod(config.mode, Engine.MODES.length)] + ")"
					: engine.hasTimers() ? "Blinking" : "Idle";
			String count = engine.shownCount(client) + "/" + Engine.PARTS.length;
			line(g, client, config, config.hudText.replace("{mode}", mode).replace("{count}", count), place, rows++);
		}
		// Always show which extra sounds can go out.
		if (Voice.pluginLoaded && config.voiceMaster && (config.tts || Voice.capturing())) {
			String sources = (config.tts ? " speech" : "") + (Voice.capturing() ? " device-audio" : "");
			line(g, client, config, "Voice:" + sources + (Voice.muted ? " (muted)" : ""), place, rows++);
		}
		if (config.chatKeys && !config.stickyText.isEmpty()) {
			line(g, client, config, "Chat locked (Ctrl+U)", place, rows);
		}
	}

	private static void line(GuiGraphicsExtractor g, Minecraft client, Config config, String text, int place, int row) {
		float scale = Layout.scaleX(config, Layout.INDICATOR) / 100f;
		float tall = Layout.scaleY(config, Layout.INDICATOR) / 100f;
		int w = client.font.width(text) + 8;
		int x = place % 2 == 0 ? 4 : g.guiWidth() - Math.round(w * scale) - 4;
		// The bottom positions sit above the chat box and hotbar.
		int step = Math.round(14 * tall);
		int y = place < 2 ? 4 + row * step : g.guiHeight() - 64 - row * step;
		int alpha = config.backgrounds ? Math.max(0, Math.min(100, config.hudOpacity)) * 255 / 100 : 0;
		// Once dragged, it stays where you put it and further lines go underneath.
		if (config.posX[0] >= 0) {
			int[] box = Layout.box(config, Layout.INDICATOR, g.guiWidth(), g.guiHeight(), false);
			x = Math.min(box[0], g.guiWidth() - Math.round(w * scale));
			y = box[1] + row * step;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, tall);
		g.fill(0, 0, w, 12, alpha << 24);
		g.text(client.font, text, 4, 2, Config.color(config.hudColor, 0xFFFFFFFF), false);
		g.pose().popMatrix();
	}

	/** Replaces {x}, {y} and {z} with the given position. */
	private static String fill(String template, BlockPos pos) {
		return template.replace("{x}", Integer.toString(pos.getX()))
				.replace("{y}", Integer.toString(pos.getY()))
				.replace("{z}", Integer.toString(pos.getZ()));
	}

	public static void copyCoordinates(Minecraft client, Config config) {
		BlockPos pos = client.player.blockPosition();
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		String text = switch (Math.floorMod(config.copyFormat, FORMATS.length)) {
			case 1 -> "X: " + x + " Y: " + y + " Z: " + z;
			case 2 -> "/tp " + x + " " + y + " " + z;
			case 3 -> fill(config.customFormat, pos);
			default -> x + " " + y + " " + z;
		};
		client.keyboardHandler.setClipboard(text);
		client.player.sendSystemMessage(Component.literal("Copied: " + text));
	}
}
