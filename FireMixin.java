package dev.layerblinker.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.layerblinker.Config;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the on-fire overlay lower on your screen. */
@Mixin(ScreenEffectRenderer.class)
public abstract class FireMixin {
	private static final String FIRE = "submitFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V";

	@Inject(method = FIRE, at = @At("HEAD"), require = 0)
	private static void toolbox$lower(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		pose.pushPose();
		Config config = Config.current;
		if (config != null && config.lowFire) pose.translate(0f, -0.6f * config.fireLow / 100f, 0f);
	}

	@Inject(method = FIRE, at = @At("RETURN"), require = 0)
	private static void toolbox$restore(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		pose.popPose();
	}
}
