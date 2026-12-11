// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util.perf

class SameInputCache<K : Any, V>(private val compute: (K) -> V) {
	private var key: K? = null
	private var value: V? = null
	var hits = 0L
		private set
	var misses = 0L
		private set

	@Suppress("UNCHECKED_CAST")
	operator fun get(k: K): V {
		if (key == k) { hits++; return value as V }
		val v = compute(k)
		key = k; value = v; misses++
		return v
	}

	fun clear() { key = null; value = null }
}
