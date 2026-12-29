package dev.layerblinker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

/** Your status effects with timers, where you want them. Takes the place of the game's own icons. */
final class PotionHud {
	private record Effect(String id, int level, int ticks, boolean endless) { }

	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	private PotionHud() { }

	static void register(Config config) {
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, original -> (g, delta) -> {
			if (!config.potions) {
				original.extractRenderState(g, delta);
				return;
			}
			Minecraft client = Minecraft.getInstance();
			if (client.player == null || client.gui.screen() instanceof HudEditScreen
					|| (client.debugEntries.isOverlayVisible() && !config.potionDebug)) return;
			List<Effect> effects = effects(config);
			if (effects.isEmpty()) return;
			int[] box = Layout.box(config, Layout.POTIONS, g.guiWidth(), g.guiHeight(), false);
			g.pose().pushMatrix();
			g.pose().translate(box[0], box[1]);
			g.pose().scale(Layout.scaleX(config, Layout.POTIONS) / 100f, Layout.scaleY(config, Layout.POTIONS) / 100f);
			draw(g, config, effects);
			g.pose().popMatrix();
		});
	}

	private static List<Effect> effects(Config config) {
		List<Effect> list = new ArrayList<>();
		var player = Minecraft.getInstance().player;
		if (player == null) return list;
		for (MobEffectInstance effect : player.getActiveEffects()) {
			String id = effect.getEffect().unwrapKey().map(key -> key.identifier().toString()).orElse(null);
			if (id == null) continue;
			if (!config.seenEffects.contains(id)) config.seenEffects.add(id);
			if (config.hiddenEffects.contains(id) || (!effect.showIcon() && !config.potionHidden)) continue;
			list.add(new Effect(id, effect.getAmplifier(), effect.getDuration(), effect.isInfiniteDuration()));
		}
		list.sort(Comparator.comparing(Effect::id));
		return list;
	}

	/** Two made-up effects, so there's something to drag in the editor. */
	private static List<Effect> shownOrSample(Config config, boolean preview) {
		List<Effect> effects = effects(config);
		if (effects.isEmpty() && preview) {
			effects.add(new Effect("minecraft:speed", 1, 260, false));
			effects.add(new Effect("minecraft:strength", 0, 1800, false));
		}
		return effects;
	}

	static String name(String id) {
		return Component.translatable("effect." + id.replace(':', '.')).getString();
	}

	private static int cellWidth(Config config) {
		return config.potionMini ? 22 : config.potionNames ? 114 : 63;
	}

	/** {width, height} before scaling. */
	static int[] size(Config config, boolean preview) {
		int count = Math.max(1, shownOrSample(config, preview).size());
		int w = cellWidth(config);
		int h = 22;
		int gap = config.potionGap;
		return config.potionHorizontal ? new int[] {count * w + gap * (count - 1), h}
				: new int[] {w, count * h + gap * (count - 1)};
	}

	static void sample(GuiGraphicsExtractor g, Config config) {
		draw(g, config, shownOrSample(config, true));
	}

	private static int fade(int color, int alpha) {
		return alpha << 24 | (color & 0xFFFFFF);
	}

	/** A dark box with rounded corners for the icon. */
	private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int alpha) {
		g.fill(x + 1, y, x + w - 1, y + 1, fade(0x000000, alpha));
		g.fill(x + 1, y + h - 1, x + w - 1, y + h, fade(0x000000, alpha));
		g.fill(x, y + 1, x + 1, y + h - 1, fade(0x000000, alpha));
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, fade(0x000000, alpha));
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fade(0x4A4A4A, alpha));
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fade(0x1C1C1C, alpha));
	}

	/** A raised grey box, like a button, for the timer. */
	private static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int alpha) {
		g.fill(x + 1, y, x + w - 1, y + h, fade(0x000000, alpha));
		g.fill(x, y + 1, x + w, y + h - 1, fade(0x000000, alpha));
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fade(0xBDBDBD, alpha));
		g.fill(x + 2, y + 2, x + w - 1, y + h - 1, fade(0x555555, alpha));
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fade(0x8B8B8B, alpha));
	}

	private static void draw(GuiGraphicsExtractor g, Config config, List<Effect> effects) {
		Minecraft client = Minecraft.getInstance();
		int alpha = config.potionAlpha * 255 / 100;
		boolean back = config.potionBack && config.backgrounds;
		int w = cellWidth(config);
		for (int i = 0; i < effects.size(); i++) {
			Effect effect = effects.get(i);
			int x = config.potionHorizontal ? i * (w + config.potionGap) : 0;
			int y = config.potionHorizontal ? 0 : i * (22 + config.potionGap);
			if (back) frame(g, x, y, 22, 22, alpha);
			int colon = effect.id().indexOf(':');
			Identifier sprite = Identifier.fromNamespaceAndPath(effect.id().substring(0, colon),
					"mob_effect/" + effect.id().substring(colon + 1));
			g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x + 2, y + 2, 18, 18, fade(0xFFFFFF, Math.max(16, alpha)));
			if (config.potionLevels && effect.level() > 0) {
				String level = Integer.toString(effect.level() + 1);
				g.text(client.font, level, x + 22 - client.font.width(level), y, 0xFFFFFFFF, true);
			}
			int seconds = effect.ticks() / 20;
			// The last ten seconds flash red.
			boolean ending = !effect.endless() && seconds < 10 && System.currentTimeMillis() % 800 < 400;
			int color = ending ? 0xFFFF5555 : 0xFFFFFFFF;
			if (config.potionMini) {
				// A bar up the right side that drains, turning from green to red.
				double left = effect.endless() ? 1 : Math.min(1, effect.ticks() / (Math.max(1, config.potionBar) * 20.0));
				int length = (int) Math.max(1, Math.round(16 * left));
				int tint = 0xFF000000 | (int) (255 * Math.min(1, 2 - 2 * left)) << 16 | (int) (255 * Math.min(1, 2 * left)) << 8;
				g.fill(x + 19, y + 4, x + 21, y + 20, 0xFF000000);
				g.fill(x + 19, y + 20 - length, x + 21, y + 20, tint);
				continue;
			}
			String time = effect.endless() ? "\u221e"
					: String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
			if (config.potionNames) {
				String level = effect.level() > 0 && effect.level() < ROMAN.length ? " " + ROMAN[effect.level()] : "";
				if (back) plate(g, x + 23, y, w - 23, 22, alpha);
				g.text(client.font, name(effect.id()) + level, x + 27, y + 3, 0xFFFFFFFF, true);
				g.text(client.font, time, x + 27, y + 12, color, true);
			} else {
				if (back) plate(g, x + 23, y + 2, w - 23, 18, alpha);
				g.centeredText(client.font, time, x + 23 + (w - 23) / 2, y + 7, color);
			}
		}
	}
}
