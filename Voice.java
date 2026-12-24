package dev.layerblinker;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import javax.sound.sampled.AudioFormat;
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

	private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Toolbox playback");
		thread.setDaemon(true);
		return thread;
	});
	private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(task -> {
		Thread thread = new Thread(task, "Toolbox speech watchdog");
		thread.setDaemon(true);
		return thread;
	});

	private static volatile int cancelled;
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
		cancelled++;
		SPEECH.clear();
		DEVICE.clear();
	}

	private static short clamp(int sample) {
		return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample));
	}

	// ---- Text-to-speech (Windows' built-in voices) ----

	public static final String[] STYLES = {"Normal", "Deep", "Very deep", "High", "Chipmunk", "Robot", "Radio", "Echo"};
	private static final double[] PITCH = {1, 0.82, 0.68, 1.22, 1.55, 1, 1, 1};

	/** One speech engine stays open, so there's no start-up wait for each message. */
	private static final String SERVER = "$ProgressPreference = 'SilentlyContinue';"
			+ "Add-Type -AssemblyName System.Speech;"
			+ "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer;"
			+ "$default = $s.Voice.Name;"
			+ "$f = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(48000,"
			+ "[System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen,"
			+ "[System.Speech.AudioFormat.AudioChannel]::Mono);"
			+ "$u = [System.Text.Encoding]::UTF8;"
			+ "while (($line = [Console]::In.ReadLine()) -ne $null) {"
			+ "  try {"
			+ "    $p = $line.Split('|');"
			+ "    $v = $u.GetString([Convert]::FromBase64String($p[0]));"
			+ "    if (-not $v) { $v = $default };"
			+ "    $s.SelectVoice($v);"
			+ "    $s.Rate = [int]$p[1];"
			+ "    $m = New-Object System.IO.MemoryStream;"
			+ "    $s.SetOutputToAudioStream($m, $f);"
			+ "    $s.Speak($u.GetString([Convert]::FromBase64String($p[2])));"
			+ "    $s.SetOutputToNull();"
			+ "    [Console]::Out.WriteLine('OK' + [Convert]::ToBase64String($m.ToArray()))"
			+ "  } catch { [Console]::Out.WriteLine('NO') };"
			+ "  [Console]::Out.Flush()"
			+ "}";

	// Only touched on the SPEAKER thread.
	private static Process engine;
	private static BufferedWriter engineIn;
	private static BufferedReader engineOut;

	public static boolean canSpeak() {
		return windows() && pluginLoaded && connected && config.voiceMaster;
	}

	/** Starts the speech engine ahead of the first message. */
	public static void warm() {
		if (!windows()) return;
		SPEAKER.execute(() -> {
			try {
				if (engine == null || !engine.isAlive()) synthesize("", 0, "ready");
			} catch (Exception e) {
				System.err.println("[Toolbox] Speech engine did not start: " + e);
			}
		});
	}

	/** Speaks into voice chat, or only to your own speakers when testing. */
	public static void speak(String text, boolean test) {
		Config c = config;
		if (!windows()) {
			status = "Text-to-speech needs Windows";
			return;
		}
		if (!test && !canSpeak()) return;
		String line = text.length() > 256 ? text.substring(0, 256) : text;
		long due = System.currentTimeMillis() + (test ? 0 : Math.max(0, Math.min(10_000, c.ttsDelay)));
		int generation = cancelled;
		SPEAKER.execute(() -> {
			try {
				int style = Math.floorMod(c.ttsStyle, STYLES.length);
				double pitch = PITCH[style];
				// Speak slower or faster first, so changing the pitch afterwards keeps the normal pace.
				int rate = (int) Math.round(c.ttsRate - 10 * Math.log(pitch) / Math.log(3));
				byte[] data = synthesize(c.ttsVoice, Math.max(-10, Math.min(10, rate)), line);
				short[] samples = effect(data, style, pitch, c.ttsVolume / 100f);
				long wait = due - System.currentTimeMillis();
				if (wait > 0) Thread.sleep(wait);
				// "Stop" or leaving voice chat during the delay drops the message.
				if (generation != cancelled || (!test && !canSpeak())) return;
				if (test || c.ttsHear) play(samples);
				if (!test) queue(samples);
				status = "";
			} catch (Exception e) {
				status = "Speech failed";
				System.err.println("[Toolbox] Speech failed: " + e);
			}
		});
	}

	private static byte[] synthesize(String voice, int rate, String text) throws Exception {
		if (engine == null || !engine.isAlive()) {
			ProcessBuilder builder = powershell(SERVER);
			builder.redirectError(ProcessBuilder.Redirect.DISCARD);
			engine = builder.start();
			engineIn = new BufferedWriter(new OutputStreamWriter(engine.getOutputStream(), StandardCharsets.US_ASCII));
			engineOut = new BufferedReader(new InputStreamReader(engine.getInputStream(), StandardCharsets.US_ASCII));
		}
		Process running = engine;
		// Kills a stuck engine; the next message starts a fresh one.
		ScheduledFuture<?> watchdog = WATCHDOG.schedule(() -> { running.destroyForcibly(); }, 20, TimeUnit.SECONDS);
		try {
			Base64.Encoder base64 = Base64.getEncoder();
			// The text goes through standard input, never the command line.
			engineIn.write(base64.encodeToString(voice.getBytes(StandardCharsets.UTF_8)) + "|" + rate + "|"
					+ base64.encodeToString(text.getBytes(StandardCharsets.UTF_8)) + "\n");
			engineIn.flush();
			String reply;
			do {
				reply = engineOut.readLine();
				if (reply == null) throw new IOException("Speech engine stopped");
			} while (!reply.startsWith("OK") && !reply.equals("NO"));
			if (reply.equals("NO")) throw new IOException("Windows could not speak that");
			return Base64.getDecoder().decode(reply.substring(2));
		} finally {
			watchdog.cancel(false);
		}
	}

	/** Turns raw 16-bit sound into samples with the chosen voice style and volume. */
	static short[] effect(byte[] data, int style, double pitch, float volume) {
		int length = data.length / 2;
		float[] in = new float[length];
		for (int i = 0; i < length; i++) in[i] = (short) ((data[i * 2] & 0xFF) | (data[i * 2 + 1] << 8));

		float[] out = new float[(int) (length / pitch)];
		for (int i = 0; i < out.length; i++) {
			double at = i * pitch;
			int low = Math.min(length - 1, (int) at);
			int high = Math.min(length - 1, low + 1);
			out[i] = (float) (in[low] + (in[high] - in[low]) * (at - low));
		}
		if (style == 5) { // Robot
			for (int i = 0; i < out.length; i++) out[i] *= (float) (1.4 * Math.sin(2 * Math.PI * 60 * i / 48000));
		} else if (style == 6) { // Radio: cut lows and highs, then overdrive a little
			float low = 0;
			float slow = 0;
			for (int i = 0; i < out.length; i++) {
				low += 0.35f * (out[i] - low);
				slow += 0.05f * (low - slow);
				out[i] = Math.max(-9000, Math.min(9000, (low - slow) * 2.5f));
			}
		} else if (style == 7) { // Echo
			int gap = 48000 / 6;
			out = Arrays.copyOf(out, out.length + gap * 3);
			for (int i = gap; i < out.length; i++) out[i] += out[i - gap] * 0.45f;
		}
		short[] samples = new short[out.length];
		for (int i = 0; i < out.length; i++) samples[i] = clamp((int) (out[i] * volume));
		return samples;
	}

	/** Plays on your own speakers, without holding up what goes to voice chat. */
	private static void play(short[] samples) {
		int generation = cancelled;
		PLAYER.execute(() -> {
			byte[] data = new byte[samples.length * 2];
			for (int i = 0; i < samples.length; i++) {
				data[i * 2] = (byte) samples[i];
				data[i * 2 + 1] = (byte) (samples[i] >> 8);
			}
			try (SourceDataLine out = AudioSystem.getSourceDataLine(MONO)) {
				out.open(MONO);
				out.start();
				for (int at = 0; at < data.length && generation == cancelled; at += FRAME * 2) {
					out.write(data, at, Math.min(FRAME * 2, data.length - at));
				}
				out.drain();
			} catch (Exception e) {
				status = "Could not play on your speakers";
			}
		});
	}

	private static void queue(short[] samples) {
		// Don't let old speech play if voice chat stopped asking for audio.
		if (System.currentTimeMillis() - lastPoll > 2000) SPEECH.clear();
		if (SPEECH.size() > 1500) return; // about 30 seconds already waiting
		for (int start = 0; start < samples.length; start += FRAME) {
			SPEECH.add(Arrays.copyOfRange(samples, start, start + FRAME));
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
