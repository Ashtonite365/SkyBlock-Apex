package dev.ashtonite365.apex.test.features.plus.slayer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.features.plus.slayer.SlayerPlusMerges
import dev.ashtonite365.apex.features.plus.slayer.SlayerProfitLogic
import dev.ashtonite365.apex.features.plus.fishing.PlusInventoryGains
import dev.ashtonite365.apex.util.plus.ProfitTracker

class SlayerProfitLogicTest {
	@Test
	fun lootLineStillParsesRareDrops() {
		assertEquals(1L to "Scorched Power Crystal", SlayerProfitLogic.parseLoot("RARE DROP! Scorched Power Crystal (+300% ✯ Magic Find)"))
		assertEquals(3L to "Revenant Viscera", SlayerProfitLogic.parseLoot("VERY RARE DROP! (3x Revenant Viscera)"))
		assertEquals(1L to "Wolf Tooth", SlayerProfitLogic.parseLoot("DROP! Wolf Tooth"))
		assertNull(SlayerProfitLogic.parseLoot("You received 32x Revenant Flesh"))
		assertNull(SlayerProfitLogic.parseLoot("Party > Foo: !warp"))
	}

	@Test
	fun bossKeysStaySeparate() {
		assertEquals("Revenant Horror IV", SlayerProfitLogic.bossKey("Revenant Horror IV"))
		assertEquals("Sven Packmaster III", SlayerProfitLogic.bossKey(" Sven Packmaster III "))
		assertEquals("Unknown", SlayerProfitLogic.bossKey(""))
		assertTrue(SlayerProfitLogic.bossKey("Tarantula Broodfather II") != SlayerProfitLogic.bossKey("Revenant Horror II"))
	}

	@Test
	fun coinGainOnlyCountsIncreases() {
		assertEquals(50.0, SlayerProfitLogic.coinGain(100.0, 150.0))
		assertNull(SlayerProfitLogic.coinGain(150.0, 100.0))
		assertNull(SlayerProfitLogic.coinGain(null, 100.0))
		assertNull(SlayerProfitLogic.coinGain(100.0, null))
		assertNull(SlayerProfitLogic.coinGain(100.0, 100.0))
	}

	@Test
	fun inventoryGainsCountCommonTokens() {
		val prev = mapOf("REVENANT_FLESH" to 10L, "WOLF_TOOTH" to 2L)
		val now = mapOf("REVENANT_FLESH" to 42L, "WOLF_TOOTH" to 2L, "NULL_SPHERE" to 5L)
		assertEquals(mapOf("REVENANT_FLESH" to 32L, "NULL_SPHERE" to 5L), PlusInventoryGains.gains(prev, now))
	}

	@Test
	fun profitPerHourIsPerBossAndSessionVsTotalStaySplit() {
		var now = 0L
		val store = linkedMapOf<String, ProfitTracker.Data>()
		fun tracker(boss: String) = ProfitTracker(
			"Slayer Profit ($boss)",
			{ store.getOrPut(boss) { ProfitTracker.Data() } },
			priceOf = { if (it == "REVENANT_FLESH") 1.0 else if (it == "SCORCHED") 100.0 else 0.0 },
			nowMillis = { now },
		)
		val rev = tracker("Revenant Horror IV")
		val sven = tracker("Sven Packmaster III")
		rev.addItem("REVENANT_FLESH", 32)
		now += 60_000
		rev.addCoins(100.0)
		now += 60_000
		rev.addItem("SCORCHED", 1)
		sven.addItem("WOLF_TOOTH", 64)
		now += 60_000
		sven.addCoins(10.0)
		assertEquals(32.0 + 100.0 + 100.0, rev.profit(), 1e-6)
		assertEquals(64.0 * 0.0 + 10.0, sven.profit(), 1e-6)
		assertEquals(120_000L, rev.session.activeMillis)
		assertEquals(60_000L, sven.session.activeMillis)
		rev.resetSession()
		assertEquals(0.0, rev.profit())
		rev.mode = ProfitTracker.Mode.TOTAL
		assertEquals(232.0, rev.profit(), 1e-6)
		sven.mode = ProfitTracker.Mode.TOTAL
		assertEquals(10.0, sven.profit(), 1e-6)
		assertTrue(store["Revenant Horror IV"]!!.items.containsKey("REVENANT_FLESH"))
		assertTrue(store["Sven Packmaster III"]!!.items.containsKey("WOLF_TOOTH"))
		assertTrue(store["Revenant Horror IV"] !== store["Sven Packmaster III"])
	}

	@Test
	fun legacyProfitJsonFoldsUnderLegacyBoss() {
		val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
		val legacy = """{"items":{"FOO":2},"coins":3.5,"activeMillis":9,"events":1}"""
		val store = json.decodeFromString(SlayerPlusMerges.ProfitStoreSerializer, legacy)
		assertEquals(setOf("Legacy"), store.bosses.keys)
		assertEquals(2L, store.bosses["Legacy"]!!.items["FOO"])
		assertEquals(3.5, store.bosses["Legacy"]!!.coins)
		val modern = """{"bosses":{"Revenant Horror IV":{"items":{"BAR":1},"coins":0.0,"activeMillis":0,"events":0}}}"""
		val store2 = json.decodeFromString(SlayerPlusMerges.ProfitStoreSerializer, modern)
		assertEquals(setOf("Revenant Horror IV"), store2.bosses.keys)
		assertEquals(1L, store2.bosses["Revenant Horror IV"]!!.items["BAR"])
	}
}
