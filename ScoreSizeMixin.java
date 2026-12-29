package dev.layerblinker.mixin;

import dev.layerblinker.ScoreSize;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class ScoreSizeMixin {
	@Inject(method = "fill(IIIII)V", at = @At("HEAD"), require = 0, cancellable = true)
	private void toolbox$measure(int x0, int y0, int x1, int y1, int color, CallbackInfo callback) {
		if (ScoreSize.add(x0, y0, x1, y1)) callback.cancel();
	}
}
