package dev.layerblinker;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Every feature in one place, each with its own ON / OFF switch. */
public final class ModsScreen extends Screen {
	private record Mod(int tab, String name, Predicate<Config> on, Consumer<Config> flip) { }

	private static final String[] TABS = {"Visual", "Hand", "Camera", "Chat", "Voice", "HUD", "Status", "Items"};
	private static final int W = 312;
	private static final List<Mod> MODS = new ArrayList<>();

	static {
		mod(0, "Skin blinking", c -> c.blinking, c -> c.blinking = !c.blinking);
		mod(0, "HUD backgrounds", c -> c.backgrounds, c -> c.backgrounds = !c.backgrounds);
		mod(0, "HUD indicator", c -> c.hud, c -> c.hud = !c.hud);
		mod(0, "Title screen button", c -> c.titleButton, c -> c.titleButton = !c.titleButton);
		mod(0, "Pause menu button", c -> c.pauseButton, c -> c.pauseButton = !c.pauseButton);
		mod(0, "Options button", c -> c.optionsButton, c -> c.optionsButton = !c.optionsButton);
		mod(7, "Map previews", c -> c.maps, c -> c.maps = !c.maps);
		mod(7, "Shulker preview", c -> c.shulker, c -> c.shulker = !c.shulker);
		mod(7, "Ender chest preview", c -> c.enderPreview, c -> c.enderPreview = !c.enderPreview);
		mod(7, "Look at ender chest", c -> c.enderLook, c -> c.enderLook = !c.enderLook);
		mod(7, "Held shulker peek", c -> c.holderPeek, c -> c.holderPeek = !c.holderPeek);
		mod(7, "Ctrl to look inside", c -> c.ctrlPreview, c -> c.ctrlPreview = !c.ctrlPreview);
		mod(7, "No hotbar scroll", c -> c.noHotbarScroll, c -> c.noHotbarScroll = !c.noHotbarScroll);
		mod(7, "No inventory scroll", c -> c.noInvScroll, c -> c.noInvScroll = !c.noInvScroll);
		mod(5, "Pickup notices", c -> c.pickups, c -> c.pickups = !c.pickups);
		mod(5, "Drop notices", c -> c.drops, c -> c.drops = !c.drops);
		mod(5, "Death coordinates", c -> c.deathCoords, c -> c.deathCoords = !c.deathCoords);
		mod(5, "Low durability alert", c -> c.duraWarn, c -> c.duraWarn = !c.duraWarn);
		mod(5, "Held item total", c -> c.itemTotal, c -> c.itemTotal = !c.itemTotal);
		mod(4, "New cuts off old", c -> c.ttsInterrupt, c -> c.ttsInterrupt = !c.ttsInterrupt);
		mod(1, "Hand View", c -> c.handView, c -> c.handView = !c.handView);
		mod(1, "Hands-only bobbing", c -> c.handBobOnly, c -> c.handBobOnly = !c.handBobOnly);
		mod(1, "Hide empty hand", c -> c.hideArm, c -> c.hideArm = !c.hideArm);
		mod(1, "No swing anim", c -> c.noSwing, c -> c.noSwing = !c.noSwing);
		mod(1, "No swap anim", c -> c.noEquip, c -> c.noEquip = !c.noEquip);
		mod(1, "No eating anim", c -> c.stillEat, c -> c.stillEat = !c.stillEat);
		mod(1, "Low fire", c -> c.lowFire, c -> c.lowFire = !c.lowFire);
		mod(1, "Low shield", c -> c.lowShield, c -> c.lowShield = !c.lowShield);
		mod(2, "Freelook", c -> c.freelook, c -> c.freelook = !c.freelook);
		mod(2, "Freelook toggle key", c -> c.freelookToggle, c -> c.freelookToggle = !c.freelookToggle);
		mod(6, "FPS", c -> c.fps, c -> c.fps = !c.fps);
		mod(6, "Ping", c -> c.ping, c -> c.ping = !c.ping);
		mod(5, "Potion HUD", c -> c.potions, c -> c.potions = !c.potions);
		mod(5, "Inventory HUD", c -> c.invHud, c -> c.invHud = !c.invHud);
		mod(5, "Armor status", c -> c.armor, c -> c.armor = !c.armor);
		mod(5, "Custom crosshair", c -> c.crosshair, c -> c.crosshair = !c.crosshair);
		mod(5, "Scoreboard", c -> c.scoreboard, c -> c.scoreboard = !c.scoreboard);
		for (int i = 0; i < Config.EXTRAS; i++) {
			int id = 3 + i;
			mod(6, Overlays.EXTRA_NAMES[i], c -> Overlays.shown(c, id), c -> Overlays.toggle(c, id));
		}
		mod(2, "Zoom", c -> c.zoom, c -> c.zoom = !c.zoom);
		mod(2, "Scroll to adjust", c -> c.zoomScroll, c -> c.zoomScroll = !c.zoomScroll);
		mod(2, "Smooth zoom", c -> c.zoomSmooth, c -> c.zoomSmooth = !c.zoomSmooth);
		mod(2, "Slower mouse", c -> c.zoomSlow, c -> c.zoomSlow = !c.zoomSlow);
		mod(2, "Press to toggle", c -> c.zoomToggle, c -> c.zoomToggle = !c.zoomToggle);
		mod(3, "Click coords to copy", c -> c.clickCoords, c -> c.clickCoords = !c.clickCoords);
		mod(3, "Copy coords keys", c -> c.copyKey, c -> c.copyKey = !c.copyKey);
		mod(3, "Chat hotkeys", c -> c.chatKeys, c -> c.chatKeys = !c.chatKeys);
		mod(3, "Reconnect button", c -> c.reconnectButton, c -> c.reconnectButton = !c.reconnectButton);
		mod(3, "Movable server packs", c -> c.movablePacks, c -> c.movablePacks = !c.movablePacks);
		mod(4, "Send my sounds", c -> c.voiceMaster, c -> {
			c.voiceMaster = !c.voiceMaster;
			if (!c.voiceMaster) Voice.silence();
		});
		mod(4, "Speak my chat", c -> c.tts, c -> {
			c.tts = !c.tts;
			if (c.tts) Voice.warm();
		});
		mod(4, "CAPS = yell", c -> c.ttsYell, c -> c.ttsYell = !c.ttsYell);
		mod(4, "Hear my speech", c -> c.ttsHear, c -> c.ttsHear = !c.ttsHear);
		mod(4, "Custom effects", c -> c.stackOn, c -> c.stackOn = !c.stackOn);
		mod(4, "Mute with voice chat", c -> c.muteWithVoice, c -> c.muteWithVoice = !c.muteWithVoice);
		mod(4, "Only push-to-talk", c -> c.voicePtt, c -> c.voicePtt = !c.voicePtt);
	}

	private static void mod(int tab, String name, Predicate<Config> on, Consumer<Config> flip) {
		MODS.add(new Mod(tab, name, on, flip));
	}

	private static int tab;

	private final Config config;
	private final Screen parent;
	private int left;
	private int top;
	private boolean confirming;

	public ModsScreen(Config config, Screen parent) {
		super(Component.literal("Mods"));
		this.config = config;
		this.parent = parent;
	}

	@Override
	public void onClose() {
		config.save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 222) / 2);
		int at = 0;
		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int wide = font.width(TABS[i]) + 8;
			add((i == tab ? "\u00a7e\u00a7n" : "") + TABS[i], at, 16, wide, () -> tab = index);
			at += wide + 2;
		}
		int shown = 0;
		for (Mod mod : MODS) {
			if (mod.tab() != tab) continue;
			add(mod.name() + ": " + (mod.on().test(config) ? "\u00a7aON" : "\u00a7cOFF"),
					shown % 2 * 158, 40 + shown / 2 * 22, 154, () -> mod.flip().accept(config));
			shown++;
		}
		if (tab == 2) {
			add("Zoom: " + config.zoomLevel + "x  -", 0, 128, 154, () -> config.zoomLevel = Math.max(2, config.zoomLevel - 1));
			add("Zoom: " + config.zoomLevel + "x  +", 158, 128, 154, () -> config.zoomLevel = Math.min(10, config.zoomLevel + 1));
		}
		add("Move things", 0, 152, 102, () -> minecraft.gui.setScreen(new HudEditScreen(config, this)));
		add("Customize", 105, 152, 102, () -> minecraft.gui.setScreen(new HudOptionsScreen(config, this)));
		add("Setting saves", 210, 152, 102, () -> minecraft.gui.setScreen(new SavesScreen(config, this)));
		add("All features off", 0, 176, 154, () -> {
			for (Mod mod : MODS) {
				// The menu buttons stay, so you can always get back here.
				// "Scoreboard" is the game's own, so off would hide it rather than remove a feature.
				if (!mod.name().endsWith("button") && !mod.name().equals("Scoreboard") && !mod.name().equals("Mute with voice chat") && !mod.name().equals("HUD backgrounds") && mod.on().test(config)) mod.flip().accept(config);
			}
			config.reconnectButton = false;
			Voice.stopCapture();
		});
		add("Done", 158, 176, 154, this::onClose);
		serverButton();
	}

	/** Gives the server you're on its own copy of the settings, or removes it again. */
	private void serverButton() {
		String address = LayerBlinkerClient.serverAddress(minecraft);
		String label = address == null ? "Per-server settings: join a server first"
				: !config.separateHere() ? "This server: shared settings (click for its own)"
				: confirming ? "\u00a7cClick again to delete this server's settings"
				: "This server: \u00a7aown settings\u00a7r (click to remove)";
		Button button = addRenderableWidget(Button.builder(Component.literal(label), b -> {
			if (!config.separateHere()) {
				config.separate(address);
			} else if (confirming) {
				config.removeSeparate();
				confirming = false;
			} else {
				confirming = true;
			}
			rebuildWidgets();
		}).bounds(left, top + 200, W, 20).build());
		button.active = address != null;
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> {
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Toolbox mods", left + W / 2, top + 3, 0xFFFFFFFF);
	}
}
