// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util

import dev.ashtonite365.apex.events.ApexEvent
import dev.ashtonite365.apex.events.ApexEventBus
import me.shedaniel.math.Color
import net.minecraft.world.item.ItemStack

class DurabilityBarEvent(item: ItemStack) : ApexEvent() {

	data class DurabilityBar(val color: Color, val percentage: Float)

	var item: ItemStack = item; private set
	var barOverride: DurabilityBar? = null

	companion object : ApexEventBus<DurabilityBarEvent>() {
		private var idle: DurabilityBarEvent? = null

		@JvmStatic
		fun ask(stack: ItemStack): DurabilityBar? {
			if (!hasHandlers) return null
			val event = idle?.also { idle = null; it.item = stack; it.barOverride = null } ?: DurabilityBarEvent(stack)
			val bar = publish(event).barOverride
			event.barOverride = null
			idle = event
			return bar
		}
	}
}
