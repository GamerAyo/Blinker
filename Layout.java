package dev.layerblinker;

import net.minecraft.client.Minecraft;

/** Where everything on screen sits and how big it is, so all of it can be dragged and resized the same way. */
final class Layout {
	static final int SCORE = Overlays.COUNT;
	static final int PICK = SCORE + 1;
	static final int DROP = SCORE + 2;
	static final int INDICATOR = SCORE + 3;
	static final int DURABILITY = SCORE + 4;
	static final int TOTAL = SCORE + 5;
	static final int PEEK = SCORE + 6;
	static final int POTIONS = SCORE + 7;
	static final int INVENTORY = SCORE + 8;
	static final int PIECE = SCORE + 9; // eight armor pieces, when placed one by one
	static final int ALL = PIECE + 8;

	static final String DURABILITY_SAMPLE = "Low durability: Diamond Pickaxe (12 left)";

	private Layout() { }

	static boolean on(Config config, int id) {
		if (id >= PIECE) return config.armor && !config.armorMoveAll && ArmorHud.enabled(config, id - PIECE);
		if (id == Overlays.ARMOR) return config.armor && config.armorMoveAll;
		return switch (id - SCORE) {
			case 7 -> config.potions;
			case 8 -> config.invHud;
			case 0 -> config.scoreboard;
			case 1 -> config.pickups;
			case 2 -> config.drops;
			case 3 -> config.hud;
			case 4 -> config.duraWarn;
			case 5 -> config.itemTotal;
			case 6 -> config.enderLook || config.holderPeek;
			default -> Overlays.shown(config, id);
		};
	}

	/** Width in percent. An item follows the general setting until you resize it yourself. */
	static int scaleX(Config config, int id) {
		if (config.sizes[id] > 0) return config.sizes[id];
		if (id == Overlays.ARMOR || id >= PIECE) return config.armorScale;
		if (id == INDICATOR) return config.hudScale;
		if (id == PEEK) return 75;
		if (id == DURABILITY || id == TOTAL || id == POTIONS || id == INVENTORY) return 100;
		return config.textScale;
	}

	static int scaleY(Config config, int id) {
		return config.sizesY[id] > 0 ? config.sizesY[id] : scaleX(config, id);
	}

	/** {x, y, width, height} on a screen of this size. */
	static int[] box(Config config, int id, int screenW, int screenH, boolean preview) {
		if (id < SCORE) return Overlays.box(config, id, screenW, screenH, preview);
		if (id == SCORE) return score(config, screenW, screenH);
		if (id == PICK || id == DROP) return Notifier.box(config, id == DROP, screenW, screenH);

		Minecraft client = Minecraft.getInstance();
		int w;
		int h;
		if (id == INDICATOR) {
			w = client.font.width(config.hudText.replace("{mode}", "Blinking").replace("{count}", "7/7")) + 8;
			h = 12;
		} else if (id == DURABILITY) {
			w = client.font.width(DURABILITY_SAMPLE);
			h = 10;
		} else if (id == TOTAL) {
			w = client.font.width("x1728");
			h = 10;
		} else if (id == POTIONS) {
			int[] size = PotionHud.size(config, preview);
			w = size[0];
			h = size[1];
		} else if (id == INVENTORY) {
			int[] size = InventoryHud.size(config);
			w = size[0];
			h = size[1];
		} else if (id >= PIECE) {
			w = ArmorHud.cellWidth(config);
			h = 18;
		} else {
			w = 170;
			h = 72;
		}
		w = Math.round(w * scaleX(config, id) / 100f);
		h = Math.round(h * scaleY(config, id) / 100f);

		int i = id - INDICATOR;
		if (config.posX[i] >= 0) {
			return new int[] {config.posX[i] * Math.max(0, screenW - w) / 1000,
					config.posY[i] * Math.max(0, screenH - h) / 1000, w, h};
		}
		// Not moved yet: the usual place.
		if (id == INDICATOR) {
			int place = Math.floorMod(config.hudPlace, Extras.HUD_PLACES.length);
			return new int[] {place % 2 == 0 ? 4 : screenW - w - 4, place < 2 ? 4 : screenH - 64, w, h};
		}
		if (id == DURABILITY) return new int[] {(screenW - w) / 2, screenH - 72, w, h};
		if (id == TOTAL) return new int[] {screenW / 2 + 120, screenH - 14, w, h};
		if (id == POTIONS) return new int[] {screenW - w - 4, 4, w, h};
		if (id == INVENTORY) return new int[] {4, screenH - h - 4, w, h};
		if (id >= PIECE) return new int[] {screenW - w - 4, Math.max(0, screenH / 2 - 80 + (id - PIECE) * 20), w, h};
		return new int[] {screenW / 2 + 14, screenH / 2 - 32, w, h};
	}

	/** The scoreboard's box: the one you set, or else wherever it is drawn now. */
	private static int[] score(Config config, int screenW, int screenH) {
		if (config.scoreFit && !config.scoreForced && ScoreSize.natural() != null) {
			// Your place, the server's own size.
			int[] size = ScoreSize.steady();
			int w = Math.round(size[0] * config.scoreScale / 100f);
			int h = Math.round(size[1] * config.scoreScale / 100f);
			return new int[] {config.scoreBoxX * Math.max(0, screenW - w) / 1000,
					config.scoreBoxY * Math.max(0, screenH - h) / 1000, w, h};
		}
		if (config.scoreFit) {
			int w = Math.min(config.scoreW, screenW);
			int h = Math.min(config.scoreH, screenH);
			return new int[] {config.scoreBoxX * (screenW - w) / 1000, config.scoreBoxY * (screenH - h) / 1000, w, h};
		}
		int[] at = ScoreSize.natural();
		if (at == null) return new int[] {screenW - 92, screenH / 2 - 35, 90, 70};
		float s = config.scoreScale / 100f;
		float x = screenW + config.scoreX * screenW / 1000f + (at[0] - screenW) * s;
		float y = screenH / 2f + config.scoreY * screenH / 1000f + (at[1] - screenH / 2f) * s;
		return new int[] {Math.round(x), Math.round(y), Math.round(at[2] * s), Math.round(at[3] * s)};
	}

	/** Puts the top left corner here, keeping it on screen. */
	static void move(Config config, int id, double x, double y, int screenW, int screenH) {
		if (id == SCORE) fix(config, screenW, screenH);
		int[] box = box(config, id, screenW, screenH, true);
		int px = share(x, screenW - box[2]);
		int py = share(y, screenH - box[3]);
		if (id < SCORE) {
			Overlays.move(config, id, px, py);
		} else if (id == SCORE) {
			config.scoreBoxX = px;
			config.scoreBoxY = py;
		} else if (id == PICK) {
			config.pickX = px;
			config.pickY = py;
		} else if (id == DROP) {
			config.dropX = px;
			config.dropY = py;
		} else {
			config.posX[id - INDICATOR] = px;
			config.posY[id - INDICATOR] = py;
		}
	}

	/**
	 * Resizes from how it was when the drag began, so rounding never builds up. The sides in hx and hy
	 * (-1 left or top, 1 right or bottom) are the ones being pulled; the opposite sides stay put.
	 */
	static void resize(Config config, int id, int[] start, int startX, int startY, int hx, int hy,
			double fx, double fy, int screenW, int screenH) {
		if (id == SCORE && !config.scoreForced) {
			// Not forced into a box: only bigger or smaller, never a different shape.
			fix(config, screenW, screenH);
			config.scoreScale = (int) Math.max(25, Math.min(400, Math.round(startX * (hx != 0 ? fx : fy))));
		} else if (id == SCORE) {
			fix(config, screenW, screenH);
			config.scoreW = (int) Math.max(30, Math.min(screenW, Math.round(start[2] * fx)));
			config.scoreH = (int) Math.max(20, Math.min(screenH, Math.round(start[3] * fy)));
		} else {
			config.sizes[id] = percent(startX * fx);
			config.sizesY[id] = percent(startY * fy);
		}
		int[] box = box(config, id, screenW, screenH, true);
		move(config, id, hx < 0 ? start[0] + start[2] - box[2] : start[0],
				hy < 0 ? start[1] + start[3] - box[3] : start[1], screenW, screenH);
	}

	private static int percent(double value) {
		return (int) Math.max(10, Math.min(1000, Math.round(value)));
	}

	/** One notch of the mouse wheel: both directions together, keeping the shape. */
	static void step(Config config, int id, int direction, int screenW, int screenH) {
		int[] box = box(config, id, screenW, screenH, true);
		int sx = id == SCORE ? config.scoreScale : scaleX(config, id);
		int sy = id == SCORE ? config.scoreScale : scaleY(config, id);
		double factor = even(id, box, sx, sy, direction > 0 ? 1.08 : 1 / 1.08, screenW, screenH);
		resize(config, id, box, sx, sy, 1, 1, factor, factor, screenW, screenH);
	}

	/** Limits a both-ways resize so that hitting a limit never changes the shape. */
	static double even(int id, int[] box, int sx, int sy, double factor, int screenW, int screenH) {
		double low;
		double high;
		if (id == SCORE) {
			low = Math.max(30.0 / Math.max(1, box[2]), 20.0 / Math.max(1, box[3]));
			high = Math.min((double) screenW / Math.max(1, box[2]), (double) screenH / Math.max(1, box[3]));
		} else {
			low = 10.0 / Math.min(sx, sy);
			high = 1000.0 / Math.max(sx, sy);
		}
		return Math.max(low, Math.min(high, factor));
	}

	/** Puts one thing back to its usual place and size. */
	static void reset(Config config, int id) {
		Config fresh = new Config();
		config.sizes[id] = 0;
		config.sizesY[id] = 0;
		if (id == Overlays.FPS) Overlays.move(config, id, fresh.fpsX, fresh.fpsY);
		else if (id == Overlays.PING) Overlays.move(config, id, fresh.pingX, fresh.pingY);
		else if (id == Overlays.ARMOR) Overlays.move(config, id, fresh.armorX, fresh.armorY);
		else if (id < SCORE) Overlays.move(config, id, fresh.extraX[id - 3], fresh.extraY[id - 3]);
		else if (id == SCORE) {
			config.scoreFit = false;
			config.scoreScale = 100;
			config.scoreX = 0;
			config.scoreY = 0;
		} else if (id == PICK) {
			config.pickX = fresh.pickX;
			config.pickY = fresh.pickY;
		} else if (id == DROP) {
			config.dropX = fresh.dropX;
			config.dropY = fresh.dropY;
		} else {
			config.posX[id - INDICATOR] = -1;
			config.posY[id - INDICATOR] = -1;
		}
	}

	/** From the first drag or resize, the scoreboard is kept to a box of your own. */
	private static void fix(Config config, int screenW, int screenH) {
		if (config.scoreFit) return;
		int[] box = score(config, screenW, screenH);
		config.scoreW = Math.max(30, box[2]);
		config.scoreH = Math.max(20, box[3]);
		config.scoreBoxX = share(box[0], screenW - config.scoreW);
		config.scoreBoxY = share(box[1], screenH - config.scoreH);
		config.scoreFit = true;
	}

	private static int share(double value, int room) {
		return room <= 0 ? 0 : (int) Math.max(0, Math.min(1000, Math.round(value * 1000 / room)));
	}
}
