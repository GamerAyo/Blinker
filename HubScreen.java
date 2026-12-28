package dev.layerblinker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The front page: a list where you pick what to change. */
public final class HubScreen extends Screen {
	private static final int W = 200;

	private final Engine engine;
	private final Config config;
	private final Profiles profiles;
	private final Screen parent;
	private int left;
	private int top;
	private int row;

	public HubScreen(Engine engine, Config config, Profiles profiles, Screen parent) {
		super(Component.literal("Toolbox"));
		this.engine = engine;
		this.config = config;
		this.profiles = profiles;
		this.parent = parent;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 236) / 2);
		row = 0;
		entry("Mods: on / off", () -> new ModsScreen(config, this));
		entry("Search all settings", () -> settings(""));
		entry("Skin Layers", () -> new BlinkerScreen(engine, config, profiles, this));
		entry("Blink Patterns", () -> new PatternScreen(engine, config, this));
		entry("Hand View", () -> new HandScreen(config, this));
		entry("Voice", () -> new VoiceScreen(config, this));
		entry("Chat & Waypoints", () -> new ToolsScreen(config, this));
		entry("World & Server", () -> settings("World & Server"));
		entry("HUD", () -> settings("HUD"));
		entry("Layer Menu Look", () -> settings("Appearance"));
		entry("Profiles", () -> new ProfileScreen(profiles, config, this));
		entry("General", () -> settings("General"));
		addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
				.bounds(left + 50, top + 218, 100, 18).build());
	}

	private Screen settings(String category) {
		return new SettingsScreen(engine, config, profiles, this, category);
	}

	private void entry(String label, java.util.function.Supplier<Screen> screen) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> minecraft.gui.setScreen(screen.get()))
				.bounds(left, top + 14 + row++ * 17, W, 16).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, "Toolbox: pick what to change", left + W / 2, top, 0xFFFFFFFF);
	}
}
