package dev.layerblinker.mixin;

import dev.layerblinker.Config;

import net.minecraft.client.renderer.GameRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hand-only bobbing: the camera stays still and your hands bob by as much as you choose.
 * The game bobs twice each frame, once for the world and once for the hands.
 */
@Mixin(GameRenderer.class)
public abstract class BobMixin {
	private static final String TRANSLATE = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V";
	private static final String TURN = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;";

	@Unique
	private boolean toolbox$hands;

	@Inject(method = "renderItemInHand", at = @At("HEAD"), require = 0)
	private void toolbox$handsStart(CallbackInfo ci) {
		toolbox$hands = true;
	}

	@Inject(method = "renderItemInHand", at = @At("RETURN"), require = 0)
	private void toolbox$handsEnd(CallbackInfo ci) {
		toolbox$hands = false;
	}

	@Inject(method = "bobView", at = @At("HEAD"), cancellable = true, require = 0)
	private void toolbox$stillCamera(CallbackInfo ci) {
		if (!toolbox$hands && Config.current != null && Config.current.handBobOnly) ci.cancel();
	}

	@ModifyArg(method = "bobView", at = @At(value = "INVOKE", target = TRANSLATE), index = 0, require = 0)
	private float toolbox$sway(float amount) {
		return toolbox$scale(amount);
	}

	@ModifyArg(method = "bobView", at = @At(value = "INVOKE", target = TRANSLATE), index = 1, require = 0)
	private float toolbox$lift(float amount) {
		return toolbox$scale(amount);
	}

	@ModifyArg(method = "bobView", at = @At(value = "INVOKE", target = TURN), require = 0)
	private float toolbox$turn(float degrees) {
		return toolbox$scale(degrees);
	}

	@Unique
	private float toolbox$scale(float value) {
		Config config = Config.current;
		return toolbox$hands && config != null && config.handBobOnly ? value * config.handBob / 100f : value;
	}
}
