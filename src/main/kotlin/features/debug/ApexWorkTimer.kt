// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.debug

object ApexWorkTimer {
	@JvmField @Volatile var armed = false

	private val nanos = HashMap<String, LongArray>()

	@JvmStatic
	fun add(label: String, ns: Long) {
		synchronized(nanos) {
			val slot = nanos.getOrPut(label) { LongArray(2) }
			slot[0] += ns
			slot[1]++
		}
	}

	inline fun <T> time(label: String, block: () -> T): T {
		if (!armed) return block()
		val t0 = System.nanoTime()
		try { return block() } finally { add(label, System.nanoTime() - t0) }
	}

	fun drain(): List<Entry> = synchronized(nanos) {
		val out = nanos.map { (k, v) -> Entry(k, v[0], v[1].toInt()) }.sortedByDescending { it.nanos }
		nanos.clear()
		out
	}

	fun clear() = synchronized(nanos) { nanos.clear() }

	data class Entry(val label: String, val nanos: Long, val calls: Int) {

		val module: String get() = label.substringBefore(':')
	}
}
