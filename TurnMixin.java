package dev.layerblinker.mixin;

import dev.layerblinker.Freelook;
import dev.layerblinker.Zoom;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Slows the mouse while zoomed, and gives it to the camera during freelook. */
@Mixin(Entity.class)
public abstract class TurnMixin {
	@ModifyVariable(method = "turn(DD)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private double toolbox$yaw(double amount) {
		return (Object) this instanceof LocalPlayer ? amount * Zoom.mouseScale() : amount;
	}

	@ModifyVariable(method = "turn(DD)V", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
	private double toolbox$pitch(double amount) {
		return (Object) this instanceof LocalPlayer ? amount * Zoom.mouseScale() : amount;
	}

	@Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void toolbox$freelook(double x, double y, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer && Freelook.turn(x, y)) ci.cancel();
	}
}
