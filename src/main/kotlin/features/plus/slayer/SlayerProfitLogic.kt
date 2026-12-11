// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.features.plus.slayer

object SlayerProfitLogic {

	val lootLine = Regex(
		"^(?:RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS|RNGESUS INCARNATE)?\\s*DROP!\\s*\\(?(?:(\\d+)x )?([^()]+?)\\)?(?: \\(\\+\\d+% ✯ Magic Find\\))?$"
	)

	fun parseLoot(text: String): Pair<Long, String>? {
		val hit = lootLine.matchEntire(text.trim()) ?: return null
		val amount = hit.groupValues[1].toLongOrNull() ?: 1L
		val name = hit.groupValues[2].trim()
		if (name.isEmpty()) return null
		return amount to name
	}

	fun bossKey(questName: String): String = questName.trim().ifEmpty { "Unknown" }

	fun coinGain(previous: Double?, current: Double?): Double? {
		if (previous == null || current == null) return null
		val delta = current - previous
		return if (delta > 0.0) delta else null
	}
}
