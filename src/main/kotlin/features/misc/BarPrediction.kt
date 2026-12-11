// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.misc

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ResourcePredictor(private val cutAboveMax: Boolean = false) {
	var max: Int? = null
		private set
	var serverValue: Int? = null
		private set
	var serverMs: Long = Long.MIN_VALUE
		private set

	var phase: Double? = null
		private set

	var learnedRatio: Double? = null
		private set
	private var anchor: Double? = null

	var stepStartMs = Long.MIN_VALUE
		private set

	var runBehind = false
	private var lastLocalMs = Long.MIN_VALUE
	private val recentGains = ArrayDeque<Double>()
	private var lastCleanGain: Double? = null

	var pendingFrom: Double? = null
		private set
	var pendingCost = 0.0
		private set
	private var pendingFirstMs = Long.MIN_VALUE

	private val pendingCasts = mutableListOf<Double>()
	private var lastPerStep = 0.0
	private var observedDrop: Int? = null
	private var shownValue: Double? = null
	private var shownTick = Long.MIN_VALUE

	val predicted: Double? get() = shownValue ?: anchor

	fun perStep(model: Double): Double = learnedRatio?.let { model * it } ?: model

	fun stepsBetween(from: Long, to: Long): Long {
		if (to <= from) return 0
		val ph = phase?.let { Math.round(it) } ?: return (to - from) / 1000
		return Math.floorDiv(to - ph, 1000L) - Math.floorDiv(from - ph, 1000L)
	}

	fun frac(nowMs: Long): Double =
		if (stepStartMs == Long.MIN_VALUE) 0.0 else ((nowMs - stepStartMs).toDouble() / STEP_MS).coerceIn(0.0, 1.0)

	fun valueAt(nowMs: Long, perStep: Double): Double? {
		val a = anchor ?: return null; val m = max ?: return a
		if (a >= m) return if (cutAboveMax) m.toDouble() else a
		val f = frac(nowMs)
		if (runBehind) return min(max(0.0, a - perStep) + perStep * f, a)
		return min(min(a + perStep * f, a + perStep), m.toDouble())
	}

	fun advance(nowMs: Long, perStep: Double): Boolean {
		lastPerStep = perStep
		val tick = Math.floorDiv(nowMs, TICK_MS)
		if (tick == shownTick && shownValue != null) return false
		shownTick = tick
		shownValue = valueAt(tick * TICK_MS, perStep)
		return true
	}

	fun isStale(value: Int, nowMs: Long): Boolean {
		val from = pendingFrom ?: return false
		if (nowMs >= pendingWindowEnd()) return false
		val landed = lastPerStep * landedSteps(pendingFirstMs, nowMs)
		fun near(x: Double) = abs(value - clampMax(x)) <= SNAP
		if (near(from - pendingCost + landed)) return false

		var partial = 0.0
		for (c in pendingCasts.dropLast(1)) { if (near(from - partial + landed)) return true; partial += c }
		return near(from - partial + landed)
	}

	fun pendingWindowEnd(): Long =
		pendingFirstMs + min(GRACE_CAP_MS + STEP_MS * max(0, pendingCasts.size - 1), PENDING_MAX_MS)

	fun expectedPost(nowMs: Long): Double? =
		pendingFrom?.let { clampMax(it - pendingCost + lastPerStep * landedSteps(pendingFirstMs, nowMs)) }

	private fun clampMax(x: Double) = max?.let { min(x, it.toDouble()) } ?: x

	fun landedSteps(from: Long, to: Long): Long {
		if (to <= from) return 0
		val b = stepStartMs
		if (b == Long.MIN_VALUE) return (to - from) / STEP_MS
		fun beats(t: Long) = Math.floorDiv(t - b + LAND_SLACK_MS, STEP_MS)
		return beats(to) - beats(from)
	}

	data class Reading(val value: Int, val shownBefore: Double?, val drift: Double?, val accepted: Boolean, val snapped: Boolean,
		val phase: Double? = null, val stepStartMs: Long = Long.MIN_VALUE, val frac: Double = 0.0)

	fun onServer(value: Int, maxValue: Int?, nowMs: Long): Reading {
		val prevValue = serverValue; val prevMs = serverMs
		val maxChanged = maxValue != null && maxValue > 0 && max != null && maxValue != max
		if (maxValue != null && maxValue > 0) max = maxValue
		val before = valueAt(nowMs, lastPerStep)
		val drift = before?.let { it - value }
		val pending = pendingFrom

		val base = if (pending != null) pending - pendingCost else prevValue?.toDouble()
		if (base != null && value > base && (pending == null || value < pending) && !maxChanged && prevMs != Long.MIN_VALUE && nowMs - prevMs < PHASE_GAP_MS) {
			learnPhase(nowMs)
			if (pending == null && lastPerStep > 0 && max?.let { value < it } == true && (lastLocalMs == Long.MIN_VALUE || nowMs - lastLocalMs >= CLEAN_AFTER_CAST_MS))
				learnRate(value - base)
		}
		serverValue = value; serverMs = nowMs
		if (anchor != null && isStale(value, nowMs)) {
			if (cutAboveMax) max?.let { m -> anchor = anchor?.let { min(it, m.toDouble()) } }
			shownTick = Long.MIN_VALUE
			return Reading(value, before, drift, false, false, phase, stepStartMs, frac(nowMs))
		}

		val a = anchor
		if (pending == null && a != null && prevValue == value && abs(a - value) <= SNAP && !maxChanged &&
			stepStartMs != Long.MIN_VALUE && nowMs - stepStartMs < STEP_MS + DUE_SLACK_MS && (before == null || before <= a + lastPerStep + SNAP))
			return Reading(value, before, drift, true, false, phase, stepStartMs, frac(nowMs))

		if (pending != null) observedDrop = Math.round(pending + lastPerStep * landedSteps(pendingFirstMs, nowMs) - value).toInt().takeIf { it > 0 }
		pendingFrom = null; pendingCost = 0.0; pendingFirstMs = Long.MIN_VALUE; pendingCasts.clear()
		anchor = value.toDouble(); stepStartMs = nowMs
		val shownNow = valueAt(nowMs, lastPerStep) ?: value.toDouble()
		val snapped = before == null || abs(before - shownNow) > SNAP
		shownValue = shownNow; shownTick = Math.floorDiv(nowMs, TICK_MS)
		return Reading(value, before, drift, true, snapped, phase, stepStartMs, 0.0)
	}

	private fun learnRate(gain: Double) {
		val med = recentGains.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
		recentGains.addLast(gain); if (recentGains.size > 5) recentGains.removeFirst()
		val near = { ref: Double -> ref > 0 && abs(gain - ref) <= ref * GAIN_TOLERANCE }
		if (!near(lastPerStep) && (med == null || !near(med))) { lastCleanGain = null; return }
		val old = learnedRatio ?: 1.0
		val obs = gain / lastPerStep * old
		if (obs !in 0.2..10.0) return
		val prev = lastCleanGain
		learnedRatio = if (prev != null && abs(gain - prev) <= prev * GAIN_TOLERANCE) obs
			else learnedRatio?.let { it * (1 - RATIO_EMA) + obs * RATIO_EMA } ?: obs
		lastCleanGain = gain
	}

	private fun learnPhase(nowMs: Long) {
		val o = Math.floorMod(nowMs, 1000L).toDouble()
		val p = phase ?: run { phase = o; return }
		val diff = Math.floorMod(Math.round(o - p) + 500, 1000L) - 500.0
		phase = Math.floorMod(Math.round((p + PHASE_EMA * diff) * 1000), 1_000_000L) / 1000.0
	}

	fun takeObservedDrop(): Int? = observedDrop.also { observedDrop = null }

	fun serverNow(nowMs: Long, perStep: Double): Double? {
		val s = serverValue ?: return null; val m = max ?: return s.toDouble()
		return regenClamped(s.toDouble(), perStep * landedSteps(serverMs, nowMs), m)
	}

	fun applyLocal(amount: Double, nowMs: Long, perStep: Double = lastPerStep) {
		val landed = if (stepStartMs == Long.MIN_VALUE) 0L else landedSteps(stepStartMs, nowMs)
		val start = if (pendingFrom == null) serverNow(nowMs, perStep) ?: anchor ?: return
			else (anchor ?: return).let { a -> max?.let { regenClamped(a, perStep * landed, it) } ?: (a + perStep * landed) }
		if (pendingFrom == null) { pendingFrom = start; pendingCost = 0.0; pendingFirstMs = nowMs; pendingCasts.clear() }
		pendingCost += amount; pendingCasts += amount
		anchor = max(0.0, start - amount); lastLocalMs = nowMs

		if (stepStartMs == Long.MIN_VALUE) stepStartMs = nowMs else stepStartMs += landed * STEP_MS
		shownTick = Long.MIN_VALUE; advance(nowMs, perStep)
	}

	companion object {
		const val TICK_MS = 100L

		const val GRACE_CAP_MS = 1500L

		const val PENDING_MAX_MS = 3000L

		const val LAND_SLACK_MS = 50L
		const val PHASE_GAP_MS = 1200L
		const val PHASE_EMA = 0.3
		const val RATIO_EMA = 0.3
		const val STEP_MS = 1000L

		const val DUE_SLACK_MS = 150L
		const val CLEAN_AFTER_CAST_MS = 1100L
		const val GAIN_TOLERANCE = 0.2

		const val SNAP = 1.0

		fun regenClamped(value: Double, gain: Double, max: Int): Double =
			if (value >= max) value else min(max.toDouble(), value + gain)
	}
}

class AbilityCostCache {
	private val costs = sortedMapOf<String, Int>()

	fun toLines(): List<String> = costs.map { (k, v) -> "$k\t$v" }

	fun loadLines(lines: List<String>) {
		for (l in lines) { val p = l.split('\t'); if (p.size == 2) p[1].trim().toIntOrNull()?.takeIf { it > 0 }?.let { costs[p[0]] = it } }
	}

	fun cost(key: String, lore: Int?): Int? = costs[key] ?: lore

	fun learn(key: String, lore: Int?, drop: Int): Boolean {
		if (drop <= 0 || (lore != null && drop > lore)) return false
		return costs.put(key, drop) != drop
	}

	fun known(key: String): Int? = costs[key]

	fun learnAny(key: String, drop: Int) { if (drop > 0) costs[key] = drop }
}

object BarFormulas {
	const val MANA_REGEN_FRACTION = 0.02
	const val BASE_HEALTH_REGEN = 100.0

	fun manaRegenPerSecond(maxMana: Int): Double = maxMana * MANA_REGEN_FRACTION

	fun manaRegenPerSecond(maxMana: Int, mods: ManaModifiers.Regen): Double =
		maxMana * MANA_REGEN_FRACTION * (1 + mods.percentBonus / 100.0) * mods.deployableMultiplier + mods.flatPerSecond
	fun healthRegenPerSecond(maxHealth: Int, healthRegen: Double = BASE_HEALTH_REGEN): Double =
		(maxHealth / 100.0 + 1.5) * (healthRegen / 100.0)

	fun reduction(defense: Double): Double = if (defense <= 0) 0.0 else defense / (defense + 100.0)
	fun afterDefense(damage: Double, defense: Double): Double = damage * (1 - reduction(defense))
	fun afterTrueDefense(damage: Double, trueDefense: Double): Double = damage * (1 - reduction(trueDefense))

	private val trueDefenseLine = Regex("True Defen[cs]e:?\\s*[^\\d\\s]{0,3}\\s*\\+?([\\d,]+)", RegexOption.IGNORE_CASE)

	fun parseTrueDefense(lines: List<String>): Int? =
		lines.firstNotNullOfOrNull { trueDefenseLine.find(it)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() }

	private val healthRegenLine = Regex("Health Regen:?\\s*[^\\d\\s]{0,3}\\s*\\+?([\\d,]+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)

	fun parseHealthRegen(lines: List<String>): Double? =
		lines.firstNotNullOfOrNull { healthRegenLine.find(it)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() }
}

object ManaModifiers {
	data class Regen(val percentBonus: Double = 0.0, val deployableMultiplier: Double = 1.0, val flatPerSecond: Double = 0.0)

	private val roman = mapOf("I" to 1, "II" to 2, "III" to 3, "IV" to 4, "V" to 5)
	private val uwLine = Regex("\\bUltimate Wise (V|IV|III|II|I)\\b")

	fun ultimateWiseLevel(lore: List<String>): Int =
		lore.firstNotNullOfOrNull { uwLine.find(it)?.groupValues?.get(1)?.let(roman::get) } ?: 0

	fun wiseDragonSet(armorIds: List<String?>): Boolean =
		armorIds.size == 4 && armorIds.all { it != null && it.startsWith("WISE_DRAGON_") }

	fun expectedCost(lore: Int?, ultimateWise: Int, wiseDragon: Boolean): Int? {
		if (lore == null || lore <= 0) return lore
		var c = lore * (1 - 0.1 * ultimateWise.coerceIn(0, 5))
		if (wiseDragon) c *= 2.0 / 3.0
		return Math.round(c).toInt().coerceAtLeast(1)
	}

	private val deployables = listOf("Plasmaflux" to 2.25, "SOS Flare" to 2.25, "Overflux" to 2.0, "Mana Flux" to 1.5, "Alert Flare" to 1.5)

	fun deployableMultiplier(nametags: List<String>): Double =
		nametags.mapNotNull { tag -> deployables.firstOrNull { tag.contains(it.first, true) }?.second }.maxOrNull() ?: 1.0
}

object ManaCost {
	enum class Source(val label: String) { LORE("lore"), LEARNED("learned"), CALC("calc") }
	enum class Trigger { RIGHT, LEFT, SNEAK_RIGHT, SNEAK_LEFT, SNEAK }

	private val formatting = Regex("§.")
	private val header = Regex("Ability: .*?\\s((?:SNEAK )?(?:RIGHT|LEFT) CLICK|SNEAK)\\s*$")
	private val costLine = Regex("^\\s*Mana Cost:\\s*([\\d,]+)")

	fun loreCosts(lore: List<String>): Map<Trigger, Int> {
		val out = LinkedHashMap<Trigger, Int>(); var cur: Trigger? = null
		for (raw in lore) {
			val line = formatting.replace(raw, "").trimEnd()
			header.find(line)?.let { m ->
				cur = when (m.groupValues[1]) {
					"RIGHT CLICK" -> Trigger.RIGHT; "LEFT CLICK" -> Trigger.LEFT; "SNEAK RIGHT CLICK" -> Trigger.SNEAK_RIGHT
					"SNEAK LEFT CLICK" -> Trigger.SNEAK_LEFT; else -> Trigger.SNEAK
				}
				return@let
			}
			val t = cur ?: continue
			costLine.find(line)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()?.let { if (t !in out) out[t] = it }
		}
		return out
	}

	fun loreCostFor(costs: Map<Trigger, Int>, left: Boolean, sneaking: Boolean): Int? = when {
		left && sneaking -> costs[Trigger.SNEAK_LEFT] ?: costs[Trigger.LEFT]
		left -> costs[Trigger.LEFT]
		sneaking -> costs[Trigger.SNEAK_RIGHT] ?: costs[Trigger.SNEAK] ?: costs[Trigger.RIGHT]
		else -> costs[Trigger.RIGHT]
	}

	fun resolve(lore: Int?, learned: Int?, calc: Int?): Pair<Int, Source>? = when {
		lore != null && lore > 0 -> lore to Source.LORE
		learned != null && learned > 0 -> learned to Source.LEARNED
		calc != null && calc > 0 -> calc to Source.CALC
		else -> null
	}

	fun key(itemId: String, trigger: Trigger) = "$itemId:$trigger"

	fun afterUse(mana: Double, cost: Int?): Double? = if (cost == null || cost <= 0 || cost > mana) null else mana - cost
}

object HitPrediction {
	enum class Fallback(val why: String) {
		NO_ATTACKER("no hostile mob within reach"),
		NO_NAMETAG("the attacker could not be identified (no tag and no repo match)"),
		UNKNOWN_MOB("the mob is not in the repo mob data"),
		NO_DAMAGE_DATA("the repo has no plain damage value for the mob"),
		UNKNOWN_TRUE_DEFENSE("the mob deals true damage and True Defense is not in the tab list"),
		MODIFIED_MOB("the mob carries a modifier / enrage / boss / slayer marker"),
		UNKNOWN_DEFENSE("the player's Defense is not on the action bar"),
		DUNGEON("dungeon mobs scale with floor and score"),
		EXCLUDED_AREA("area with its own damage rules (Kuudra, Rift, Garden pests)"),
		ENVIRONMENT("fire, lava, fall, void, drowning or other non-mob damage"),
	}

	data class Context(
		val nearbyMobs: Int,
		val nametag: String?,
		val inDungeon: Boolean,
		val excludedArea: Boolean,
		val environmental: Boolean,
		val defense: Int?,
		val trueDefense: Int? = null,
		val percentReduction: Double = 0.0,
		val flatReduction: Double = 0.0,
	)

	data class MobFacts(val damage: Double?, val trueDamage: Double? = null)

	fun hitLoss(normal: Double, trueDmg: Double, defense: Double, trueDefense: Double, percentReduction: Double = 0.0, flat: Double = 0.0): Double =
		max(0.0, (BarFormulas.afterDefense(normal, defense) + BarFormulas.afterTrueDefense(trueDmg, trueDefense)) * (1 - percentReduction / 100.0) - flat)

	private val tag = Regex("^\\[Lv\\s*\\d+]\\s+(.+?)\\s+[\\d.,]+[kKmMbB]?/[\\d.,]+[kKmMbB]?\\S*$")
	private val markers = listOf("Enraged", "Corrupted", "Runic", "Shiny", "Fiery", "Frozen", "Stormy", "Speedy", "Boss", "Slayer", "☠", "✯")

	fun mobName(nametag: String): String? = tag.matchEntire(nametag.trim())?.groupValues?.get(1)?.trim()

	fun parseDamage(v: String?): Double? = v?.trim()?.replace(",", "")?.takeIf { Regex("^\\d+(?:\\.\\d+)?$").matches(it) }?.toDouble()

	fun predict(ctx: Context, lookup: (String) -> MobFacts?): Pair<Double?, Fallback?> {
		if (ctx.environmental) return null to Fallback.ENVIRONMENT
		if (ctx.inDungeon) return null to Fallback.DUNGEON
		if (ctx.excludedArea) return null to Fallback.EXCLUDED_AREA
		if (ctx.nearbyMobs == 0) return null to Fallback.NO_ATTACKER
		val tagText = ctx.nametag ?: return null to Fallback.NO_NAMETAG
		if (markers.any { tagText.contains(it, true) }) return null to Fallback.MODIFIED_MOB
		val name = mobName(tagText) ?: tagText.trim().takeIf { it.isNotEmpty() } ?: return null to Fallback.NO_NAMETAG
		val facts = lookup(name) ?: return null to Fallback.UNKNOWN_MOB
		val normal = facts.damage ?: 0.0; val trueDmg = facts.trueDamage ?: 0.0
		if (normal <= 0 && trueDmg <= 0) return null to Fallback.NO_DAMAGE_DATA
		val def = if (normal > 0) ctx.defense ?: return null to Fallback.UNKNOWN_DEFENSE else 0
		val td = if (trueDmg > 0) ctx.trueDefense ?: return null to Fallback.UNKNOWN_TRUE_DEFENSE else 0
		return hitLoss(normal, trueDmg, def.toDouble(), td.toDouble(), ctx.percentReduction, ctx.flatReduction) to null
	}
}

object BarPredictLog {
	private fun f(d: Double?) = d?.let { "%.1f".format(java.util.Locale.ROOT, it) } ?: "-"
	fun reading(ms: Long, kind: String, r: ResourcePredictor.Reading): String {
		val state = when { !r.accepted -> "pending-stale"; r.snapped -> "snap"; else -> "ok" }
		val step = if (r.stepStartMs == Long.MIN_VALUE) "-" else r.stepStartMs.toString()
		return "$ms $kind reading value=${r.value} shown=${f(r.shownBefore)} drift=${f(r.drift)} $state phase=${f(r.phase)} stepStartMs=$step frac=${"%.2f".format(java.util.Locale.ROOT, r.frac)}"
	}
	fun event(ms: Long, kind: String, what: String) = "$ms $kind event $what"
	fun fileName(date: java.time.LocalDate) = "barpredict-$date.log"
}

object AttackerPick {
	const val UNTAGGED_REACH = 3.5

	data class Candidate(
		val id: Int,
		val distance: Double,
		val facing: Boolean,
		val swinging: Boolean,
		val firedAtPlayer: Boolean,
		val lastHurtBy: Boolean,

		val tagName: String?,

		val entityType: String,
		val baby: Boolean = false,
		val island: String? = null,
	)

	data class RepoMob(val name: String, val render: String?, val location: String?, val damage: Double?, val trueDamage: Double?)

	data class Pick(val candidate: Candidate, val name: String?, val reason: String)

	private fun attackScore(c: Candidate): Int =
		(if (c.lastHurtBy) 8 else 0) + (if (c.firedAtPlayer) 4 else 0) + (if (c.swinging) 2 else 0) + (if (c.facing) 1 else 0)

	fun matchScore(c: Candidate, m: RepoMob): Int {
		val render = m.render?.substringAfterLast('/')?.removeSuffix(".json") ?: return 0
		if (!render.replace("_", "").equals(c.entityType.replace("_", ""), true) && !m.name.contains(c.entityType, true)) return 0
		var s = 3
		if (c.island != null && m.location?.contains(c.island, true) == true) s += 2
		if (c.baby == m.name.contains("baby", true)) s += 1
		if (m.damage != null || m.trueDamage != null) s += 1
		return s
	}

	fun bestMatch(c: Candidate, repo: List<RepoMob>): RepoMob? =
		repo.map { it to matchScore(c, it) }.filter { it.second > 0 }.maxByOrNull { it.second }?.first

	fun pick(candidates: List<Candidate>, repo: List<RepoMob>): Pick? {
		val usable = candidates.filter { it.tagName != null || it.distance <= UNTAGGED_REACH }
		val best = usable.sortedWith(compareByDescending<Candidate> { attackScore(it) }.thenBy { if (it.tagName != null) 0 else 1 }.thenBy { it.distance })
			.firstOrNull() ?: return null
		val signs = listOfNotNull("last-hurt-by".takeIf { best.lastHurtBy }, "projectile".takeIf { best.firedAtPlayer },
			"swinging".takeIf { best.swinging }, "facing".takeIf { best.facing }).ifEmpty { listOf("nearest") }.joinToString("+")
		if (best.tagName != null) return Pick(best, best.tagName, "tag; $signs; ${"%.1f".format(java.util.Locale.ROOT, best.distance)}m")
		val m = bestMatch(best, repo)
		return Pick(best, m?.name, "untagged ${best.entityType} scan=${m?.let { matchScore(best, it) } ?: 0}; $signs; ${"%.1f".format(java.util.Locale.ROOT, best.distance)}m")
	}
}
