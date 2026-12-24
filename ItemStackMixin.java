package dev.layerblinker.mixin;

import java.util.Optional;

import dev.layerblinker.Maps;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true, require = 0)
	private void toolbox$mapPreview(CallbackInfoReturnable<Optional<TooltipComponent>> callback) {
		if (callback.getReturnValue().isPresent()) return;
		Maps.Preview preview = Maps.preview((ItemStack) (Object) this);
		if (preview != null) callback.setReturnValue(Optional.of(preview));
	}
}
