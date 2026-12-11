// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.misc

import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class RepoMobTable<S : Any, T>(
	private val source: () -> S,
	private val executor: Executor = DEFAULT_EXECUTOR,
	private val build: (S) -> T,
) {
	private class Built<S, T>(val from: S, val table: T)

	@Volatile private var built: Built<S, T>? = null
	private val warming = AtomicBoolean(false)

	@Volatile var syncBuilds = 0
		private set
	@Volatile var warmBuilds = 0
		private set

	fun warmIfStale() {
		val src = source()
		if (built?.from === src || !warming.compareAndSet(false, true)) return
		executor.execute {
			try {
				val s = source()
				if (built?.from !== s) { built = Built(s, build(s)); warmBuilds++ }
			} finally {
				warming.set(false)
			}
		}
	}

	fun get(): T {
		val src = source()
		built?.let { if (it.from === src) return it.table }
		val t = build(src)
		built = Built(src, t)
		syncBuilds++
		return t
	}

	companion object {
		val DEFAULT_EXECUTOR: Executor = Executors.newSingleThreadExecutor { r ->
			Thread(r, "Apex-RepoTable-Warm").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
		}
	}
}
