/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.museum

import dev.ashtonite365.apex.Apex
import dev.ashtonite365.apex.features.menus.support.InventoryPanel
import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.ManagedConfig

object MuseumInventoryAccess {
	const val LOG_TAG = "[ApexMuseumInv]"

	@Config
	object TConfig : ManagedConfig("museum-inventory", Category.RENDER) {

		val enabled by toggle("enabled") { true }
	}

	val enabled: Boolean get() = TConfig.enabled

	fun shows(enabled: Boolean, windowSlots: Int): Boolean = enabled && windowSlots >= 36

	fun menuHeight(base: Int, shows: Boolean): Int = base + if (shows) InventoryPanel.RESERVED else 0

	fun contentBottom(viewY: Int, viewH: Int, pad: Int, shows: Boolean): Int =
		viewY + viewH - pad - if (shows) InventoryPanel.RESERVED else 0

	fun panelOrigin(viewX: Int, viewY: Int, viewW: Int, viewH: Int, pad: Int): Pair<Int, Int> =
		viewX + (viewW - InventoryPanel.WIDTH) / 2 to viewY + viewH - pad - InventoryPanel.HEIGHT

	private val logged = mutableSetOf<String>()

	fun guard(where: String, log: (String, Throwable) -> Unit = { m, e -> Apex.logger.warn(m, e) }, block: () -> Unit): Boolean =
		try {
			block(); true
		} catch (e: Throwable) {
			val msg = "$LOG_TAG $where failed: ${e.javaClass.simpleName}: ${e.message}"
			if (logged.add(msg)) log(msg, e)
			false
		}
}
