package dev.layerblinker.mixin;

import dev.layerblinker.Config;

import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a loaded server pack be moved in the Resource Packs screen like any other.
 * It stays loaded; only its priority is yours to choose.
 */
@Mixin(Pack.class)
public abstract class PackMixin {
	@Inject(method = "isFixedPosition", at = @At("RETURN"), cancellable = true, require = 0)
	private void toolbox$movableServerPack(CallbackInfoReturnable<Boolean> callback) {
		if (Config.current != null && Config.current.movablePacks
				&& ((Pack) (Object) this).getPackSource() == PackSource.SERVER) callback.setReturnValue(false);
	}
}
