// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.access;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccess {
	@Accessor("hoveredSlot") @Nullable Slot getApexHoveredSlot();
	@Accessor("leftPos") int getApexLeft();
	@Accessor("leftPos") void setApexLeft(int left);
	@Accessor("topPos") int getApexTop();
	@Accessor("topPos") void setApexTop(int top);
	@Accessor("imageWidth") int getApexImageWidth();
	@Accessor("imageWidth") void setApexImageWidth(int width);
	@Accessor("imageHeight") int getApexImageHeight();
	@Accessor("imageHeight") void setApexImageHeight(int height);
}
