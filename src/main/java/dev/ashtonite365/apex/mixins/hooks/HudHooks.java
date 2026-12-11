// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import dev.ashtonite365.apex.events.HotbarItemRenderEvent;
import dev.ashtonite365.apex.events.HudRenderEvent;
import dev.ashtonite365.apex.features.fixes.Fixes;
import dev.ashtonite365.apex.modules.ModuleGates;
import dev.ashtonite365.apex.util.SkyBlockSession;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import dev.ashtonite365.apex.hooks.HookRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudHooks {
	@Inject(method = "extractSleepOverlay", at = @At("HEAD"))
	private void apex$hudPass(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
		if (!HookRegistry.hud) return;
		var bus = HudRenderEvent.Companion;
		if (bus.getHasHandlers()) bus.publish(new HudRenderEvent(graphics, delta));
	}

	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void apex$hotbarItem(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta, Player player, ItemStack item, int seed, CallbackInfo ci) {
		if (!HookRegistry.hotbarItem) return;
		var bus = HotbarItemRenderEvent.Companion;
		if (bus.getHasHandlers() && item != null && !item.isEmpty()) bus.publish(new HotbarItemRenderEvent(item, graphics, x, y, delta));
	}

	@Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
	private void apex$effectIcons(CallbackInfo ci) {
		if (ModuleGates.fixes && Fixes.TConfig.INSTANCE.getHideEffectsHud() && SkyBlockSession.INSTANCE.getInSkyBlock()) ci.cancel();
	}
}
