// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ashtonite365.apex.events.WorldMouseMoveEvent;
import dev.ashtonite365.apex.features.misc.MiscRender;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public abstract class MouseTurnHook {
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void apex$mayTurn(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
		double scale = MiscRender.zoomSensitivityScale();
		double y = yaw * scale;
		double p = pitch * scale;
		var bus = WorldMouseMoveEvent.Companion;
		if (bus.getHasHandlers() && bus.publish(new WorldMouseMoveEvent(y, p)).getCancelled()) return;
		original.call(player, y, p);
	}
}
