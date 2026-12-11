// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.features.misc

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ManaPostCastTest {
	private fun pred(v: Int, max: Int, at: Long = 0) = ResourcePredictor(cutAboveMax = true).apply { onServer(v, max, at); advance(at, 20.0) }

	@Test fun preCastReadingIsStaleAndPostCastIsTaken() {
		val p = pred(500, 1000)
		p.applyLocal(100.0, 300, 20.0)
		assertTrue(p.isStale(500, 400))
		assertFalse(p.isStale(400, 400))

		assertTrue(p.isStale(520, 1000)); assertFalse(p.isStale(420, 1000))
		assertFalse(p.isStale(700, 400))
	}

	@Test fun preCastWindowEndsAtGraceCap() {
		val p = pred(500, 1000)
		p.applyLocal(100.0, 0, 20.0)
		assertFalse(p.isStale(520, ResourcePredictor.GRACE_CAP_MS))
	}

	@Test fun applyLocalKeepsTheBeatAndFraction() {
		val p = pred(100, 1000, at = 0)
		p.applyLocal(50.0, 400, 20.0)
		assertEquals(0L, p.stepStartMs)
		assertEquals(0.4, p.frac(400), 1e-9)
		assertEquals(58.0, p.predicted!!, 1e-9)
		val q = pred(100, 1000, at = 0)
		q.applyLocal(50.0, 2300, 20.0)
		assertEquals(2000L, q.stepStartMs)
		assertEquals(90.0, q.pendingFrom!! - 50.0, 1e-9)
	}

	@Test fun serverNowCountsStepsOnTheStepStartBeat() {
		val p = pred(100, 1000, at = 300)
		assertEquals(100.0, p.serverNow(1200, 20.0)!!, 1e-9)
		assertEquals(120.0, p.serverNow(1260, 20.0)!!, 1e-9)
		assertEquals(140.0, p.serverNow(2300, 20.0)!!, 1e-9)
		assertEquals(1, p.landedSteps(300, 1300 - ResourcePredictor.LAND_SLACK_MS).toInt())
		assertEquals(0, p.landedSteps(300, 1300 - ResourcePredictor.LAND_SLACK_MS - 1).toInt())
	}

	@Test fun spamExtendsWindowAndTakesExpectedPostAtOnce() {
		val p = pred(900, 1000)
		p.applyLocal(50.0, 100, 20.0); p.applyLocal(50.0, 200, 20.0)
		assertEquals(100L + 1500 + 1000, p.pendingWindowEnd())
		p.applyLocal(50.0, 300, 20.0); p.applyLocal(50.0, 400, 20.0); p.applyLocal(50.0, 500, 20.0)
		assertEquals(100L + ResourcePredictor.PENDING_MAX_MS, p.pendingWindowEnd())
		assertTrue(p.isStale(850, 600))
		assertEquals(650.0, p.expectedPost(600)!!, 1e-9)
		val r = p.onServer(650, 1000, 600)
		assertTrue(r.accepted); assertNull(p.pendingFrom)
		assertEquals(250, p.takeObservedDrop())
	}

	private val hyperion = listOf(
		"§6Ability: Wither Impact §e§lRIGHT CLICK",
		"§7Teleports you §a10 blocks§7 ahead.",
		"§8Mana Cost: §3150",
		"§8Cooldown: §a0.2s",
		"",
		"§6Ability: Shadow Fury §e§lSNEAK RIGHT CLICK",
		"§8Mana Cost: §31,200",
		"§6Ability: Swing §e§lLEFT CLICK",
		"§8Mana Cost: §335",
	)

	@Test fun loreCostsPerTrigger() {
		val c = ManaCost.loreCosts(hyperion)
		assertEquals(mapOf(ManaCost.Trigger.RIGHT to 150, ManaCost.Trigger.SNEAK_RIGHT to 1200, ManaCost.Trigger.LEFT to 35), c)
		assertEquals(150, ManaCost.loreCostFor(c, left = false, sneaking = false))
		assertEquals(1200, ManaCost.loreCostFor(c, left = false, sneaking = true))
		assertEquals(35, ManaCost.loreCostFor(c, left = true, sneaking = false))
		val rightOnly = ManaCost.loreCosts(hyperion.take(4))
		assertEquals(150, ManaCost.loreCostFor(rightOnly, left = false, sneaking = true))
		assertNull(ManaCost.loreCostFor(rightOnly, left = true, sneaking = false))
		assertEquals(emptyMap<ManaCost.Trigger, Int>(), ManaCost.loreCosts(listOf("§8Mana Cost: §350")))
	}

	@Test fun costSourceOrderLoreLearnedCalc() {
		assertEquals(150 to ManaCost.Source.LORE, ManaCost.resolve(150, 99, 70))
		assertEquals(99 to ManaCost.Source.LEARNED, ManaCost.resolve(null, 99, 70))
		assertEquals(70 to ManaCost.Source.CALC, ManaCost.resolve(null, null, 70))
		assertNull(ManaCost.resolve(null, null, null))
		assertEquals("lore", ManaCost.Source.LORE.label)
	}

	@Test fun learnedCostsRoundTripForDisk() {
		val a = AbilityCostCache()
		assertTrue(a.learn(ManaCost.key("HYPERION", ManaCost.Trigger.RIGHT), 150, 140))
		assertFalse(a.learn(ManaCost.key("HYPERION", ManaCost.Trigger.RIGHT), 150, 140))
		a.learn(ManaCost.key("HYPERION", ManaCost.Trigger.SNEAK_RIGHT), null, 800)
		val b = AbilityCostCache(); b.loadLines(a.toLines() + listOf("junk", "X:RIGHT\tnope"))
		assertEquals(140, b.known("HYPERION:RIGHT")); assertEquals(800, b.known("HYPERION:SNEAK_RIGHT")); assertNull(b.known("X:RIGHT"))
	}
}
