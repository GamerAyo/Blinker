package dev.layerblinker;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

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
	private static volatile int newest;
	private static volatile Config config;
	private static volatile Thread capture;
	private static volatile long lastPoll;
	private static volatile long queuedAt;

	public static volatile boolean pluginLoaded;
	public static volatile boolean connected;
	/** True while voice chat is muted and our sounds are set to follow it. */
	public static volatile boolean muted;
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
	public static short[] nextFrame(BooleanSupplier pushToTalkHeld, boolean voiceMuted) {
		long now = System.currentTimeMillis();
		// Voice chat was off for a while: don't play what was waiting from before.
		if (now - lastPoll > 2000 && now - queuedAt > 2000) SPEECH.clear();
		lastPoll = now;
		Config c = config;
		muted = c != null && c.muteWithVoice && voiceMuted;
		if (muted) {
			// Thrown away, so nothing bursts out when you unmute.
			SPEECH.clear();
			DEVICE.clear();
			return null;
		}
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

	public static final String[] STYLES = {"Normal", "Deep", "Very deep", "High", "Chipmunk", "Robot", "Radio", "Echo",
			"Demon", "Whisper", "Alien", "Cave", "Water", "Phone", "Megaphone", "Distorted",
			"Bass boost", "Warble", "Chorus", "Backwards", "8-bit"};
	private static final double[] PITCH = {1, 0.82, 0.68, 1.22, 1.55, 1, 1, 1, 0.62, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1};

	/** Two or more letters, every one of them a capital. */
	static boolean yelling(String text) {
		long letters = text.chars().filter(Character::isLetter).count();
		return letters >= 2 && text.chars().filter(Character::isLetter).allMatch(Character::isUpperCase);
	}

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
			+ "    if ($s.Voice.Name -ne $v) { $s.SelectVoice($v) };"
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
				if (engine == null || !engine.isAlive()) synthesize(config.ttsVoice, config.ttsRate, "ready");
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
		String typed = text.length() > 256 ? text.substring(0, 256) : text;
		boolean yell = c.ttsYell && yelling(typed);
		// Windows spells some capital words out letter by letter, so say them in lower case.
		String line = yell ? typed.toLowerCase(Locale.ROOT) + "!" : typed;
		int[] chain = IntStream.concat(IntStream.of(Math.floorMod(c.ttsStyle, STYLES.length)),
				Arrays.stream(c.stackOn ? c.ttsStack : new int[0])).toArray();
		long due = System.currentTimeMillis() + (test ? 0 : Math.max(0, Math.min(10_000, c.ttsDelay)));
		int generation = cancelled;
		int number = ++newest;
		boolean interrupt = c.ttsInterrupt;
		long asked = System.currentTimeMillis();
		SPEAKER.execute(() -> {
			try {
				double pitch = yell ? 1.12 : 1;
				for (int style : chain) pitch *= PITCH[style];
				pitch = Math.max(0.5, Math.min(2, pitch));
				// Speak slower or faster first, so changing the pitch afterwards keeps the normal pace.
				int rate = (int) Math.round(c.ttsRate - 10 * Math.log(pitch) / Math.log(3));
				// Long messages are made a sentence at a time, so the first one starts without waiting for the rest.
				List<String> parts = whole(chain) ? List.of(line) : sentences(line);
				for (int i = 0; i < parts.size(); i++) {
					if (generation != cancelled || (interrupt && number != newest)) return;
					byte[] data = synthesize(c.ttsVoice, Math.max(-10, Math.min(10, rate)), parts.get(i));
					short[] samples = effect(trim(data), chain, pitch, yell, c.ttsVolume / 100f);
					if (i == 0) {
						long wait = due - System.currentTimeMillis();
						if (wait > 0) Thread.sleep(wait);
					}
					// "Stop" or leaving voice chat during the delay drops the message.
					if (generation != cancelled || (!test && !canSpeak())) return;
					if (i == 0) {
						if (interrupt) SPEECH.clear();
						status = "Speech started after " + (System.currentTimeMillis() - asked) + " ms";
						System.out.println("[Toolbox] " + status);
					}
					if (test || c.ttsHear) play(samples, number, interrupt);
					if (!test) queue(samples);
				}
			} catch (Exception e) {
				status = "Speech failed";
				System.err.println("[Toolbox] Speech failed: " + e);
			}
		});
	}

	/** Echoes and backwards speech need the whole message at once. */
	private static boolean whole(int[] chain) {
		for (int style : chain) {
			if (style == 7 || style == 8 || style == 11 || style == 14 || style == 18 || style == 19) return true;
		}
		return false;
	}

	/** Splits after punctuation, keeping short bits together. */
	static List<String> sentences(String text) {
		List<String> parts = new ArrayList<>();
		StringBuilder part = new StringBuilder();
		for (String bit : text.split("(?<=[.!?;:,])\\s+")) {
			if (part.length() > 0) part.append(' ');
			part.append(bit);
			if (part.length() >= 30) {
				parts.add(part.toString());
				part.setLength(0);
			}
		}
		if (part.length() > 0) parts.add(part.toString());
		return parts.isEmpty() ? List.of(text) : parts;
	}

	/** Windows puts silence before and after speech; cutting it gets the words out sooner. */
	static byte[] trim(byte[] data) {
		int length = data.length / 2;
		int first = 0;
		int last = length - 1;
		while (first < length && Math.abs((short) ((data[first * 2] & 0xFF) | (data[first * 2 + 1] << 8))) < 250) first++;
		while (last > first && Math.abs((short) ((data[last * 2] & 0xFF) | (data[last * 2 + 1] << 8))) < 250) last--;
		if (first >= length) return data;
		// Keep 5 ms in front and 80 ms behind, so words aren't clipped and sentences keep a pause.
		return Arrays.copyOfRange(data, Math.max(0, first - 240) * 2, Math.min(length, last + 3840) * 2);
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

	/** Turns raw 16-bit sound into samples with the chosen pitch, effects and volume. */
	static short[] effect(byte[] data, int[] chain, double pitch, boolean yell, float volume) {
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
		for (int style : chain) out = apply(out, style);
		if (yell) {
			for (int i = 0; i < out.length; i++) out[i] = (float) (30000 * Math.tanh(out[i] * 3.5 / 30000));
		}
		short[] samples = new short[out.length];
		for (int i = 0; i < out.length; i++) samples[i] = clamp((int) (out[i] * volume));
		return samples;
	}

	/** One effect. Pitch is handled once for the whole stack, so the pitch-only ones do nothing here. */
	private static float[] apply(float[] out, int style) {
		int n = out.length;
		switch (style) {
			case 5 -> { // Robot
				for (int i = 0; i < n; i++) out[i] *= (float) (1.4 * Math.sin(2 * Math.PI * 60 * i / 48000));
			}
			case 6 -> band(out, 0.35f, 0.05f, 2.5f, 9000); // Radio
			case 7 -> out = echo(out, 48000 / 6, 0.45f, 3);
			case 8 -> { // Demon
				for (int i = 0; i < n; i++) out[i] = (float) (22000 * Math.tanh(out[i] * 2.0 / 22000));
				out = echo(out, 48000 / 25, 0.4f, 3);
			}
			case 9 -> { // Whisper: keep the shape of the words, replace the voice with breath noise
				Random noise = new Random(7);
				float loud = 0;
				float low = 0;
				for (int i = 0; i < n; i++) {
					loud += 0.01f * (Math.abs(out[i]) - loud);
					float hiss = noise.nextFloat() * 2 - 1;
					low += 0.3f * (hiss - low);
					out[i] = (hiss - low) * loud * 2.2f;
				}
			}
			case 10 -> { // Alien
				for (int i = 0; i < n; i++) {
					out[i] *= (float) (0.4 + 1.1 * Math.sin(2 * Math.PI * 210 * i / 48000));
				}
			}
			case 11 -> { // Cave
				out = echo(out, 48000 / 14, 0.5f, 5);
				out = echo(out, 48000 / 9, 0.35f, 3);
			}
			case 12 -> { // Water
				float low = 0;
				for (int i = 0; i < n; i++) {
					low += 0.08f * (out[i] - low);
					out[i] = (float) (low * 1.8 * (0.75 + 0.25 * Math.sin(2 * Math.PI * 7 * i / 48000)));
				}
			}
			case 13 -> band(out, 0.3f, 0.09f, 2f, 14000); // Phone
			case 14 -> { // Megaphone
				band(out, 0.45f, 0.08f, 6f, 16000);
				out = echo(out, 48000 / 20, 0.25f, 2);
			}
			case 15 -> {
				for (int i = 0; i < n; i++) out[i] = Math.max(-7000, Math.min(7000, out[i] * 5)) * 2.5f;
			}
			case 16 -> { // Bass boost
				float low = 0;
				for (int i = 0; i < n; i++) {
					low += 0.03f * (out[i] - low);
					out[i] += low * 2.5f;
				}
			}
			case 17 -> { // Warble
				for (int i = 0; i < n; i++) out[i] *= (float) (0.65 + 0.35 * Math.sin(2 * Math.PI * 9 * i / 48000));
			}
			case 18 -> { // Chorus: two drifting copies
				float[] dry = out.clone();
				for (int i = 0; i < n; i++) {
					int a = i - 960 - (int) (240 * Math.sin(2 * Math.PI * 1.3 * i / 48000));
					int b = i - 1600 - (int) (320 * Math.sin(2 * Math.PI * 0.8 * i / 48000));
					out[i] = 0.6f * dry[i] + (a >= 0 && a < n ? 0.4f * dry[a] : 0) + (b >= 0 && b < n ? 0.4f * dry[b] : 0);
				}
			}
			case 19 -> {
				for (int i = 0; i < n / 2; i++) {
					float swap = out[i];
					out[i] = out[n - 1 - i];
					out[n - 1 - i] = swap;
				}
			}
			case 20 -> { // 8-bit: fewer steps, lower sample rate
				for (int i = 0; i < n; i++) out[i] = Math.round(out[i - i % 8] / 2048f) * 2048f;
			}
			default -> { }
		}
		return out;
	}

	private static void band(float[] out, float highCut, float lowCut, float gain, float limit) {
		float low = 0;
		float slow = 0;
		for (int i = 0; i < out.length; i++) {
			low += highCut * (out[i] - low);
			slow += lowCut * (low - slow);
			out[i] = Math.max(-limit, Math.min(limit, (low - slow) * gain));
		}
	}

	/** Adds fading repeats. The length is capped so stacking can't grow a message forever. */
	private static float[] echo(float[] out, int gap, float fade, int tail) {
		float[] longer = Arrays.copyOf(out, Math.min(48000 * 40, out.length + gap * tail));
		for (int i = gap; i < longer.length; i++) longer[i] += longer[i - gap] * fade;
		return longer;
	}

	// Only touched on the PLAYER thread. Kept open, because opening it takes a moment each time.
	private static SourceDataLine speakers;
	private static long spoke;

	/** Plays on your own speakers, without holding up what goes to voice chat. */
	private static void play(short[] samples, int number, boolean interrupt) {
		int generation = cancelled;
		PLAYER.execute(() -> {
			if (interrupt && number != newest) return;
			byte[] data = new byte[samples.length * 2];
			for (int i = 0; i < samples.length; i++) {
				data[i * 2] = (byte) samples[i];
				data[i * 2 + 1] = (byte) (samples[i] >> 8);
			}
			try {
				// Reopen after a long break, in case you switched headphones.
				if (speakers != null && System.currentTimeMillis() - spoke > 300_000) {
					speakers.close();
					speakers = null;
				}
				if (speakers == null) {
					speakers = AudioSystem.getSourceDataLine(MONO);
					speakers.open(MONO, FRAME * 2 * 5);
					speakers.start();
				}
				for (int at = 0; at < data.length; at += FRAME * 2) {
					if (generation != cancelled || (interrupt && number != newest)) {
						speakers.flush();
						break;
					}
					speakers.write(data, at, Math.min(FRAME * 2, data.length - at));
				}
				spoke = System.currentTimeMillis();
			} catch (Exception e) {
				status = "Could not play on your speakers";
				speakers = null;
			}
		});
	}

	private static void queue(short[] samples) {
		queuedAt = System.currentTimeMillis();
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
		Thread lister = new Thread(() -> {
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
		}, "Toolbox voice list");
		lister.setDaemon(true);
		lister.start();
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

	/** The program picked in the window list; 0 means use the recording device. */
	public static volatile long pickedPid;
	public static volatile String pickedName = "";
	private static volatile Process helper;

	public static void pickWindow(long pid, String name) {
		pickedPid = pid;
		pickedName = name;
		startWindow();
	}

	public static synchronized void startWindow() {
		stopCapture();
		if (!windows() || pickedPid <= 0) return;
		long pid = pickedPid;
		Thread thread = new Thread(() -> recordProgram(pid), "Toolbox program audio");
		thread.setDaemon(true);
		capture = thread;
		status = "";
		thread.start();
	}

	private static void recordProgram(long pid) {
		Thread self = Thread.currentThread();
		Process process = null;
		try {
			process = AppAudio.start(pid);
			synchronized (Voice.class) {
				if (capture != self) return;
				helper = process;
			}
			DataInputStream in = new DataInputStream(process.getInputStream());
			byte[] buffer = new byte[FRAME * 4];
			while (capture == self) {
				in.readFully(buffer);
				addDeviceFrame(buffer, 2);
			}
		} catch (IOException e) {
			if (capture == self) status = "Could not get that program's audio";
		} finally {
			if (process != null) process.destroy();
		}
		if (capture == self) stopCapture();
	}

	private static void addDeviceFrame(byte[] buffer, int channels) {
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

	public static synchronized void stopCapture() {
		if (helper != null) helper.destroy();
		helper = null;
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
						addDeviceFrame(buffer, channels);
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
