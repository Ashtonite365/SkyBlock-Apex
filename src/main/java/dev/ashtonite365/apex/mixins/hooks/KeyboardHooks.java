// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import dev.ashtonite365.apex.events.HandledScreenKeyPressedEvent;
import dev.ashtonite365.apex.events.WorldKeyboardEvent;
import dev.ashtonite365.apex.keybindings.GenericInputAction;
import dev.ashtonite365.apex.keybindings.InputModifiers;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import dev.ashtonite365.apex.hooks.HookRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHooks {
	@Inject(method = "keyPress", at = @At("HEAD"))
	private static void apex$stashAction(long window, int action, KeyEvent key, CallbackInfo ci) {
		HandledScreenKeyPressedEvent.Companion.internalPushAction(action);
	}

	@WrapWithCondition(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
	private boolean apex$mayClick(InputConstants.Key mapped, @Local(argsOnly = true) KeyEvent key) {
		if (!HookRegistry.worldKeyboard) return true;
		var bus = WorldKeyboardEvent.Companion;
		if (!bus.getHasHandlers()) return true;
		return !bus.publish(new WorldKeyboardEvent(GenericInputAction.of(key), InputModifiers.of(key))).getCancelled();
	}
}
