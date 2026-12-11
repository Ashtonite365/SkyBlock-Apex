// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ashtonite365.apex.events.EntityRenderTintEvent.HasTintRenderState;
import dev.ashtonite365.apex.events.EntityRenderTintEvent;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import dev.ashtonite365.apex.hooks.HookRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingTintHooks {
	@ModifyReturnValue(method = "getModelTint", at = @At("RETURN"))
	private int apex$modelTint(int original, @Local(argsOnly = true) LivingEntityRenderState state) {
		if (!HookRegistry.entityTint) return original;
		HasTintRenderState tint = HasTintRenderState.cast(state);
		return tint.getApexTintOn() ? tint.getApexTint() : original;
	}

	@ModifyArg(method = "getOverlayCoords", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/OverlayTexture;u(F)I"), allow = 1)
	private static float apex$overlayU(float original, @Local(argsOnly = true) LivingEntityRenderState state) {
		if (!HookRegistry.entityTint) return original;
		HasTintRenderState tint = HasTintRenderState.cast(state);
		return tint.getApexTintOn() || tint.getApexOverlay() != null ? 1F : original;
	}

	@Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V"))
	private void apex$shareOverlay(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera, CallbackInfo ci) {
		if (!HookRegistry.entityTint) return;
		var overlay = HasTintRenderState.cast(state).getApexOverlay();
		if (overlay != null) EntityRenderTintEvent.overlayOverride = overlay;
	}
}
