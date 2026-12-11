// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.misc

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.features.misc.AttackerPick
import dev.ashtonite365.apex.features.misc.BarFormulas
import dev.ashtonite365.apex.features.misc.ManaModifiers
import dev.ashtonite365.apex.features.misc.BarPredictLog
import dev.ashtonite365.apex.features.misc.HitPrediction
import dev.ashtonite365.apex.features.misc.HitPrediction.Fallback
import dev.ashtonite365.apex.features.misc.ManaCost
import dev.ashtonite365.apex.features.misc.ResourcePredictor
import dev.ashtonite365.apex.features.combat.AbilityCooldowns
import dev.ashtonite365.apex.test.testutil.ItemResources
import dev.ashtonite365.apex.util.skyblock.AbilityUtils

class BarPredictionTest {
	private fun pred(v: Int, max: Int, at: Long = 0) = ResourcePredictor().apply { onServer(v, max, at) }

	@Test fun fillsTowardNextStepWithoutOvershoot() {
		val p = pred(100, 1000)
		p.advance(500, 20.0); assertEquals(110.0, p.predicted!!, 1e-9)
		p.advance(1000, 20.0); assertEquals(120.0, p.predicted!!, 1e-9)
		p.advance(5000, 20.0); assertEquals(120.0, p.predicted!!, 1e-9)
		val q = pred(995, 1000)
		q.advance(900, 20.0); assertEquals(1000.0, q.predicted!!, 1e-9)
	}

	@Test fun valueAboveMaxIsNotCutForHealth() {
		val p = pred(1200, 1000)
		p.advance(5000, 50.0)
		assertEquals(1200.0, p.predicted!!, 1e-9)
	}

	@Test fun displayMovesOnHundredMsTicks() {
		val p = pred(100, 1000)
		p.advance(130, 10.0); val a = p.predicted!!
		assertFalse(p.advance(199, 10.0)); assertEquals(a, p.predicted!!, 1e-9)
		assertTrue(p.advance(200, 10.0)); assertEquals(102.0, p.predicted!!, 1e-9)
		assertEquals(101.0, a, 1e-9)
		assertEquals(100L, ResourcePredictor.TICK_MS)
	}

	@Test fun healthRegenFormula() {
		assertEquals(16.5, BarFormulas.healthRegenPerSecond(1500), 1e-9)
		assertEquals(33.0, BarFormulas.healthRegenPerSecond(1500, 200.0), 1e-9)
		assertEquals(79.5, BarFormulas.healthRegenPerSecond(2465, 304.0), 0.5)
		assertEquals(125.0, BarFormulas.parseHealthRegen(listOf("Stats:", " Health Regen: 125")))
		assertEquals(304.0, BarFormulas.parseHealthRegen(listOf(" Health Regen: ❣304")))
		assertEquals(40, BarFormulas.parseTrueDefense(listOf(" True Defense: ❂40")))
		assertNull(BarFormulas.parseHealthRegen(listOf("Speed: 100")))
	}

	@Test fun snapsWhenMoreThanOneOff() {
		val p = pred(100, 1000)
		p.advance(500, 20.0)
		val near = p.onServer(111, 1000, 500)
		assertTrue(near.accepted); assertFalse(near.snapped)
		assertEquals(111.0, p.predicted!!, 1e-9)
		p.advance(600, 20.0)
		val far = p.onServer(150, 1100, 600)
		assertTrue(far.snapped); assertEquals(150.0, p.predicted!!, 1e-9); assertEquals(1100, p.max)
	}

	@Test fun graceClearsOnFirstLowerReading() {
		val p = pred(500, 1000)
		p.advance(900, 20.0)
		p.applyLocal(100.0, 900, 20.0)
		assertFalse(p.onServer(520, 1000, 1100).accepted)
		assertEquals(418.0, p.predicted!!, 1e-9)
		assertTrue(p.onServer(410, 1000, 1200).accepted)
		assertNull(p.pendingFrom)
		assertEquals(410.0, p.predicted!!, 1e-9)
	}

	@Test fun graceHasHardCapUnderSpam() {
		val p = pred(1000, 1000)
		p.advance(0, 20.0)
		var t = 0L
		while (t < 1400) { p.applyLocal(50.0, t, 20.0); assertFalse(p.onServer(1000, 1000, t + 50).accepted); t += 100 }
		assertFalse(p.onServer(1000, 1000, ResourcePredictor.GRACE_CAP_MS).accepted)
		assertTrue(p.onServer(1000, 1000, ResourcePredictor.PENDING_MAX_MS).accepted)
		assertEquals(1000.0, p.predicted!!, 1e-9)
	}

	@Test fun castSubtractsFromLatestReadingNotDisplay() {
		val p = pred(100, 1000, at = 0)
		p.advance(900, 20.0)
		assertEquals(118.0, p.predicted!!, 1e-9)
		p.applyLocal(50.0, 900, 20.0)
		assertEquals(68.0, p.predicted!!, 1e-9)
		assertEquals(100.0, p.pendingFrom!!, 1e-9)
		val q = pred(100, 1000, at = 0)
		q.applyLocal(50.0, 2100, 20.0)
		assertEquals(92.0, q.predicted!!, 1e-9)
	}

	@Test fun phaseLearntFromCloseIncreasesAndKeptOnCast() {
		val p = pred(100, 1000, at = 300)
		p.advance(300, 20.0)
		p.onServer(120, 1000, 1300); assertEquals(300.0, p.phase!!, 1e-9)
		p.onServer(140, 1000, 2400)
		assertEquals(330.0, p.phase!!, 1e-9)
		p.onServer(160, 1000, 4000)
		assertEquals(330.0, p.phase!!, 1e-9)
		p.applyLocal(50.0, 4100, 20.0)
		assertEquals(330.0, p.phase!!, 1e-9)
		p.onServer(130, 1000, 4330)
		assertNull(p.pendingFrom)
		assertEquals(330.0, p.phase!!, 1e-9)
	}

	@Test fun manaCostParseAndSubtract() {
		val abilities = AbilityUtils.abilitiesIn(ItemResources.loadItem("aspect-of-the-void"))
		assertEquals(23, AbilityCooldowns.pickAbility(abilities, false)?.manaCost)
		assertEquals(90, AbilityCooldowns.pickAbility(abilities, true)?.manaCost)
		assertEquals(77.0, ManaCost.afterUse(100.0, 23))
		assertNull(ManaCost.afterUse(20.0, 23))
		assertNull(ManaCost.afterUse(100.0, null))
	}

	@Test fun ultimateWiseEachLevel() {
		assertEquals(0, ManaModifiers.ultimateWiseLevel(listOf("Sharpness V")))
		val expect = listOf(150, 135, 120, 105, 90, 75)
		for (lvl in 0..5) {
			val r = listOf("", "I", "II", "III", "IV", "V")[lvl]
			if (lvl > 0) assertEquals(lvl, ManaModifiers.ultimateWiseLevel(listOf("Ultimate Wise $r, Sharpness VI")))
			assertEquals(expect[lvl], ManaModifiers.expectedCost(150, lvl, false))
		}
	}

	@Test fun wiseDragonSetIsTwoThirds() {
		val set = listOf("WISE_DRAGON_HELMET", "WISE_DRAGON_CHESTPLATE", "WISE_DRAGON_LEGGINGS", "WISE_DRAGON_BOOTS")
		assertTrue(ManaModifiers.wiseDragonSet(set))
		assertFalse(ManaModifiers.wiseDragonSet(set.take(3) + "DARK_GOGGLES"))
		assertEquals(100, ManaModifiers.expectedCost(150, 0, true))
		assertEquals(50, ManaModifiers.expectedCost(150, 5, true))
		val cache = dev.ashtonite365.apex.features.misc.AbilityCostCache()
		cache.learn("k", 150, 60)
		assertEquals(60, cache.cost("k", ManaModifiers.expectedCost(150, 5, true)))
	}

	@Test fun manaRegenModifiers() {
		assertEquals(20.0, BarFormulas.manaRegenPerSecond(1000, ManaModifiers.Regen()), 1e-9)
		assertEquals(2.25, ManaModifiers.deployableMultiplier(listOf("Mana Flux 30s", "Plasmaflux 50s")), 1e-9)
		assertEquals(2.0, ManaModifiers.deployableMultiplier(listOf("Overflux 10s")), 1e-9)
		assertEquals(1.5, ManaModifiers.deployableMultiplier(listOf("Alert Flare")), 1e-9)
		assertEquals(1.0, ManaModifiers.deployableMultiplier(listOf("Zombie")), 1e-9)
		assertEquals(45.0, BarFormulas.manaRegenPerSecond(1000, ManaModifiers.Regen(0.0, 2.25)), 1e-9)
		assertEquals(32.0, BarFormulas.manaRegenPerSecond(1000, ManaModifiers.Regen(40.0, 1.0, 4.0)), 1e-9)
	}

	@Test fun learnedRegenCorrectsTheModel() {
		val p = pred(100, 1000, at = 0)
		p.advance(0, 20.0)
		p.onServer(130, 1000, 1000)
		assertNull(p.learnedRatio)
		p.onServer(160, 1000, 2000)
		assertEquals(1.5, p.learnedRatio!!, 1e-9)
		assertEquals(30.0, p.perStep(20.0), 1e-9)
	}

	@Test fun logLines() {
		val r = ResourcePredictor.Reading(425, 432.4, 7.4, true, true)
		assertEquals("1000 mana reading value=425 shown=432.4 drift=7.4 snap phase=- stepStartMs=- frac=0.00", BarPredictLog.reading(1000, "mana", r))
		assertEquals("5 mana event cast", BarPredictLog.event(5, "mana", "cast"))
		assertEquals("barpredict-2026-11-02.log", BarPredictLog.fileName(java.time.LocalDate.of(2026, 11, 2)))
	}

	@Test fun defenseReduction() {
		assertEquals(0.5, BarFormulas.reduction(100.0), 1e-9)
		assertEquals(50.0, BarFormulas.afterDefense(100.0, 100.0), 1e-9)
		assertEquals(100.0, BarFormulas.afterDefense(100.0, 0.0), 1e-9)
		assertEquals(25.0, BarFormulas.afterTrueDefense(100.0, 300.0), 1e-9)
	}

	private val ctx = HitPrediction.Context(1, "[Lv15] Zombie 100/100❤", false, false, false, 100)
	private val zombie = { n: String -> if (n == "Zombie") HitPrediction.MobFacts(120.0) else null }

	@Test fun knownMobHitIsReducedByDefense() {
		assertEquals(60.0 to null, HitPrediction.predict(ctx, zombie))
		assertEquals(1200.0, HitPrediction.parseDamage("1,200"))
		assertNull(HitPrediction.parseDamage("100-200"))
	}

	@Test fun normalTrueAndMixedHits() {

		assertEquals(100.0, HitPrediction.hitLoss(100.0, 0.0, 0.0, 0.0), 1e-9)
		assertEquals(50.0, HitPrediction.hitLoss(100.0, 0.0, 100.0, 500.0), 1e-9)
		assertEquals(25.0, HitPrediction.hitLoss(100.0, 0.0, 300.0, 0.0), 1e-9)

		assertEquals(100.0, HitPrediction.hitLoss(0.0, 100.0, 900.0, 0.0), 1e-9)
		assertEquals(80.0, HitPrediction.hitLoss(0.0, 100.0, 900.0, 25.0), 1e-9)
		assertEquals(50.0, HitPrediction.hitLoss(0.0, 100.0, 0.0, 100.0), 1e-9)

		assertEquals(50.0 + 40.0, HitPrediction.hitLoss(200.0, 80.0, 300.0, 100.0), 1e-9)
		assertEquals((50.0 + 40.0) * 0.9 - 5, HitPrediction.hitLoss(200.0, 80.0, 300.0, 100.0, 10.0, 5.0), 1e-9)
		val mixed = ctx.copy(trueDefense = 100)
		assertEquals(60.0 + 10.0, HitPrediction.predict(mixed) { HitPrediction.MobFacts(120.0, 20.0) }.first!!, 1e-9)
		val trueOnly = ctx.copy(defense = null, trueDefense = 0)
		assertEquals(20.0, HitPrediction.predict(trueOnly) { HitPrediction.MobFacts(null, 20.0) }.first!!, 1e-9)
	}

	@Test fun unchangedMidStepReadingDoesNotSnap() {
		val p = ResourcePredictor()
		p.onServer(100, 1000, 0); p.advance(0, 40.0)
		p.onServer(140, 1000, 1000)
		val r = p.onServer(140, 1000, 1500)
		assertTrue(r.accepted); assertFalse(r.snapped)
		assertEquals(1000L, r.stepStartMs); assertEquals(0.5, r.frac, 1e-9)
		assertEquals(160.0, p.valueAt(1500, 40.0)!!, 1e-9)
	}

	@Test fun eachStepFillsOverAFullSecond() {
		val p = ResourcePredictor()
		p.onServer(100, 1000, 0); p.advance(0, 40.0)
		p.onServer(140, 1000, 1000)
		assertEquals(150.0, p.valueAt(1250, 40.0)!!, 1e-9)
		assertEquals(170.0, p.valueAt(1750, 40.0)!!, 1e-9)
		assertEquals(180.0, p.valueAt(2000, 40.0)!!, 1e-9)
		assertEquals(180.0, p.valueAt(2600, 40.0)!!, 1e-9)
	}

	@Test fun midStepCastDoesNotSkewTheRatio() {
		val p = ResourcePredictor()
		p.onServer(100, 1000, 0); p.advance(0, 40.0)
		p.onServer(140, 1000, 1000); p.onServer(180, 1000, 2000)
		assertEquals(1.0, p.learnedRatio!!, 1e-9)
		p.applyLocal(50.0, 2400, 40.0)
		p.onServer(170, 1000, 3000)
		p.onServer(210, 1000, 3400)
		p.onServer(250, 1000, 4600)
		assertEquals(1.0, p.learnedRatio!!, 1e-9)
		p.onServer(400, 1000, 5600)
		assertEquals(1.0, p.learnedRatio!!, 1e-9)
	}

	@Test fun twoMatchingGainsSnapTheRatio() {
		val p = ResourcePredictor()
		p.onServer(100, 1000, 0); p.advance(0, 40.0)
		p.onServer(146, 1000, 1000); p.advance(1000, p.perStep(40.0)); p.onServer(192, 1000, 2000)
		assertEquals(46.0 / 40.0, p.learnedRatio!!, 1e-9)
	}

	@Test fun behindNeverShowsMoreThanTheServer() {
		val p = ResourcePredictor().apply { runBehind = true }
		p.onServer(100, 1000, 0); p.advance(0, 40.0)
		p.onServer(140, 1000, 1000)
		for (t in 1000L..3000L step 50) assertTrue(p.valueAt(t, 40.0)!! <= 140.0)
		assertEquals(100.0, p.valueAt(1000, 40.0)!!, 1e-9)
		assertEquals(120.0, p.valueAt(1500, 40.0)!!, 1e-9)
		p.applyLocal(30.0, 1600, 40.0)
		assertTrue(p.valueAt(1600, 40.0)!! <= p.serverNow(1600, 40.0)!!)
	}

	@Test fun attackerPick() {
		fun c(id: Int, d: Double, tag: String?, type: String = "Zombie", facing: Boolean = false, swing: Boolean = false, hurt: Boolean = false) =
			AttackerPick.Candidate(id, d, facing, swing, false, hurt, tag, type, island = "hub")
		val repo = listOf(
			AttackerPick.RepoMob("Graveyard Zombie", "Zombie", "Hub", 120.0, null),
			AttackerPick.RepoMob("Crypt Ghoul", "Zombie", "Spider's Den", 350.0, null),
			AttackerPick.RepoMob("Splitter Spider", "Spider", "Spider's Den", 200.0, null))

		val tagged = AttackerPick.pick(listOf(c(1, 2.0, "[Lv1] Zombie 100/100❤", swing = true), c(2, 1.0, null)), repo)!!
		assertEquals(1, tagged.candidate.id); assertTrue(tagged.reason.startsWith("tag"))

		val untagged = AttackerPick.pick(listOf(c(3, 3.0, null, facing = true)), repo)!!
		assertEquals("Graveyard Zombie", untagged.name)
		assertNull(AttackerPick.pick(listOf(c(4, 3.9, null)), repo))

		assertEquals(6, AttackerPick.pick(listOf(c(5, 1.0, null, "Spider"), c(6, 3.0, null, hurt = true)), repo)!!.candidate.id)
		assertNull(AttackerPick.bestMatch(c(7, 1.0, null, "Creeper"), repo))
	}

	@Test fun fallbacks() {
		fun why(c: HitPrediction.Context, l: (String) -> HitPrediction.MobFacts? = zombie) = HitPrediction.predict(c, l).second
		assertEquals(Fallback.ENVIRONMENT, why(ctx.copy(environmental = true)))
		assertEquals(Fallback.DUNGEON, why(ctx.copy(inDungeon = true)))
		assertEquals(Fallback.EXCLUDED_AREA, why(ctx.copy(excludedArea = true)))
		assertEquals(Fallback.NO_ATTACKER, why(ctx.copy(nearbyMobs = 0)))
		assertNull(why(ctx.copy(nearbyMobs = 2)))
		assertEquals(Fallback.NO_NAMETAG, why(ctx.copy(nametag = null)))
		assertEquals(Fallback.MODIFIED_MOB, why(ctx.copy(nametag = "[Lv15] Enraged Zombie 100/100❤")))
		assertEquals(Fallback.UNKNOWN_MOB, why(ctx.copy(nametag = "[Lv15] Ghoul 100/100❤")))
		assertEquals(Fallback.NO_DAMAGE_DATA, why(ctx) { HitPrediction.MobFacts(null) })
		assertEquals(Fallback.UNKNOWN_TRUE_DEFENSE, why(ctx) { HitPrediction.MobFacts(50.0, 20.0) })
		assertEquals(Fallback.UNKNOWN_DEFENSE, why(ctx.copy(defense = null)))
	}
}
