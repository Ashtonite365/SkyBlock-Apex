// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.events.hoppity

class EggTextureCache(private val decode: (String) -> String?) {
	private class Entry(val hash: String?, var kind: String?, var stamp: Int)

	private val byRaw = HashMap<String, Entry>()
	private var stamp = 0
	private var lastLearned: Map<String, String>? = null
	private var lastLearnedSize = -1

	var decodes = 0; private set
	val size: Int get() = byRaw.size

	fun kindOf(raw: String?, learned: Map<String, String>): String? {
		if (raw == null) return null
		if (learned !== lastLearned || learned.size != lastLearnedSize) { lastLearned = learned; lastLearnedSize = learned.size; stamp++ }
		val e = byRaw[raw] ?: Entry(decode(raw).also { decodes++ }, null, -1).also { byRaw[raw] = it }
		if (e.stamp != stamp) { e.kind = EggScan.classify(e.hash, learned); e.stamp = stamp }
		return e.kind
	}

	fun hashOf(raw: String?): String? {
		if (raw == null) return null
		return (byRaw[raw] ?: Entry(decode(raw).also { decodes++ }, null, -1).also { byRaw[raw] = it }).hash
	}

	fun learnedChanged() { stamp++ }

	fun clear() { byRaw.clear(); stamp++ }
}
