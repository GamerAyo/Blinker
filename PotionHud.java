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
		return config.potionMini ? 22 : config.potionNames ? 112 : 58;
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

	private static void draw(GuiGraphicsExtractor g, Config config, List<Effect> effects) {
		Minecraft client = Minecraft.getInstance();
		int alpha = config.potionAlpha * 255 / 100;
		int w = cellWidth(config);
		for (int i = 0; i < effects.size(); i++) {
			Effect effect = effects.get(i);
			int x = config.potionHorizontal ? i * (w + config.potionGap) : 0;
			int y = config.potionHorizontal ? 0 : i * (22 + config.potionGap);
			g.fill(x, y, x + w, y + 22, (alpha * 9 / 16) << 24);
			int colon = effect.id().indexOf(':');
			Identifier sprite = Identifier.fromNamespaceAndPath(effect.id().substring(0, colon),
					"mob_effect/" + effect.id().substring(colon + 1));
			g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x + 2, y + 2, 18, 18, Math.max(16, alpha) << 24 | 0xFFFFFF);
			if (config.potionLevels && effect.level() > 0) {
				String level = Integer.toString(effect.level() + 1);
				g.text(client.font, level, x + 21 - client.font.width(level), y + 1, 0xFFFFFFFF, true);
			}
			int seconds = effect.ticks() / 20;
			// The last ten seconds flash red.
			boolean ending = !effect.endless() && seconds < 10 && System.currentTimeMillis() % 800 < 400;
			int color = ending ? 0xFFFF5555 : 0xFFFFFFFF;
			if (config.potionMini) {
				int full = Math.max(1, config.potionBar) * 20;
				int length = effect.endless() ? 18 : (int) Math.min(18, Math.max(1, effect.ticks() * 18L / full));
				g.fill(x + 2, y + 20, x + 20, y + 21, 0xFF000000);
				g.fill(x + 2, y + 20, x + 2 + length, y + 21, ending ? 0xFFFF5555 : 0xFF55FF55);
				continue;
			}
			String time = effect.endless() ? "\u221e"
					: String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
			if (config.potionNames) {
				String level = effect.level() > 0 && effect.level() < ROMAN.length ? " " + ROMAN[effect.level()] : "";
				g.text(client.font, name(effect.id()) + level, x + 23, y + 3, 0xFFFFFFFF, true);
				g.text(client.font, time, x + 23, y + 13, color, true);
			} else {
				g.text(client.font, time, x + 25, y + 7, color, true);
			}
		}
	}
}
