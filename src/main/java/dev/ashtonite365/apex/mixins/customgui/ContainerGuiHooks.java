// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.customgui;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ashtonite365.apex.util.customgui.CustomGui;
import dev.ashtonite365.apex.util.customgui.CustomGuiHost;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerGuiHooks<M extends AbstractContainerMenu> extends PatchGenericScreen {
	@Shadow @Final protected M menu;
	@Shadow protected int leftPos;
	@Shadow protected int topPos;
	@Shadow protected Slot hoveredSlot;
	@Shadow @Final protected int imageWidth;
	@Shadow @Final protected int imageHeight;

	@Unique private boolean apex$slotsAtGui;

	@Override
	public void setCustomGui_Apex(@Nullable CustomGui gui) {
		super.setCustomGui_Apex(gui);
		apex$placeFrame();
	}

	@Unique
	private void apex$placeFrame() {
		CustomGui gui = getCustomGui_Apex();
		int frameW = gui == null ? imageWidth : gui.getBounds().getFirst().width;
		int frameH = gui == null ? imageHeight : gui.getBounds().getFirst().height;
		leftPos = (width - frameW) / 2;
		topPos = (height - frameH) / 2;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void apex$afterInit(CallbackInfo ci) {
		apex$placeFrame();
		CustomGui gui = getCustomGui_Apex();
		if (gui != null) gui.onInit();
	}

	@Inject(method = "extractContents", at = @At("HEAD"))
	private void apex$beforeContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
		apex$slotsAtGui = CustomGuiHost.layoutSlots(getCustomGui_Apex(), menu.slots, apex$slotsAtGui, leftPos, topPos);
	}

	@WrapOperation(method = "extractSlots", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;II)V"))
	private void apex$eachSlot(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, Operation<Void> original) {
		CustomGuiHost.aroundSlot(getCustomGui_Apex(), graphics, slot, () -> original.call(screen, graphics, slot, mouseX, mouseY));
	}

	@WrapOperation(method = "extractContents", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlotHighlightBack(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
		@At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlotHighlightFront(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V")})
	private void apex$hoverHighlight(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
		CustomGuiHost.aroundHighlight(getCustomGui_Apex(), graphics, hoveredSlot, () -> original.call(screen, graphics));
	}

	@WrapWithCondition(method = "extractContents", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractLabels(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"))
	private boolean apex$vanillaLabels(AbstractContainerScreen<M> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		return getCustomGui_Apex() == null;
	}

	@Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
	private void apex$outside(double x, double y, int left, int top, CallbackInfoReturnable<Boolean> cir) {
		CustomGui gui = getCustomGui_Apex();
		if (gui != null) cir.setReturnValue(gui.isClickOutsideBounds(x, y));
	}

	@Inject(method = "isHovering(IIIIDD)Z", at = @At("HEAD"), cancellable = true)
	private void apex$overRect(int x, int y, int w, int h, double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
		CustomGui gui = getCustomGui_Apex();
		if (gui != null) cir.setReturnValue(gui.isPointWithinBounds(leftPos + x, topPos + y, w, h, mouseX, mouseY));
	}

	@Inject(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At("HEAD"), cancellable = true)
	private void apex$overSlot(Slot slot, double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
		CustomGui gui = getCustomGui_Apex();
		if (gui != null) cir.setReturnValue(gui.isPointOverSlot(slot, leftPos, topPos, mouseX, mouseY));
	}
}
