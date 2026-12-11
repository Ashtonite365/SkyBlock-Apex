/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.mixins.surfacelod;

import dev.ashtonite365.apex.features.render.farterrain.surface.SurfaceManager;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class SurfacePrePassMixin {

	@Inject(method = "lambda$addMainPass$0", at = @At("HEAD"), require = 0)
	private void apex$farSurfaceBeforeMainPass(CallbackInfo ci) {
		SurfaceManager.beforeMainPass();
	}
}
