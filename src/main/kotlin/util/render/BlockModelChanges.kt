/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.util.render

import java.util.concurrent.atomic.AtomicInteger

object BlockModelChanges {
	private val counter = AtomicInteger()

	val generation: Int get() = counter.get()

	fun bump() {
		counter.incrementAndGet()
	}
}
