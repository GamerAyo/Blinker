package dev.layerblinker;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class VoiceScreen extends Screen {
	private static final int W = 312;

	private final Config config;
	private final Screen parent;
	private List<String> devices = List.of();
	private int left;
	private int top;

	public VoiceScreen(Config config, Screen parent) {
		super(Component.literal("Voice"));
		this.config = config;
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
		top = Math.max(2, (height - 228) / 2);
		Voice.loadVoices();
		devices = Voice.devices();

		add("Send my sounds: " + onOff(config.voiceMaster), 0, 24, 154, () -> {
			config.voiceMaster = !config.voiceMaster;
			if (!config.voiceMaster) Voice.silence();
		});
		add("Only with push-to-talk: " + onOff(config.voicePtt), 158, 24, 154, () -> config.voicePtt = !config.voicePtt);

		add("Speak my chat: " + onOff(config.tts), 0, 56, 154, () -> {
			config.tts = !config.tts;
			if (config.tts) Voice.warm();
		});
		String voice = config.ttsVoice.isEmpty() ? "Default voice" : config.ttsVoice.replace("Microsoft ", "");
		add(voice, 158, 56, 154, this::nextVoice);
		add("Style: " + Voice.STYLES[Math.floorMod(config.ttsStyle, Voice.STYLES.length)], 0, 100, 112,
				() -> config.ttsStyle = Math.floorMod(config.ttsStyle + 1, Voice.STYLES.length));
		add("Hear it: " + onOff(config.ttsHear), 116, 100, 80, () -> config.ttsHear = !config.ttsHear);
		add("Delay: " + config.ttsDelay + " ms", 200, 100, 112,
				() -> config.ttsDelay = config.ttsDelay >= 5000 ? 0 : config.ttsDelay + 500);
		add("Custom effects (" + config.ttsStack.length + ")", 0, 122, 154,
				() -> minecraft.gui.setScreen(new EffectsScreen(config, this)));
		add("CAPS = yell: " + onOff(config.ttsYell), 158, 122, 154, () -> config.ttsYell = !config.ttsYell);
		add("Speed -", 0, 78, 50, () -> config.ttsRate = Math.max(-10, config.ttsRate - 1));
		add("Speed +", 52, 78, 50, () -> config.ttsRate = Math.min(10, config.ttsRate + 1));
		add("Volume -", 106, 78, 52, () -> config.ttsVolume = Math.max(10, config.ttsVolume - 10));
		add("Volume +", 160, 78, 52, () -> config.ttsVolume = Math.min(200, config.ttsVolume + 10));
		add("Test voice", 236, 78, 76, () -> Voice.speak("This is a test of text to speech.", true));

		add(config.appDevice.isEmpty() ? "Pick audio device" : config.appDevice, 0, 156, 154, this::nextDevice);
		add(Voice.pickedPid > 0 ? "Window: " + Voice.pickedName : "Pick a window", 158, 156, 154,
				() -> minecraft.gui.setScreen(new AppScreen(this)));
		add(Voice.capturing() ? "App audio: On" : "App audio: Off", 0, 176, 154, () -> {
			if (Voice.capturing()) Voice.stopCapture();
			else if (Voice.pickedPid > 0) Voice.startWindow();
			else Voice.startCapture(config.appDevice);
		});
		add("Volume -", 158, 176, 76, () -> config.appVolume = Math.max(0, config.appVolume - 10));
		add("Volume +", 236, 176, 76, () -> config.appVolume = Math.min(200, config.appVolume + 10));

		add("Refresh", 0, 206, 100, () -> { });
		add("Done", 212, 206, 100, this::onClose);
	}

	private static String onOff(boolean on) {
		return on ? "On" : "Off";
	}

	private void nextVoice() {
		List<String> voices = Voice.voices;
		int next = voices.indexOf(config.ttsVoice) + 1;
		config.ttsVoice = next < voices.size() ? voices.get(next) : "";
	}

	private void nextDevice() {
		Voice.stopCapture(); // switching devices always needs a fresh "On" click
		Voice.pickedPid = 0;
		if (devices.isEmpty()) return;
		config.appDevice = devices.get((devices.indexOf(config.appDevice) + 1) % devices.size());
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> {
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		String state = !Voice.pluginLoaded ? "Simple Voice Chat is not installed"
				: Voice.connected ? "Voice chat connected" : "Voice chat not connected";
		g.text(font, state, left, top, Voice.connected ? 0xFF22E288 : 0xFFFF6B6B, true);
		g.text(font, "Turning voice chat off stops everything.", left, top + 11, 0xFF9AA1AF, true);
		g.text(font, "Text-to-speech (speed " + config.ttsRate + ", volume " + config.ttsVolume + "%)",
				left, top + 46, 0xFFFFFFFF, true);
		g.text(font, "App audio " + config.appVolume + "% - sends even with mic muted",
				left, top + 145, 0xFFFFD75E, true);
		g.fill(left, top + 198, left + W, top + 202, 0xFF12151C);
		g.fill(left, top + 198, left + W * Voice.level / 100, top + 202, 0xFF22E288);
		g.text(font, Voice.status, left + 104, top + 211, Voice.status.startsWith("Speech started") ? 0xFFAAAAAA : 0xFFFF6B6B, true);
	}
}
