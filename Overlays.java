package dev.layerblinker;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

/** FPS, ping, armor status, the crosshair and the scoreboard. */
public final class Overlays {
	public static final String[] COLORS = {"White", "Green", "Cyan", "Red", "Yellow", "Pink"};
	private static final int[] ARGB = {0xFFFFFFFF, 0xFF4CFF4C, 0xFF3DF2FF, 0xFFFF4A4A, 0xFFFFE14A, 0xFFFF6BD6};
	public static final String[] SHAPES = {"Cross", "Dot", "Square", "Circle", "T shape", "My drawing"};
	public static final String[] ARMOR_TEXT = {"Uses left", "Percent", "Bar", "Icons only"};
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	public static final int DRAWN = 5;
	public static final String[] EXTRA_NAMES = {"Coordinates", "Direction", "Clicks per second", "Clock", "Speed", "Memory", "Server"};

	/** Everything you can drag around: these three, then the extras. */
	public static final int FPS = 0;
	public static final int PING = 1;
	public static final int ARMOR = 2;
	public static final int COUNT = 3 + Config.EXTRAS;

	private static final List<Long> left = new ArrayList<>();
	private static final List<Long> right = new ArrayList<>();
	private static boolean leftWas;
	private static boolean rightWas;
	private static double lastX;
	private static double lastZ;
	private static double speed;
	private static int lowFps;
	private static int nextLowFps = Integer.MAX_VALUE;
	private static long lowSince;

	private Overlays() { }

	public static int color(int index) {
		return ARGB[Math.floorMod(index, ARGB.length)];
	}

	public static void register(Config config) {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) return;
			double x = client.player.getX();
			double z = client.player.getZ();
			// Blocks moved in one tick, as blocks per second. Teleports are ignored.
			double moved = Math.hypot(x - lastX, z - lastZ) * 20;
			speed = moved > 200 ? 0 : speed * 0.5 + moved * 0.5;
			lastX = x;
			lastZ = z;
		});
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("layerblinker", "overlays"), (g, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null || client.debugEntries.isOverlayVisible()
					|| client.gui.screen() instanceof HudEditScreen) return;
			sample(client);
			for (int i = 0; i < COUNT; i++) {
				if (shown(config, i)) draw(g, config, i, false);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (!config.crosshair || client.debugEntries.isOverlayVisible()) {
				original.extractRenderState(g, delta);
			} else if (client.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON) {
				boolean mob = config.chHit && client.hitResult instanceof EntityHitResult hit
						&& hit.getEntity() instanceof LivingEntity living && living.isAlive()
					&& inReach(client, hit);
				crosshair(g, config, g.guiWidth() / 2, g.guiHeight() / 2, mob);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (g, delta) -> {
			if (!config.scoreboard) return;
			float scale = config.scoreScale / 100f;
			// The scoreboard sits at the middle of the right edge, so it is scaled around that point.
			g.pose().pushMatrix();
			g.pose().translate(g.guiWidth() + config.scoreX * g.guiWidth() / 1000f,
					g.guiHeight() / 2f + config.scoreY * g.guiHeight() / 1000f);
			g.pose().scale(scale, scale);
			g.pose().translate(-g.guiWidth(), -g.guiHeight() / 2f);
			original.extractRenderState(g, delta);
			g.pose().popMatrix();
		});
	}

	/**
	 * Uses your real reach, which a server can change. Spears reach further than the normal
	 * value, so for those the game's own target is trusted.
	 */
	private static boolean inReach(Minecraft client, EntityHitResult hit) {
		if (client.player.getMainHandItem().getItem().toString().contains("spear")) return true;
		return client.player.getEyePosition().distanceTo(hit.getLocation()) <= client.player.entityInteractionRange() + 0.001;
	}

	public static boolean shown(Config config, int id) {
		return id == FPS ? config.fps : id == PING ? config.ping : id == ARMOR ? config.armor : config.extraOn[id - 3];
	}

	public static void toggle(Config config, int id) {
		if (id == FPS) config.fps = !config.fps;
		else if (id == PING) config.ping = !config.ping;
		else if (id == ARMOR) config.armor = !config.armor;
		else config.extraOn[id - 3] = !config.extraOn[id - 3];
	}

	public static void move(Config config, int id, int x, int y) {
		if (id == FPS) { config.fpsX = x; config.fpsY = y; }
		else if (id == PING) { config.pingX = x; config.pingY = y; }
		else if (id == ARMOR) { config.armorX = x; config.armorY = y; }
		else { config.extraX[id - 3] = x; config.extraY[id - 3] = y; }
	}

	/** Once a frame: counts new mouse presses and keeps the lowest recent FPS. */
	private static void sample(Minecraft client) {
		long now = System.currentTimeMillis();
		boolean attack = client.options.keyAttack.isDown();
		boolean use = client.options.keyUse.isDown();
		if (attack && !leftWas) left.add(now);
		if (use && !rightWas) right.add(now);
		leftWas = attack;
		rightWas = use;
		left.removeIf(time -> now - time > 1000);
		right.removeIf(time -> now - time > 1000);
		int fps = client.getFps();
		if (fps > 0) nextLowFps = Math.min(nextLowFps, fps);
		if (now - lowSince > 5000) {
			lowFps = nextLowFps == Integer.MAX_VALUE ? fps : nextLowFps;
			nextLowFps = Integer.MAX_VALUE;
			lowSince = now;
		}
	}

	/** {x, y, width, height} on screen. Positions are kept as a share of the screen, so they survive resizing. */
	public static int[] box(Config config, int id, int screenW, int screenH, boolean preview) {
		float scale = (id == ARMOR ? config.armorScale : config.textScale) / 100f;
		int w;
		int h;
		if (id == ARMOR) {
			int count = Math.max(1, armorItems(config, preview).size());
			int cell = cellWidth(config);
			w = Math.round((config.armorVertical ? cell : cell * count) * scale);
			h = Math.round((config.armorVertical ? 18 * count : 18) * scale);
		} else {
			w = Math.round((Minecraft.getInstance().font.width(text(config, id)) + 8) * scale);
			h = Math.round(12 * scale);
		}
		int px = id == FPS ? config.fpsX : id == PING ? config.pingX : id == ARMOR ? config.armorX : config.extraX[id - 3];
		int py = id == FPS ? config.fpsY : id == PING ? config.pingY : id == ARMOR ? config.armorY : config.extraY[id - 3];
		return new int[] {px * Math.max(0, screenW - w) / 1000, py * Math.max(0, screenH - h) / 1000, w, h};
	}

	public static void draw(GuiGraphicsExtractor g, Config config, int id, boolean preview) {
		Minecraft client = Minecraft.getInstance();
		int[] box = box(config, id, g.guiWidth(), g.guiHeight(), preview);
		float scale = (id == ARMOR ? config.armorScale : config.textScale) / 100f;
		g.pose().pushMatrix();
		g.pose().translate(box[0], box[1]);
		g.pose().scale(scale, scale);
		if (id == ARMOR) {
			armor(g, config, preview);
		} else {
			String text = text(config, id);
			if (config.textBack) g.fill(0, 0, client.font.width(text) + 8, 12, 0x90000000);
			g.text(client.font, text, 4, 2, tint(config, id), true);
		}
		g.pose().popMatrix();
	}

	private static String text(Config config, int id) {
		Minecraft client = Minecraft.getInstance();
		if (id == FPS) return client.getFps() + " FPS" + (config.statDetail ? " (low " + lowFps + ")" : "");
		if (id == PING) {
			int ms = ping();
			String rating = ms < 80 ? "good" : ms < 150 ? "okay" : "bad";
			return ms + " ms" + (config.statDetail ? " (" + rating + ")" : "");
		}
		if (client.player == null) return EXTRA_NAMES[id - 3];
		return switch (id - 3) {
			case 0 -> {
				BlockPos pos = client.player.blockPosition();
				yield "XYZ " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
			}
			case 1 -> {
				// 0 degrees looks south; the axis shows which coordinate grows or shrinks ahead of you.
				String[] ways = {"South +Z", "West -X", "North -Z", "East +X"};
				yield ways[Math.floorMod(Math.round(client.player.getYRot() / 90f), 4)];
			}
			case 2 -> left.size() + " | " + right.size() + " CPS";
			case 3 -> LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"));
			case 4 -> String.format(Locale.ROOT, "%.1f blocks/s", speed);
			case 5 -> {
				Runtime run = Runtime.getRuntime();
				yield "RAM " + (run.totalMemory() - run.freeMemory()) / 1048576 + " / " + run.maxMemory() / 1048576 + " MB";
			}
			default -> client.getCurrentServer() == null ? "Singleplayer" : client.getCurrentServer().ip;
		};
	}

	private static int ping() {
		Minecraft client = Minecraft.getInstance();
		PlayerInfo info = client.getConnection() == null || client.player == null ? null
				: client.getConnection().getPlayerInfo(client.player.getUUID());
		return info == null ? 0 : info.getLatency();
	}

	/** Green, yellow or red for FPS and ping when that's switched on. */
	private static int tint(Config config, int id) {
		if (config.statColors && (id == FPS || id == PING)) {
			int value = id == FPS ? Minecraft.getInstance().getFps() : ping();
			boolean good = id == FPS ? value >= 60 : value < 80;
			boolean fine = id == FPS ? value >= 30 : value < 150;
			return good ? 0xFF4CFF4C : fine ? 0xFFFFE14A : 0xFFFF4A4A;
		}
		return color(config.textColor);
	}

	/** An entry may be empty: either "show empty slots" is on, or this is the editor preview. */
	private static List<ItemStack> armorItems(Config config, boolean preview) {
		List<ItemStack> items = new ArrayList<>();
		var player = Minecraft.getInstance().player;
		if (player != null) {
			if (config.armorHeld) add(items, config, player.getMainHandItem());
			for (EquipmentSlot slot : WORN) add(items, config, player.getItemBySlot(slot));
			if (config.armorOffhand) add(items, config, player.getOffhandItem());
		}
		if (preview && items.isEmpty()) {
			for (int i = 0; i < 4; i++) items.add(ItemStack.EMPTY);
		}
		if (config.armorReverse) java.util.Collections.reverse(items);
		return items;
	}

	private static void add(List<ItemStack> items, Config config, ItemStack stack) {
		if (!stack.isEmpty() || config.armorEmpty) items.add(stack);
	}

	private static int cellWidth(Config config) {
		return Math.floorMod(config.armorText, ARMOR_TEXT.length) < 2 ? 46 : 18;
	}

	private static void armor(GuiGraphicsExtractor g, Config config, boolean preview) {
		Minecraft client = Minecraft.getInstance();
		List<ItemStack> items = armorItems(config, preview);
		int style = Math.floorMod(config.armorText, ARMOR_TEXT.length);
		int cell = cellWidth(config);
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.get(i);
			int x = config.armorVertical ? 0 : i * cell;
			int y = config.armorVertical ? i * 18 : 0;
			if (config.armorBack) g.fill(x, y, x + cell - 1, y + 17, 0x90000000);
			if (stack.isEmpty()) continue;
			boolean textFirst = config.armorTextLeft && style < 2;
			int icon = textFirst ? x + cell - 17 : x + 1;
			g.item(stack, icon, y + 1);
			if (stack.getCount() > 1) g.itemDecorations(client.font, stack, icon, y + 1);
			if (!stack.isDamageableItem() || style == 3) continue;
			int left = stack.getMaxDamage() - stack.getDamageValue();
			int percent = left * 100 / Math.max(1, stack.getMaxDamage());
			int tint = !config.armorColor ? 0xFFFFFFFF : percent > 50 ? 0xFF4CFF4C : percent > 20 ? 0xFFFFE14A : 0xFFFF4A4A;
			if (style == 2) {
				g.fill(x + 2, y + 15, x + 16, y + 17, 0xFF000000);
				g.fill(x + 2, y + 15, x + 2 + 14 * percent / 100, y + 16, tint);
			} else {
				String text = style == 0 ? Integer.toString(left) : percent + "%";
				g.text(client.font, text, textFirst ? x + 2 : x + 20, y + 5, tint, true);
			}
		}
	}

	public static void crosshair(GuiGraphicsExtractor g, Config config, int cx, int cy, boolean mob) {
		int size = config.chSize;
		int gap = config.chGap;
		int t = config.chThick;
		int lo = -(t / 2);
		int hi = lo + t;
		List<int[]> parts = new ArrayList<>(); // {x1, y1, x2, y2} around the centre
		int shape = Math.floorMod(mob ? config.chHitShape : config.chShape, SHAPES.length);
		if (shape == DRAWN) {
			String pixels = mob ? config.chDrawHit : config.chDraw;
			int p = config.chPixel;
			int start = -(Config.GRID * p) / 2;
			for (int i = 0; i < pixels.length(); i++) {
				if (pixels.charAt(i) != '1') continue;
				int x = start + i % Config.GRID * p;
				int y = start + i / Config.GRID * p;
				parts.add(new int[] {x, y, x + p, y + p});
			}
		} else if (shape == 0 || shape == 4) {
			parts.add(new int[] {-gap - size, lo, -gap, hi});
			parts.add(new int[] {gap + 1, lo, gap + 1 + size, hi});
			parts.add(new int[] {lo, gap + 1, hi, gap + 1 + size});
			if (shape == 0) parts.add(new int[] {lo, -gap - size, hi, -gap});
		} else if (shape == 1) {
			int r = Math.max(1, size / 3);
			parts.add(new int[] {-r, -r, r + 1, r + 1});
		} else if (shape == 2) {
			int r = gap + size;
			parts.add(new int[] {-r, -r, r + 1, -r + t});
			parts.add(new int[] {-r, r + 1 - t, r + 1, r + 1});
			parts.add(new int[] {-r, -r + t, -r + t, r + 1 - t});
			parts.add(new int[] {r + 1 - t, -r + t, r + 1, r + 1 - t});
		} else {
			int r = gap + size;
			for (int a = 0; a < 360; a += 8) {
				int x = (int) Math.round(r * Math.cos(Math.toRadians(a)));
				int y = (int) Math.round(r * Math.sin(Math.toRadians(a)));
				parts.add(new int[] {x, y, x + t, y + t});
			}
		}
		if (config.chDot && shape != 1 && shape != DRAWN) parts.add(new int[] {lo, lo, hi, hi});
		float scale = config.chScale / 100f;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		if (config.chOutline) {
			for (int[] p : parts) g.fill(p[0] - 1, p[1] - 1, p[2] + 1, p[3] + 1, 0xFF000000);
		}
		for (int[] p : parts) g.fill(p[0], p[1], p[2], p[3], color(mob ? config.chHitColor : config.chColor));
		g.pose().popMatrix();
	}
}
