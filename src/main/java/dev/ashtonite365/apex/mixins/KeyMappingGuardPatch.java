// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ashtonite365.apex.keybindings.KeyCodeGuard;
import dev.ashtonite365.apex.mixins.access.KeyMappingAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.KeyMapping;

@Mixin(KeyMapping.class)
public class KeyMappingGuardPatch {
	@ModifyVariable(method = "setKey", at = @At("HEAD"), argsOnly = true)
	private InputConstants.Key apex$cleanOnRebind(InputConstants.Key key) {
		return KeyCodeGuard.clean(key);
	}

	@Inject(method = "<init>(Ljava/lang/String;Lcom/mojang/blaze3d/platform/InputConstants$Type;ILnet/minecraft/client/KeyMapping$Category;I)V", at = @At("RETURN"))
	private void apex$cleanDefault(CallbackInfo ci) {
		KeyMappingAccess access = (KeyMappingAccess) this;
		InputConstants.Key now = access.apex$boundKey();
		InputConstants.Key fixed = KeyCodeGuard.clean(now);
		if (fixed != now) access.apex$rebind(fixed);
	}
}
