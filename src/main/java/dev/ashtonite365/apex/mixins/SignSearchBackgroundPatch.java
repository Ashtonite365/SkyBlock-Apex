// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.mixins;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.ashtonite365.apex.features.auction.SignSuggestionList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screen.class)
public abstract class SignSearchBackgroundPatch {
	@Shadow @Final protected Minecraft minecraft;

	@WrapWithCondition(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private boolean apex$clearSignSearchBackground(Screen self, GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (!SignSuggestionList.INSTANCE.clearBackground(self) || minecraft.level == null) return true;
		minecraft.gui.hud.extractDeferredSubtitles();
		return false;
	}
}
