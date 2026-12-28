package dev.layerblinker.mixin;

import dev.layerblinker.Freelook;
import dev.layerblinker.Zoom;

import net.minecraft.client.Camera;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true, require = 0)
	private void toolbox$zoom(CallbackInfoReturnable<Float> callback) {
		double factor = Zoom.factor();
		if (factor > 1.001) callback.setReturnValue((float) (callback.getReturnValue() / factor));
	}

	private static final String ROTATE = "Lnet/minecraft/client/Camera;setRotation(FF)V";

	@ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = ROTATE), index = 0, require = 0)
	private float toolbox$freelookYaw(float yaw) {
		return Freelook.yaw(yaw);
	}

	@ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = ROTATE), index = 1, require = 0)
	private float toolbox$freelookPitch(float pitch) {
		return Freelook.pitch(pitch);
	}
}
