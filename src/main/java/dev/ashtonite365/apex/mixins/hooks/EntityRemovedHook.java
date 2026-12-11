// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ashtonite365.apex.events.EntityDespawnEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class EntityRemovedHook {
	@Inject(method = "removeEntity", at = @At("TAIL"))
	private void apex$removed(int id, Entity.RemovalReason reason, CallbackInfo ci, @Local(name = "entity") @Nullable Entity entity) {
		if (EntityDespawnEvent.Companion.getHasHandlers()) EntityDespawnEvent.Companion.publish(new EntityDespawnEvent(entity, id, reason));
	}
}
