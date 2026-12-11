// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.menus.support

import dev.ashtonite365.apex.util.stripSectionCodes

object CardText {
	private data class Rule(val re: Regex, val out: (MatchResult) -> String)

	private fun cap(s: String) = s.trim().replaceFirstChar { it.uppercaseChar() }

	fun compactNumber(digits: String): String {
		val n = digits.replace(",", "").toLongOrNull() ?: return digits
		fun f(v: Double, suf: String) = (if (v % 1.0 == 0.0) "%.0f" else "%.1f").format(java.util.Locale.ROOT, v).removeSuffix(".0") + suf
		return when {
			n >= 1_000_000_000 -> f(n / 1e9, "B"); n >= 1_000_000 -> f(n / 1e6, "M"); n >= 1_000 -> f(n / 1e3, "k"); else -> n.toString()
		}
	}

	private val RULES = listOf(

		Rule(Regex("^These symbols are related to leveling up your skills\\.?$", RegexOption.IGNORE_CASE)) { "Skill level-ups" },
		Rule(Regex("^These symbols are related to completing dungeons\\.?$", RegexOption.IGNORE_CASE)) { "Dungeon completions" },
		Rule(Regex("^These symbols are unlocked by leveling up your SkyBlock level\\.?$", RegexOption.IGNORE_CASE)) { "SkyBlock levels" },
		Rule(Regex("^These symbols are (?:related to|unlocked by) (.+?)\\.?$", RegexOption.IGNORE_CASE)) { cap(it.groupValues[1].replace(Regex("^(?:your|the) ", RegexOption.IGNORE_CASE), "")) },

		Rule(Regex("^Ability to (?:purchase|buy) (.+?) from .+$", RegexOption.IGNORE_CASE)) { cap(it.groupValues[1]) },
		Rule(Regex("^Ability to (.+)$", RegexOption.IGNORE_CASE)) { cap(it.groupValues[1]) },
		Rule(Regex("^Unlocks? (?:the |a |an )?(.+?) Island(?:s)?\\b.*$", RegexOption.IGNORE_CASE)) { "Island unlock" },
		Rule(Regex("^Unlocks? (?:the |a |an )?Island\\b.*$", RegexOption.IGNORE_CASE)) { "Island unlock" },
		Rule(Regex("^Unlocks? (?:the |a |an )?(.+)$", RegexOption.IGNORE_CASE)) { cap(it.groupValues[1]) + " unlock" },
		Rule(Regex("^Access to (?:the )?(.+)$", RegexOption.IGNORE_CASE)) { cap(it.groupValues[1]) },
	)

	private val NUMBER = Regex("([+-]?)(\\d{1,3}(?:,\\d{3})+|\\d{4,})(?=\\s|$)")

	fun short(text: String): String {
		val lead = Regex("^(?:§.)+").find(text)?.value ?: ""
		val bare = text.stripSectionCodes().trim()
		val ruled = RULES.firstNotNullOfOrNull { r -> r.re.matchEntire(bare)?.let(r.out) } ?: bare
		val out = NUMBER.replace(ruled) { m -> m.groupValues[1] + compactNumber(m.groupValues[2]) }
		return if (out.length < bare.length) lead + out else text
	}

	fun face(text: String, width: Int, measure: (String) -> Int): String = if (measure(text) <= width) text else short(text)
}
