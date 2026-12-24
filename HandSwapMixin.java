package dev.layerblinker.mixin;

import dev.layerblinker.Config;

import net.minecraft.client.player.FirstPersonHandsAndItems;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FirstPersonHandsAndItems.class)
public abstract class HandSwapMixin {
	@Inject(method = "shouldInstantlyReplaceVisibleItem", at = @At("RETURN"), cancellable = true, require = 0)
	private void toolbox$noSwapAnimation(CallbackInfoReturnable<Boolean> callback) {
		if (Config.current != null && Config.current.noEquip) callback.setReturnValue(true);
	}
}
