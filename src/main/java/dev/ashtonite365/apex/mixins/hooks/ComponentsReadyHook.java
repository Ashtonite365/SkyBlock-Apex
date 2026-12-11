// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import dev.ashtonite365.apex.events.ComponentsLoadedEvent;
import net.minecraft.client.multiplayer.RegistryDataCollector;
import net.minecraft.core.RegistryAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RegistryDataCollector.class)
public abstract class ComponentsReadyHook {
	@Inject(method = "updateComponents", at = @At("RETURN"))
	private static void apex$ready(RegistryAccess.Frozen registries, boolean shared, CallbackInfo ci) {
		ComponentsLoadedEvent.Companion.publish(new ComponentsLoadedEvent());
	}
}
