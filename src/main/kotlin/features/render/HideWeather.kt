/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.render

import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.ManagedConfig

object HideWeather {
	@Config
	object TConfig : ManagedConfig("hide-weather", Category.RENDER) {
		val enabled by toggle("enabled") { false }
	}

	@JvmStatic
	fun isActive(): Boolean = TConfig.enabled

	@JvmStatic
	fun visibleLevel(enabled: Boolean, real: Float): Float = if (enabled) 0F else real
}
