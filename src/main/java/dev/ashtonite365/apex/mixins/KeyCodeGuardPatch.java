// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ashtonite365.apex.keybindings.KeyCodeGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InputConstants.class)
public class KeyCodeGuardPatch {
	@Inject(method = "isKeyDown(I)Z", at = @At("HEAD"), cancellable = true)
	private static void apex$outOfRange(int scancode, CallbackInfoReturnable<Boolean> cir) {
		if (!KeyCodeGuard.inRange(scancode)) cir.setReturnValue(false);
	}
}
