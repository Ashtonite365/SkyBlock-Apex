package dev.ashtonite365.apex.test.features.inventory

import dev.ashtonite365.apex.features.inventory.EnchantColours
import dev.ashtonite365.apex.features.inventory.EnchantColours.Tier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EnchantTierTest {
	@Test fun tiers() {
		assertEquals(Tier.MAX, EnchantColours.tierOf(7, 7, false))
		assertEquals(Tier.MAX, EnchantColours.tierOf(8, 7, false))
		assertEquals(Tier.MAX_1, EnchantColours.tierOf(6, 7, false))
		assertEquals(Tier.MAX_2, EnchantColours.tierOf(5, 7, false))
		assertEquals(Tier.MAX_3, EnchantColours.tierOf(4, 7, false))
		assertEquals(Tier.LOWER, EnchantColours.tierOf(1, 7, false))
		assertEquals(Tier.ULTIMATE, EnchantColours.tierOf(1, 5, true))
		assertNull(EnchantColours.tierOf(3, null, false))
	}

	@Test fun linePieces() {
		val max = mapOf("Sharpness" to 7, "Critical" to 7)
		val p = EnchantColours.tierPieces("§d§lUltimate Wise V§9, §9Sharpness VII§9, §9Critical IV", { max[it] }) { it.ordinal }
		val coloured = p.filter { it.second != null }.map { it.first to it.second }
		assertEquals(listOf("Ultimate Wise V" to Tier.ULTIMATE.ordinal, "Sharpness VII" to Tier.MAX.ordinal, "Critical IV" to Tier.MAX_3.ordinal), coloured)
	}
}
