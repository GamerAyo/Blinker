package dev.layerblinker;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/**
 * Text-to-speech and device audio for Simple Voice Chat. Uses no voice chat classes,
 * so the mod still loads when Simple Voice Chat isn't installed.
 */
public final class Voice {
	private static final int FRAME = 960; // 20 ms at 48 kHz mono, which is what voice chat uses
	private static final AudioFormat MONO = new AudioFormat(48000, 16, 1, true, false);
	private static final AudioFormat STEREO = new AudioFormat(48000, 16, 2, true, false);

	private static final ConcurrentLinkedQueue<short[]> SPEECH = new ConcurrentLinkedQueue<>();
	private static final ConcurrentLinkedQueue<short[]> DEVICE = new ConcurrentLinkedQueue<>();
	private static final ExecutorService SPEAKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Toolbox speech");
		thread.setDaemon(true);
		return thread;
	});

	private static volatile Config config;
	private static volatile Thread capture;
	private static volatile long lastPoll;

	public static volatile boolean pluginLoaded;
	public static volatile boolean connected;
	/** Level of the captured device, 0 to 100. */
	public static volatile int level;
	public static volatile String status = "";
	public static volatile List<String> voices = List.of();

	private Voice() { }

	public static void init(Config loaded) {
		config = loaded;
	}

	public static boolean windows() {
		return System.getProperty("os.name", "").toLowerCase().startsWith("windows");
	}

	public static boolean capturing() {
		return capture != null;
	}

	/** Called by the voice chat plugin every 20 ms. Null means nothing to add. */
	public static short[] nextFrame(BooleanSupplier pushToTalkHeld) {
		lastPoll = System.currentTimeMillis();
		Config c = config;
		if (c == null || !c.voiceMaster || (c.voicePtt && !pushToTalkHeld.getAsBoolean())) {
			DEVICE.clear();
			return null;
		}
		short[] speech = SPEECH.poll();
		short[] device = DEVICE.poll();
		if (speech == null) return device;
		if (device == null) return speech;
		short[] mixed = new short[FRAME];
		for (int i = 0; i < FRAME; i++) mixed[i] = clamp(speech[i] + device[i]);
		return mixed;
	}

	public static void silence() {
		SPEECH.clear();
		DEVICE.clear();
	}

	private static short clamp(int sample) {
		return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample));
	}

	// ---- Text-to-speech (Windows' built-in voices) ----

	/** Speaks into voice chat, or only to your own speakers when testing. */
	public static void speak(String text, boolean test) {
		Config c = config;
		if (!windows()) {
			status = "Text-to-speech needs Windows";
			return;
		}
		if (!test && (!pluginLoaded || !connected || !c.voiceMaster)) return;
		String line = text.length() > 256 ? text.substring(0, 256) : text;
		SPEAKER.execute(() -> {
			Path wav = null;
			try {
				wav = Files.createTempFile("layerblinker", ".wav");
				String script = "Add-Type -AssemblyName System.Speech;"
						+ "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer;"
						+ "if ($env:LB_VOICE) { $s.SelectVoice($env:LB_VOICE) };"
						+ "$s.Rate = [int]$env:LB_RATE;"
						+ "$f = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(48000,"
						+ "[System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen,"
						+ "[System.Speech.AudioFormat.AudioChannel]::Mono);"
						+ "$s.SetOutputToWaveFile($env:LB_OUT, $f);"
						+ "[Console]::InputEncoding = [System.Text.Encoding]::UTF8;"
						+ "$s.Speak([Console]::In.ReadToEnd());"
						+ "$s.Dispose()";
				ProcessBuilder builder = powershell(script);
				builder.environment().put("LB_VOICE", c.ttsVoice);
				builder.environment().put("LB_RATE", Integer.toString(Math.max(-10, Math.min(10, c.ttsRate))));
				builder.environment().put("LB_OUT", wav.toString());
				builder.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
				Process process = builder.start();
				// The text goes through standard input, never the command line.
				try (OutputStream in = process.getOutputStream()) {
					in.write(line.getBytes(StandardCharsets.UTF_8));
				}
				if (!process.waitFor(20, TimeUnit.SECONDS)) {
					process.destroyForcibly();
					status = "Speech timed out";
					return;
				}
				deliver(wav.toFile(), c.ttsVolume / 100f, test);
				status = "";
			} catch (Exception e) {
				status = "Speech failed";
				System.err.println("[Toolbox] Speech failed: " + e);
			} finally {
				if (wav != null) wav.toFile().delete();
			}
		});
	}

	private static void deliver(File wav, float volume, boolean test) throws Exception {
		byte[] data;
		try (AudioInputStream in = AudioSystem.getAudioInputStream(wav)) {
			data = in.readAllBytes();
		}
		for (int i = 0; i + 1 < data.length; i += 2) {
			short sample = clamp((int) ((short) ((data[i] & 0xFF) | (data[i + 1] << 8)) * volume));
			data[i] = (byte) sample;
			data[i + 1] = (byte) (sample >> 8);
		}
		if (test) {
			try (SourceDataLine out = AudioSystem.getSourceDataLine(MONO)) {
				out.open(MONO);
				out.start();
				out.write(data, 0, data.length - data.length % 2);
				out.drain();
			}
			return;
		}
		// Don't let old speech play if voice chat stopped asking for audio.
		if (System.currentTimeMillis() - lastPoll > 2000) SPEECH.clear();
		if (SPEECH.size() > 1500) return; // about 30 seconds already waiting
		for (int start = 0; start < data.length / 2; start += FRAME) {
			short[] frame = new short[FRAME];
			for (int i = 0; i < FRAME && start + i < data.length / 2; i++) {
				int at = (start + i) * 2;
				frame[i] = (short) ((data[at] & 0xFF) | (data[at + 1] << 8));
			}
			SPEECH.add(frame);
		}
	}

	private static ProcessBuilder powershell(String script) {
		String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
		return new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded);
	}

	/** Reads the installed Windows voices in the background. */
	public static void loadVoices() {
		if (!windows() || !voices.isEmpty()) return;
		SPEAKER.execute(() -> {
			try {
				ProcessBuilder builder = powershell("$ProgressPreference = 'SilentlyContinue';"
						+ "Add-Type -AssemblyName System.Speech;"
						+ "(New-Object System.Speech.Synthesis.SpeechSynthesizer).GetInstalledVoices() |"
						+ " Where-Object { $_.Enabled } | ForEach-Object { $_.VoiceInfo.Name }");
				builder.redirectError(ProcessBuilder.Redirect.DISCARD);
				Process process = builder.start();
				String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
				voices = out.lines().map(String::trim).filter(s -> !s.isEmpty()).toList();
			} catch (IOException e) {
				status = "Could not list voices";
			}
		});
	}

	// ---- Audio from a recording device (for example a virtual cable an app plays into) ----

	public static List<String> devices() {
		List<String> names = new ArrayList<>();
		for (Mixer.Info info : AudioSystem.getMixerInfo()) {
			Mixer mixer = AudioSystem.getMixer(info);
			if (mixer.isLineSupported(new DataLine.Info(TargetDataLine.class, MONO))
					|| mixer.isLineSupported(new DataLine.Info(TargetDataLine.class, STEREO))) {
				names.add(info.getName());
			}
		}
		return names;
	}

	/** Only ever started by the player's click. */
	public static synchronized void startCapture(String device) {
		stopCapture();
		if (device.isEmpty()) {
			status = "Pick a device first";
			return;
		}
		Thread thread = new Thread(() -> record(device), "Toolbox capture");
		thread.setDaemon(true);
		capture = thread;
		thread.start();
	}

	public static synchronized void stopCapture() {
		capture = null;
		level = 0;
		DEVICE.clear();
	}

	private static void record(String device) {
		Thread self = Thread.currentThread();
		try {
			for (Mixer.Info info : AudioSystem.getMixerInfo()) {
				if (!info.getName().equals(device)) continue;
				Mixer mixer = AudioSystem.getMixer(info);
				boolean mono = mixer.isLineSupported(new DataLine.Info(TargetDataLine.class, MONO));
				AudioFormat format = mono ? MONO : STEREO;
				int channels = format.getChannels();
				try (TargetDataLine line = (TargetDataLine) mixer.getLine(new DataLine.Info(TargetDataLine.class, format))) {
					line.open(format);
					line.start();
					byte[] buffer = new byte[FRAME * 2 * channels];
					while (capture == self) {
						if (line.read(buffer, 0, buffer.length) < buffer.length) continue;
						short[] frame = new short[FRAME];
						int peak = 0;
						float volume = config.appVolume / 100f;
						for (int i = 0; i < FRAME; i++) {
							int sum = 0;
							for (int ch = 0; ch < channels; ch++) {
								int at = (i * channels + ch) * 2;
								sum += (short) ((buffer[at] & 0xFF) | (buffer[at + 1] << 8));
							}
							frame[i] = clamp((int) (sum / channels * volume));
							peak = Math.max(peak, Math.abs(frame[i]));
						}
						level = Math.min(100, peak * 100 / 32767);
						DEVICE.add(frame);
						while (DEVICE.size() > 8) DEVICE.poll(); // keep the delay small
					}
				}
				return;
			}
			status = "Device not found";
		} catch (Exception e) {
			status = "Could not open that device";
			System.err.println("[Toolbox] Capture failed: " + e);
		}
		if (capture == self) stopCapture();
	}
}
