// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ashtonite365.apex.util.DurabilityBarEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import dev.ashtonite365.apex.hooks.HookRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiGraphicsExtractor.class)
public abstract class ItemBarHooks {
	@WrapOperation(method = "itemBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBarVisible()Z"))
	private boolean apex$barShown(ItemStack stack, Operation<Boolean> original, @Share("apexBar") LocalRef<DurabilityBarEvent.DurabilityBar> bar) {
		if (original.call(stack)) return true;
		if (!HookRegistry.itemBar) { bar.set(null); return false; }
		var custom = DurabilityBarEvent.ask(stack);
		bar.set(custom);
		return custom != null;
	}

	@WrapOperation(method = "itemBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getBarWidth()I"))
	private int apex$barWidth(ItemStack stack, Operation<Integer> original, @Share("apexBar") LocalRef<DurabilityBarEvent.DurabilityBar> bar) {
		var custom = bar.get();
		return custom != null ? Math.round(13F * custom.getPercentage()) : original.call(stack);
	}

	@WrapOperation(method = "itemBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getBarColor()I"))
	private int apex$barColour(ItemStack stack, Operation<Integer> original, @Share("apexBar") LocalRef<DurabilityBarEvent.DurabilityBar> bar) {
		var custom = bar.get();
		return custom != null ? custom.getColor().getColor() : original.call(stack);
	}
}
