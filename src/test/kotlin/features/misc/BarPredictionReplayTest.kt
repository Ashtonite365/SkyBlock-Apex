// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.misc

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.features.misc.AbilityCostCache
import dev.ashtonite365.apex.features.misc.BarFormulas
import dev.ashtonite365.apex.features.misc.BarPredictLog
import dev.ashtonite365.apex.features.misc.ResourcePredictor

class BarPredictionReplayTest {
	private class Server(var mana: Double, var max: Int, val mult: Double, val phase: Long) {
		fun tick(prev: Long, now: Long) {
			val steps = Math.floorDiv(now - phase, 1000L) - Math.floorDiv(prev - phase, 1000L)
			repeat(steps.toInt()) { mana = minOf(max.toDouble(), mana + max * 0.02 * mult) }
		}
	}

	private class Run(val server: Server, val lag: Long = 150) {
		val p = ResourcePredictor(cutAboveMax = true)
		val costs = AbilityCostCache()
		private val inFlight = ArrayDeque<Triple<Long, Int, Int>>()

		var worstOvershoot = 0.0

		var worstStepDrift = 0.0
		var bar: Int = server.mana.toInt()
		private var t = 0L
		private var pendingKey: Pair<String, Int?>? = null
		val log = mutableListOf<String>()

		fun rate() = p.perStep(BarFormulas.manaRegenPerSecond(p.max ?: 0))

		fun run(until: Long, check: Boolean = true) {
			while (t < until) {
				val next = t + 50
				server.tick(t, next)
				if ((next / 50) % 10 == 0L || (Math.floorMod(next - server.phase, 1000L) < 50))
					inFlight += Triple(next + lag, server.mana.toInt(), server.max)
				while (inFlight.isNotEmpty() && inFlight.first().first <= next) {
					val (_, v, m) = inFlight.removeFirst()
					val prevBar = bar; bar = v
					p.advance(next, rate())
					val r = p.onServer(v, m, next)
					log += BarPredictLog.reading(next, "mana", r)
					if (r.accepted) {
						val d = p.takeObservedDrop()
						pendingKey?.let { (k, lore) -> if (d != null) costs.learn(k, lore, d) }
						pendingKey = null
						if (check && v > prevBar && v < m && r.drift != null) worstStepDrift = maxOf(worstStepDrift, abs(r.drift!!))
					}
				}
				t = next
				p.advance(t, rate())
				if (check && pendingKey == null) worstOvershoot = maxOf(worstOvershoot, p.predicted!! - minOf(p.max!!.toDouble(), bar + rate()))
			}
		}

		fun use(lore: Int, real: Int, key: String = "Hyperion:Wither Impact") {
			val cost = costs.cost(key, lore)!!
			pendingKey = key to lore
			p.applyLocal(cost.toDouble(), t, rate())
			server.mana -= real
		}
	}

	@Test fun steadyRegenNeverOvershootsAndLandsOnSteps() {
		val r = Run(Server(81.0, 767, 1.5, 370))
		r.p.onServer(81, 767, 0)
		r.run(3500, check = false)
		r.run(20_000)
		assertTrue(r.worstOvershoot <= 1.0, "overshoot ${r.worstOvershoot}")
		assertTrue(r.worstStepDrift <= 2.0, "step drift ${r.worstStepDrift}")
		assertEquals(767 * 0.02 * 1.5, r.p.perStep(BarFormulas.manaRegenPerSecond(767)), 1.0)
	}

	@Test fun toolSwapsUseTheNewMaxAtOnce() {
		val s = Server(300.0, 767, 1.5, 120)
		val r = Run(s); r.p.onServer(300, 767, 0)
		r.run(3500, check = false)
		for (i in 0 until 6) {
			s.max = if (s.max == 767) 377 else 767
			s.mana = minOf(s.mana, s.max.toDouble())
			r.run(r.p.serverMs + 2000)
		}
		assertTrue(r.worstOvershoot <= 1.0, "overshoot ${r.worstOvershoot}")
	}

	@Test fun abilityCostIsLearntAndResyncIsNotBlocked() {
		val s = Server(700.0, 767, 1.5, 640)
		val r = Run(s); r.p.onServer(700, 767, 0)
		r.run(3500, check = false)
		r.use(lore = 150, real = 75)
		r.run(6000)
		assertEquals(75, r.costs.known("Hyperion:Wither Impact"))
		repeat(5) { r.use(lore = 150, real = 75); r.run(r.p.serverMs + 1600) }
		assertTrue(r.worstOvershoot <= 1.0, "overshoot ${r.worstOvershoot}\n" + r.log.joinToString("\n"))
	}
}

class HealthReplayTest {
	@Test fun hitUnderestimateResyncsOnFirstLowerBar() {
		val p = ResourcePredictor()
		p.onServer(1726, 2115, 0)
		p.applyLocal(6.1, 1000, 0.0)
		assertTrue(p.onServer(1713, 2115, 1150).snapped)
		assertEquals(1713.0, p.predicted!!, 1e-9)
	}

	@Test fun respawnJumpResyncsImmediately() {
		val p = ResourcePredictor()
		p.onServer(400, 2115, 0)
		p.applyLocal(5.0, 1000, 0.0)
		assertTrue(p.onServer(2115, 2115, 1100).accepted)
		assertEquals(2115.0, p.predicted!!, 1e-9)
	}
}
