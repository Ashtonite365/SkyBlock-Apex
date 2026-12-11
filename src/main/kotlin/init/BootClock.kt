// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.init

import org.apache.logging.log4j.Logger

class BootClock(private val now: () -> Long = System::nanoTime) {
	private val labels = ArrayList<String>(24)
	private var nanos = LongArray(24)

	inline fun time(label: String, step: () -> Unit) {
		val started = start()
		try { step() } finally { stop(label, started) }
	}

	@PublishedApi internal fun start(): Long = now()

	@PublishedApi internal fun stop(label: String, started: Long) {
		val i = labels.size
		if (i == nanos.size) nanos = nanos.copyOf(i * 2)
		nanos[i] = now() - started
		labels += label
	}

	val totalNanos: Long get() { var sum = 0L; for (i in labels.indices) sum += nanos[i]; return sum }

	fun steps(): List<Pair<String, Long>> = labels.indices.map { labels[it] to nanos[it] }

	fun summary(slowest: Int = 5): String {
		val top = steps().sortedByDescending { it.second }.take(slowest)
			.joinToString(", ") { (name, ns) -> "$name ${ms(ns)}" }
		return "Client start-up took ${ms(totalNanos)} over ${labels.size} steps (slowest: $top)"
	}

	fun publish(log: Logger) {
		last = this
		log.info(summary())
	}

	companion object {

		@JvmStatic var last: BootClock? = null
			private set

		private fun ms(ns: Long) = String.format(java.util.Locale.ROOT, "%.1f ms", ns / 1e6)
	}
}
