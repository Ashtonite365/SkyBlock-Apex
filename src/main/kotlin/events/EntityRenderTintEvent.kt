// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.events

import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import dev.ashtonite365.apex.util.render.TintOverlay

class EntityRenderTintEvent(val entity: Entity, val renderState: HasTintRenderState) : ApexEvent.Cancellable() {
	init {
		if (entity !is LivingEntity) cancel()
	}

	interface HasTintRenderState {

		var apexTint: Int

		var apexTintOn: Boolean

		var apexOverlay: TintOverlay?

		fun apexClearTint()

		companion object {
			@JvmStatic
			fun cast(state: EntityRenderState): HasTintRenderState = state as HasTintRenderState
		}
	}

	companion object : ApexEventBus<EntityRenderTintEvent>() {

		@JvmField
		var overlayOverride: OverlayTexture? = null
	}
}
