// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins;

import dev.ashtonite365.apex.features.debug.FrameTimeLogger;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FrameTimeHooks {
	@Inject(method = "runTick", at = @At("TAIL"))
	private void apex$frameEnd(boolean render, CallbackInfo ci) { FrameTimeLogger.frameEnd(); }

	@Inject(method = "tick", at = @At("HEAD"))
	private void apex$tickStart(CallbackInfo ci) { FrameTimeLogger.tickStart(); }

	@Inject(method = "tick", at = @At("RETURN"))
	private void apex$tickEnd(CallbackInfo ci) { FrameTimeLogger.tickEnd(); }
}
