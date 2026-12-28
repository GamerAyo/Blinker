package dev.layerblinker.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.layerblinker.Config;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws your own first-person hands the way you set them. Only changes what you see. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HandRendererMixin {
	private static final String ARM_WITH_ITEM = "submitArmWithItem";
	private static final String ITEM = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V";
	private static final String ARM = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IFFLnet/minecraft/world/entity/HumanoidArm;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;)V";

	@Inject(method = ARM_WITH_ITEM, at = {@At(value = "INVOKE", target = ITEM), @At(value = "INVOKE", target = ARM)}, require = 0)
	private void toolbox$move(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState renderState, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float armHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		Config config = Config.current;
		if (config == null) return;
		pose.pushPose();
		if (config.lowShield && stack.is(Items.SHIELD)) pose.translate(0f, -0.8f * config.shieldLow / 100f, 0f);
		if (!config.handView) return;
		int[] set = hand == InteractionHand.MAIN_HAND ? config.mainHand : config.offHand;
		pose.translate(set[1] / 100f, set[2] / 100f, set[3] / 100f);
		pose.rotate(Axis.XP.rotationDegrees(set[4]));
		pose.rotate(Axis.YP.rotationDegrees(set[5]));
		pose.rotate(Axis.ZP.rotationDegrees(set[6]));
		float scale = set[0] / 100f;
		pose.scale(scale, scale, scale);
	}

	@Inject(method = ARM_WITH_ITEM, at = {@At(value = "INVOKE", target = ITEM, shift = At.Shift.AFTER), @At(value = "INVOKE", target = ARM, shift = At.Shift.AFTER)}, require = 0)
	private void toolbox$restore(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState renderState, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float armHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (Config.current != null) pose.popPose();
	}

	/** The third decimal argument is how far through a swing the hand is. */
	@ModifyVariable(method = ARM_WITH_ITEM, at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
	private float toolbox$noSwing(float attack) {
		return Config.current != null && Config.current.noSwing ? 0f : attack;
	}

	@Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true, require = 0)
	private void toolbox$hideArm(CallbackInfo ci) {
		if (Config.current != null && Config.current.hideArm) ci.cancel();
	}

	@Inject(method = "applyEatTransform", at = @At("HEAD"), cancellable = true, require = 0)
	private void toolbox$stillEating(CallbackInfo ci) {
		if (Config.current != null && Config.current.stillEat) ci.cancel();
	}
}
