/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ashtonite365.apex.features.misc.ServerResourcePackSkip;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

@Mixin(Pack.class)
public abstract class ItemsOnlyServerPackPatch {
	@ModifyReturnValue(method = "open", at = @At("RETURN"), require = 0)
	private Stream<PackResources> apex$itemsOnly(Stream<PackResources> original) {
		return ServerResourcePackSkip.itemsOnlyView((Pack) (Object) this, original);
	}
}
