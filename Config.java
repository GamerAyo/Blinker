package dev.layerblinker;

import java.io.IOException;
import java.nio.file.Files;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

public final class Config {
	public static final class Step {
		public boolean show;
		public int part;
		public int ms;

		public Step(boolean show, int part, int ms) {
			this.show = show;
			this.part = part;
			this.ms = ms;
		}
	}

	public static final class Pattern {
		public String name;
		public List<Step> steps;

		public Pattern(String name, List<Step> steps) {
			this.name = name;
			this.steps = steps;
		}
	}

	public static final class Profile {
		public String name;
		public Config settings;
		public boolean[] layers;

		public Profile(String name, Config settings, boolean[] layers) {
			this.name = name;
			this.settings = settings;
			this.layers = layers;
		}
	}

	public static final class Waypoint {
		public String name;
		public int x;
		public int y;
		public int z;
		public String dimension;

		public Waypoint(String name, int x, int y, int z, String dimension) {
			this.name = name;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dimension = dimension;
		}
	}

	public List<String> snippets;
	/** Server address to waypoints. */
	public java.util.Map<String, List<Waypoint>> waypoints;
	public List<Profile> profiles;
	/** Server address to profile name. */
	public java.util.Map<String, String> servers;
	/** Settings from before the last profile switch. */
	public Profile previous;

	// Blinking
	public int[] intervals = new int[Engine.PARTS.length];
	public List<Step> steps = new ArrayList<>();
	/** Old save slots, moved into patterns the first time this version runs. */
	public List<List<Step>> slots;
	public List<Pattern> patterns;
	public String defaultPattern = "";
	public int mode = 0;
	public int tempo = 2;
	public boolean resumeTimers = false;
	public boolean randomTiming = false;
	public boolean pauseSneaking = false;

	// Extras
	public String stickyText = "";
	public boolean hud = true;
	public int hudPlace = 0;
	public int copyFormat = 0;
	public String customFormat = "X={x} Y={y} Z={z}";

	// Looks
	public int accent = 0;
	public int theme = 0;
	public int size = 1;
	public int dim = 2;
	public int buttonCorner = 0;
	public boolean roundCorners = true;
	public boolean showIcons = true;
	public boolean titleButton = true;
	public boolean pauseButton = true;
	public int effect = 0;

	// Chat, server and voice
	public boolean clickCoords = true;
	public boolean reconnectButton = true;
	public boolean voiceMaster = true;
	public boolean voicePtt = false;
	public boolean muteWithVoice = true; // muting in voice chat also mutes speech and window audio
	public boolean tts = false;
	public String ttsVoice = "";
	public int ttsRate = 0;
	public int ttsVolume = 100;
	public int ttsDelay = 0;
	public int ttsStyle = 0;
	public boolean ttsHear = false;
	public boolean ttsYell = false;
	public int[] ttsStack = {}; // extra voice effects, applied in order

	// Hand View: size %, x, y, z (hundredths), tilt, turn, roll (degrees)
	public int[] mainHand = {100, 0, 0, 0, 0, 0, 0};
	public int[] offHand = {100, 0, 0, 0, 0, 0, 0};
	public boolean hideArm = false;
	public boolean noSwing = false;
	public boolean noEquip = false;
	public boolean stillEat = false;
	public boolean handBobOnly = false;
	public int handBob = 40; // % of the normal hand bob

	// Feature switches
	public boolean blinking = true;
	public boolean maps = true;
	public boolean shulker = true;
	public boolean optionsButton = true;
	public boolean handView = true;
	public boolean copyKey = true;
	public boolean chatKeys = true;
	public boolean movablePacks = true;
	public boolean stackOn = true;
	public boolean zoom = true;
	public boolean zoomScroll = true;
	public boolean zoomSmooth = true;
	public boolean zoomSlow = true;
	public boolean zoomToggle = false;
	public int zoomLevel = 4;
	public boolean freelook = true;
	public boolean freelookToggle = false;
	public boolean lowFire = false;
	public int fireLow = 40; // % of the most it can be lowered
	public boolean lowShield = false;
	public int shieldLow = 40;

	// Items and utility
	public boolean noHotbarScroll = false;
	public boolean noInvScroll = false;
	public boolean enderPreview = true;
	public boolean enderLook = false;
	public boolean ctrlPreview = true;
	public boolean pickups = true;
	public boolean drops = true;
	public boolean deathCoords = false;
	public boolean duraWarn = false;
	public boolean itemTotal = false;
	public boolean ttsInterrupt = false;
	public int noteSeconds = 3;
	public int pickX = 1000;
	public int pickY = 150;
	public int dropX = 1000;
	public int dropY = 380;
	public int chScale = 100; // % size of the whole crosshair

	// Sizes and places of things on screen
	public int[] sizes = new int[Layout.ALL]; // width %, 0 = follow the general setting
	public int[] sizesY = new int[Layout.ALL]; // height %, 0 = same as width
	public int[] posX = unmoved(); // everything from the indicator onwards
	public int[] posY = unmoved();
	public boolean scoreFit = false; // keep the scoreboard inside the box below
	public boolean scoreStretch = true;
	public boolean holderPeek = true; // contents of a shulker another player is holding
	public int version = 0;
	public int scoreBoxX = 1000;
	public int scoreBoxY = 500;
	public int scoreW = 100;
	public int scoreH = 90;
	public int previewScale = 100; // shulker and ender chest previews
	public int mapSize = 128;

	// Armor, potion and inventory displays
	public boolean armorMoveAll = true;
	public boolean armorColumns = true; // hands, slots and arrows beside the armor
	public boolean backgrounds = true; // off leaves only icons and text everywhere
	public int clockMode = 0; // real time, game time, or both
	public boolean clock24 = false;
	public boolean scoreForced = true; // false: the scoreboard keeps its own size and shape
	public int peekRange = 8; // blocks, for seeing into a held shulker or bundle
	public boolean potionBack = true;
	public boolean invBack = true;
	public boolean scoreBack = true;
	public boolean armorWorn = true;
	public boolean armorArrows = true;
	public boolean armorArrowsAlways = true;
	public boolean armorFree = true;
	public boolean armorBars = true;
	public boolean armorCount = false;
	public boolean armorDebug = false;
	public int armorHideAbove = 100;
	public int armorGap = 1;
	public boolean potions = false;
	public boolean potionMini = false;
	public boolean potionHorizontal = false;
	public boolean potionNames = false;
	public boolean potionLevels = true;
	public boolean potionHidden = false;
	public boolean potionDebug = false;
	public int potionAlpha = 100;
	public int potionGap = 2;
	public int potionBar = 300;
	public List<String> seenEffects = new ArrayList<>();
	public List<String> hiddenEffects = new ArrayList<>();
	public boolean invHud = false;
	public boolean invMini = false;
	public boolean invVertical = false;
	public int invAlpha = 80;

	private static int[] unmoved() {
		int[] places = new int[Layout.ALL - Layout.INDICATOR];
		Arrays.fill(places, -1);
		return places;
	}

	// Crosshair
	public boolean crosshair = false;
	public int chShape = 0;
	public int chSize = 4;
	public int chGap = 2;
	public int chThick = 1;
	public int chColor = 0;
	public boolean chOutline = true;
	public boolean chDot = false;
	public int chPixel = 1; // size of each drawn square
	public boolean chHit = false; // a different crosshair while a mob is in reach
	public int chHitShape = 0;
	public int chHitColor = 3;
	public static final int GRID = 15;
	public String chDraw = defaultDrawing(false);
	public String chDrawHit = defaultDrawing(true);

	// Extra status items: coordinates, direction, clicks, clock, speed, memory, server
	public static final int EXTRAS = 7;
	public boolean[] extraOn = new boolean[EXTRAS];
	public int[] extraX = new int[EXTRAS];
	public int[] extraY = defaultExtraY();
	public boolean statColors = true;
	public boolean statDetail = false;

	/** A plus to start from, or an X for the on-mob one. */
	private static String defaultDrawing(boolean cross) {
		StringBuilder out = new StringBuilder();
		for (int y = 0; y < GRID; y++) {
			for (int x = 0; x < GRID; x++) {
				int dx = Math.abs(x - GRID / 2);
				int dy = Math.abs(y - GRID / 2);
				boolean on = cross ? dx == dy && dx >= 2 && dx <= 5 : (dx == 0 || dy == 0) && dx + dy >= 2 && dx + dy <= 5;
				out.append(on ? '1' : '0');
			}
		}
		return out.toString();
	}

	private static int[] defaultExtraY() {
		return new int[] {250, 320, 390, 460, 530, 600, 670};
	}

	// Overlays. Positions are thousandths of the free space on screen.
	public boolean fps = false;
	public boolean ping = false;
	public int fpsX = 0;
	public int fpsY = 100;
	public int pingX = 0;
	public int pingY = 170;
	public int textScale = 100;
	public int textColor = 0;
	public boolean textBack = true;
	public boolean scoreboard = true;
	public int scoreX = 0; // offset from its normal place
	public int scoreY = 0;
	public int scoreScale = 100;

	// Armor status
	public boolean armor = false;
	public int armorX = 1000;
	public int armorY = 850;
	public boolean armorVertical = true;
	public int armorText = 0;
	public int armorScale = 100;
	public boolean armorBack = true;
	public boolean armorColor = true;
	public boolean armorHeld = true;
	public boolean armorOffhand = false;
	public boolean armorEmpty = false;
	public boolean armorReverse = false;
	public boolean armorTextLeft = false;

	public void resetPlaces() {
		Config fresh = new Config();
		fpsX = fresh.fpsX;
		fpsY = fresh.fpsY;
		pingX = fresh.pingX;
		pingY = fresh.pingY;
		armorX = fresh.armorX;
		armorY = fresh.armorY;
		extraX = fresh.extraX;
		extraY = fresh.extraY;
		scoreX = 0;
		scoreY = 0;
		pickX = fresh.pickX;
		pickY = fresh.pickY;
		dropX = fresh.dropX;
		dropY = fresh.dropY;
		sizes = fresh.sizes;
		sizesY = fresh.sizesY;
		posX = fresh.posX;
		posY = fresh.posY;
		scoreFit = false;
		scoreScale = 100;
	}

	/** The loaded settings, for the parts that draw your hands. */
	public static transient volatile Config current;

	public static void resetHand(int[] hand) {
		java.util.Arrays.fill(hand, 0);
		hand[0] = 100;
	}

	private static int[] hand(int[] saved) {
		int[] hand = {100, 0, 0, 0, 0, 0, 0};
		for (int i = 0; saved != null && i < Math.min(saved.length, 7); i++) {
			int limit = i == 0 ? 300 : i < 4 ? 200 : 180;
			hand[i] = Math.max(i == 0 ? 10 : -limit, Math.min(limit, saved[i]));
		}
		return hand;
	}
	public String appDevice = "";
	public int appVolume = 100;
	public int hudScale = 100;
	public int hudOpacity = 56;
	public String hudColor = "FFFFFF";
	public String hudText = "{mode}  {count}";
	public String customAccent = "";

	// Advanced timing
	public int blinkMs = 0;
	public int randomMin = 50;
	public int randomMax = 150;
	public boolean syncParts = false;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("layerblinker.json");
	}

	public static Config load() {
		Config config = null;
		try {
			if (Files.exists(path())) {
				config = GSON.fromJson(Files.readString(path()), Config.class);
				// Keep a copy of the last settings file that loaded correctly.
				Files.copy(path(), path().resolveSibling("layerblinker.backup.json"),
						java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Toolbox] Could not read config, using defaults: " + e);
		}
		if (config == null) config = new Config();
		config.repair();
		return config;
	}

	/** Keeps saved places and marks any new ones as not moved yet. */
	private static int[] places(int[] saved) {
		int[] places = unmoved();
		if (saved != null) System.arraycopy(saved, 0, places, 0, Math.min(saved.length, places.length));
		return places;
	}

	private void repair() {
		if (version < 5) {
			// Older settings files had the added extras switched on.
			enderLook = deathCoords = duraWarn = itemTotal = ttsInterrupt = false;
			scoreStretch = true;
			version = 5;
		}
		if (version < 6) {
			// "Bar" used to be one of the number styles; bars now have their own switch.
			armorBars = armorText == 2;
			if (armorText == 2) armorText = 3;
			version = 6;
		}
		if (version < 7) {
			// The new armor look: two columns, outlines for empty slots, no boxes behind.
			armorColumns = armorEmpty = armorTextLeft = armorHeld = armorOffhand = true;
			armorBack = false;
			version = 7;
		}
		mainHand = hand(mainHand);
		offHand = hand(offHand);
		zoomLevel = Math.max(2, Math.min(10, zoomLevel));
		chSize = Math.max(1, Math.min(40, chSize));
		chPixel = Math.max(1, Math.min(6, chPixel));
		if (chDraw == null || !chDraw.matches("[01]{225}")) chDraw = defaultDrawing(false);
		if (chDrawHit == null || !chDrawHit.matches("[01]{225}")) chDrawHit = defaultDrawing(true);
		extraOn = extraOn == null ? new boolean[EXTRAS] : Arrays.copyOf(extraOn, EXTRAS);
		if (extraX == null || extraX.length != EXTRAS) extraX = new int[EXTRAS];
		if (extraY == null || extraY.length != EXTRAS) extraY = defaultExtraY();
		chGap = Math.max(0, Math.min(20, chGap));
		chThick = Math.max(1, Math.min(8, chThick));
		chScale = Math.max(25, Math.min(800, chScale));
		noteSeconds = Math.max(1, Math.min(10, noteSeconds));
		sizes = sizes == null ? new int[Layout.ALL] : Arrays.copyOf(sizes, Layout.ALL);
		sizesY = sizesY == null ? new int[Layout.ALL] : Arrays.copyOf(sizesY, Layout.ALL);
		for (int i = 0; i < Layout.ALL; i++) {
			sizes[i] = sizes[i] <= 0 ? 0 : Math.max(10, Math.min(1000, sizes[i]));
			sizesY[i] = sizesY[i] <= 0 ? 0 : Math.max(10, Math.min(1000, sizesY[i]));
		}
		posX = places(posX);
		posY = places(posY);
		armorHideAbove = Math.max(5, Math.min(100, armorHideAbove));
		armorGap = Math.max(0, Math.min(20, armorGap));
		potionGap = Math.max(0, Math.min(30, potionGap));
		potionAlpha = Math.max(10, Math.min(100, potionAlpha));
		potionBar = Math.max(30, Math.min(1200, potionBar));
		invAlpha = Math.max(0, Math.min(100, invAlpha));
		if (seenEffects == null) seenEffects = new ArrayList<>();
		if (hiddenEffects == null) hiddenEffects = new ArrayList<>();
		seenEffects.removeIf(id -> id == null || !id.contains(":"));
		scoreW = Math.max(30, Math.min(1000, scoreW));
		scoreH = Math.max(20, Math.min(1000, scoreH));
		previewScale = Math.max(50, Math.min(200, previewScale));
		mapSize = Math.max(64, Math.min(256, mapSize));
		textScale = Math.max(50, Math.min(200, textScale));
		armorScale = Math.max(50, Math.min(200, armorScale));
		scoreScale = Math.max(25, Math.min(400, scoreScale));
		clockMode = Math.floorMod(clockMode, 3);
		peekRange = Math.max(3, Math.min(32, peekRange));
		ttsStack = ttsStack == null ? new int[0] : java.util.Arrays.stream(ttsStack)
				.filter(e -> e > 0 && e < Voice.STYLES.length).limit(EffectsScreen.MOST).toArray();
		handBob = Math.max(0, Math.min(200, handBob));
		if (intervals == null) intervals = new int[Engine.PARTS.length];
		intervals = Arrays.copyOf(intervals, Engine.PARTS.length);
		if (!resumeTimers) Arrays.fill(intervals, 0);
		if (stickyText == null) stickyText = "";
		if (ttsVoice == null) ttsVoice = "";
		if (appDevice == null) appDevice = "";
		if (hudColor == null) hudColor = "FFFFFF";
		if (hudText == null) hudText = "{mode}  {count}";
		if (customAccent == null) customAccent = "";
		if (customFormat == null) customFormat = "{x} {y} {z}";
		if (snippets == null) snippets = new ArrayList<>();
		snippets.removeIf(s -> s == null);
		if (waypoints == null) waypoints = new java.util.HashMap<>();
		if (profiles == null) profiles = new ArrayList<>();
		profiles.removeIf(p -> p == null || p.name == null || p.settings == null || p.layers == null);
		if (servers == null) servers = new java.util.HashMap<>();
		steps = clean(steps);
		if (patterns == null) {
			patterns = examples();
			if (slots != null) {
				for (int i = 0; i < slots.size(); i++) {
					List<Step> old = clean(slots.get(i));
					if (!old.isEmpty()) patterns.add(new Pattern("Slot " + (i + 1), old));
				}
			}
		}
		slots = null;
		patterns.removeIf(p -> p == null || p.name == null);
		for (Pattern p : patterns) p.steps = clean(p.steps);
		if (defaultPattern == null) defaultPattern = "";
		for (Pattern p : patterns) {
			if (p.name.equals(defaultPattern)) steps = copy(p.steps);
		}
	}

	private static List<Pattern> examples() {
		List<Step> blink = new ArrayList<>();
		blink.add(new Step(false, Engine.ALL, 150));
		blink.add(new Step(true, Engine.ALL, 1500));
		List<Step> wave = new ArrayList<>();
		for (int i = 0; i < Engine.PARTS.length; i++) wave.add(new Step(false, i, 150));
		for (int i = 0; i < Engine.PARTS.length; i++) wave.add(new Step(true, i, 150));
		List<Step> heart = new ArrayList<>();
		heart.add(new Step(false, Engine.ALL, 120));
		heart.add(new Step(true, Engine.ALL, 150));
		heart.add(new Step(false, Engine.ALL, 120));
		heart.add(new Step(true, Engine.ALL, 900));
		List<Pattern> list = new ArrayList<>();
		list.add(new Pattern("Blink", blink));
		list.add(new Pattern("Wave", wave));
		list.add(new Pattern("Heartbeat", heart));
		return list;
	}

	static List<Step> clean(List<Step> list) {
		if (list == null) return new ArrayList<>();
		list.removeIf(s -> s == null || s.part < 0 || s.part > Engine.ALL);
		for (Step s : list) s.ms = Math.max(100, Math.min(5000, s.ms));
		return list;
	}

	/** A separate copy, so editing the current steps never changes a saved slot. */
	public static List<Step> copy(List<Step> list) {
		List<Step> out = new ArrayList<>();
		for (Step s : list) out.add(new Step(s.show, s.part, s.ms));
		return out;
	}

	/** Copies what a profile holds. Values are checked, as profiles can be imported. */
	public void copySettings(Config from) {
		intervals = Arrays.copyOf(from.intervals == null ? new int[0] : from.intervals, Engine.PARTS.length);
		for (int i = 0; i < intervals.length; i++) {
			if (intervals[i] != 0) intervals[i] = Math.max(100, Math.min(5000, intervals[i]));
		}
		steps = clean(from.steps == null ? null : copy(from.steps));
		mode = from.mode;
		tempo = from.tempo;
		resumeTimers = from.resumeTimers;
		randomTiming = from.randomTiming;
		pauseSneaking = from.pauseSneaking;
		hud = from.hud;
		hudPlace = from.hudPlace;
		copyFormat = from.copyFormat;
		effect = from.effect;
		hudScale = from.hudScale;
		hudOpacity = from.hudOpacity;
		hudColor = from.hudColor == null ? "FFFFFF" : from.hudColor;
		hudText = from.hudText == null ? "{mode}  {count}" : from.hudText;
		customAccent = from.customAccent == null ? "" : from.customAccent;
		blinkMs = from.blinkMs;
		randomMin = from.randomMin;
		randomMax = from.randomMax;
		syncParts = from.syncParts;
		accent = from.accent;
		theme = from.theme;
		size = from.size;
		dim = from.dim;
		buttonCorner = from.buttonCorner;
		roundCorners = from.roundCorners;
		showIcons = from.showIcons;
		titleButton = from.titleButton;
		pauseButton = from.pauseButton;
	}

	/** Reads "FF8800" or "#FF8800" as a solid colour. */
	public static int color(String hex, int fallback) {
		String digits = hex.startsWith("#") ? hex.substring(1) : hex;
		if (!digits.matches("[0-9a-fA-F]{6}")) return fallback;
		return 0xFF000000 | Integer.parseInt(digits, 16);
	}

	public void resetLooks() {
		Config fresh = new Config();
		accent = fresh.accent;
		theme = fresh.theme;
		size = fresh.size;
		dim = fresh.dim;
		buttonCorner = fresh.buttonCorner;
		roundCorners = fresh.roundCorners;
		showIcons = fresh.showIcons;
		titleButton = fresh.titleButton;
		pauseButton = fresh.pauseButton;
		effect = fresh.effect;
		hudScale = fresh.hudScale;
		hudOpacity = fresh.hudOpacity;
		hudColor = fresh.hudColor;
		hudText = fresh.hudText;
		customAccent = fresh.customAccent;
	}

	public void save() {
		try {
			if (server == null) {
				Files.writeString(path(), GSON.toJson(this));
				return;
			}
			// On a server with its own settings: keep the shared file as it was, apart from saved data.
			Config out = duplicate(this);
			out.take(shared);
			Files.writeString(path(), GSON.toJson(out));
			Map<String, Config> all = servers();
			all.put(server, duplicate(this));
			writeServers(all);
		} catch (IOException | RuntimeException e) {
			System.err.println("[Toolbox] Could not save config: " + e);
		}
	}

	public String scoreMode() {
		return !scoreForced ? "Default size" : scoreStretch ? "Fill my box" : "Fit my box";
	}

	public void nextScoreMode() {
		if (!scoreForced) {
			scoreForced = true;
			scoreStretch = true;
		} else if (scoreStretch) {
			scoreStretch = false;
		} else {
			scoreForced = false;
			scoreScale = 100;
		}
	}

	// ---- Named saves of every setting ----

	private static Path savesPath() {
		return path().resolveSibling("layerblinker-saves.json");
	}

	public List<String> savedNames() {
		return read(savesPath()).keySet().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
	}

	public void saveAs(String name) {
		Map<String, Config> all = read(savesPath());
		all.put(name, duplicate(this));
		write(savesPath(), all);
	}

	public void loadSave(String name) {
		Config saved = read(savesPath()).get(name);
		if (saved == null) return;
		saved.repair();
		take(saved);
		save();
	}

	public void deleteSave(String name) {
		Map<String, Config> all = read(savesPath());
		all.remove(name);
		write(savesPath(), all);
	}

	// ---- Settings for one server only ----

	/** Saved things that every server shares; everything else can differ between servers. */
	private static final Set<String> EVERYWHERE = Set.of("snippets", "waypoints", "profiles", "servers", "previous",
			"slots", "patterns", "defaultPattern", "stickyText", "seenEffects", "version");

	private transient String server; // set while this server's own settings are in use
	private transient Config shared; // what to go back to afterwards

	public boolean separateHere() {
		return server != null;
	}

	/** Called on joining a server; uses its own settings if it has any. */
	public void enterServer(String address) {
		leaveServer();
		if (address == null) return;
		Config own = servers().get(address);
		if (own == null) return;
		own.repair();
		shared = duplicate(this);
		take(own);
		server = address;
	}

	public void leaveServer() {
		if (server == null) return;
		save();
		take(shared);
		server = null;
		shared = null;
	}

	/** Starts a copy of the current settings that only this server uses. */
	public void separate(String address) {
		if (address == null || server != null) return;
		shared = duplicate(this);
		server = address;
		save();
	}

	/** Deletes this server's own settings and goes back to the shared ones. */
	public void removeSeparate() {
		if (server == null) return;
		Map<String, Config> all = servers();
		all.remove(server);
		writeServers(all);
		take(shared);
		server = null;
		shared = null;
		save();
	}

	private static Config duplicate(Config from) {
		return GSON.fromJson(GSON.toJson(from), Config.class);
	}

	/** Copies every setting that can differ between servers. */
	private void take(Config from) {
		Config copy = duplicate(from);
		for (Field field : Config.class.getDeclaredFields()) {
			int kind = field.getModifiers();
			if (Modifier.isStatic(kind) || Modifier.isTransient(kind) || EVERYWHERE.contains(field.getName())) continue;
			try {
				field.set(this, field.get(copy));
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	private static Path serversPath() {
		return path().resolveSibling("layerblinker-servers.json");
	}

	private static Map<String, Config> servers() {
		return read(serversPath());
	}

	private static void writeServers(Map<String, Config> all) {
		write(serversPath(), all);
	}

	/** A file of named settings: used for both servers and saves. */
	private static Map<String, Config> read(Path from) {
		Map<String, Config> all = new HashMap<>();
		try {
			if (Files.exists(from)) {
				ServerFile file = GSON.fromJson(Files.readString(from), ServerFile.class);
				if (file != null && file.servers != null) all.putAll(file.servers);
				all.values().removeIf(value -> value == null);
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Toolbox] Could not read " + from.getFileName() + ": " + e);
		}
		return all;
	}

	private static void write(Path to, Map<String, Config> all) {
		ServerFile file = new ServerFile();
		file.servers = all;
		try {
			Files.writeString(to, GSON.toJson(file));
		} catch (IOException e) {
			System.err.println("[Toolbox] Could not save " + to.getFileName() + ": " + e);
		}
	}

	private static final class ServerFile {
		Map<String, Config> servers;
	}
}
