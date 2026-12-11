// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.fishing

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.features.fishing.FishingPlusPorts

class FishingPlusPortsTest {
	@Test
	fun chumTags() {
		assertTrue(FishingPlusPorts.isChumTag("Bob's Chum Bucket", "Jordan", false))
		assertFalse(FishingPlusPorts.isChumTag("Jordan's Chum Bucket", "Jordan", false))
		assertTrue(FishingPlusPorts.isChumTag("Jordan's Chumcap Bucket", "Jordan", true))
		assertTrue(FishingPlusPorts.isChumTag("3/10 Chums", "Jordan", false))
		assertFalse(FishingPlusPorts.isChumTag("Squid", "Jordan", false))
	}

	@Test
	fun banshee() {
		assertTrue(FishingPlusPorts.isBansheePitch(0.2857143f))
		assertFalse(FishingPlusPorts.isBansheePitch(1.0f))
	}
}
