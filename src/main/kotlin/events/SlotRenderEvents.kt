// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.events

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import net.minecraft.world.inventory.Slot
import dev.ashtonite365.apex.util.render.guiSprite

interface SlotRenderEvents {
	val slot: Slot
	val context: GuiGraphicsExtractor

	fun highlight(sprite: Identifier) = context.guiSprite(sprite, slot.x, slot.y, 16, 16)

	class Before(context: GuiGraphicsExtractor, slot: Slot) : SlotRenderEvents, ApexEvent() {
		override var context: GuiGraphicsExtractor = context; private set
		override var slot: Slot = slot; private set

		companion object : ApexEventBus<Before>() {
			private var idle: Before? = null

			@JvmStatic
			fun fire(context: GuiGraphicsExtractor, slot: Slot) {
				if (!hasHandlers) return
				val event = idle?.also { idle = null; it.context = context; it.slot = slot } ?: Before(context, slot)
				publish(event)
				idle = event
			}
		}
	}

	class After(context: GuiGraphicsExtractor, slot: Slot) : SlotRenderEvents, ApexEvent() {
		override var context: GuiGraphicsExtractor = context; private set
		override var slot: Slot = slot; private set

		companion object : ApexEventBus<After>() {
			private var idle: After? = null

			@JvmStatic
			fun fire(context: GuiGraphicsExtractor, slot: Slot) {
				if (!hasHandlers) return
				val event = idle?.also { idle = null; it.context = context; it.slot = slot } ?: After(context, slot)
				publish(event)
				idle = event
			}
		}
	}
}
