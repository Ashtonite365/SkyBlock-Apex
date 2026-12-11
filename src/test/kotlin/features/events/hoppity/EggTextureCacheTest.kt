// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.features.events.hoppity

import java.util.Base64
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EggTextureCacheTest {
	private fun raw(hash: String, salt: Int = 0) = Base64.getEncoder().encodeToString(
		"""{"timestamp":$salt,"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/$hash"}}}""".toByteArray())

	@Test fun decodesEachTextureOnce() {
		val c = EggTextureCache(EggScan::skinHash)
		val egg = raw(EggScan.KNOWN_HEADS.keys.first())
		val plain = raw("00ff")
		repeat(50) {
			assertEquals("Breakfast/Brunch", c.kindOf(egg, emptyMap()))
			assertNull(c.kindOf(plain, emptyMap()))
			assertNull(c.kindOf("garbage", emptyMap()))
		}
		assertNull(c.kindOf(null, emptyMap()))
		assertEquals(3, c.decodes)
	}

	@Test fun learningUpdatesWithoutDecoding() {
		val c = EggTextureCache(EggScan::skinHash)
		val learned = mutableMapOf<String, String>()
		val head = raw("abcd")
		assertNull(c.kindOf(head, learned))
		assertEquals("abcd", c.hashOf(head))
		learned["abcd"] = "Lunch/Déjeuner"
		assertEquals("Lunch/Déjeuner", c.kindOf(head, learned))
		learned["abcd"] = "Dinner/Supper"; c.learnedChanged()
		assertEquals("Dinner/Supper", c.kindOf(head, learned))
		assertEquals(1, c.decodes)
		c.clear()
		assertEquals("Dinner/Supper", c.kindOf(head, learned))
		assertEquals(2, c.decodes)
	}

	@Test fun scanClassificationIsTensOfMicroseconds() {
		val c = EggTextureCache(EggScan::skinHash)
		val heads = EggScan.KNOWN_HEADS.keys.map { raw(it) } + (0 until 297).map { raw("%064x".format(it), it) }
		val learned = mapOf<String, String>()
		repeat(2000) { for (h in heads) c.kindOf(h, learned) }
		val rounds = 5000
		var eggs = 0
		val t0 = System.nanoTime()
		repeat(rounds) { for (h in heads) if (c.kindOf(h, learned) != null) eggs++ }
		val perScanMicros = (System.nanoTime() - t0) / 1e3 / rounds
		println("EggScan classification: %.2f µs per 300-head scan".format(perScanMicros))
		assertEquals(3 * rounds, eggs)
		assertEquals(300, c.decodes)
		assertTrue(perScanMicros < 500, "per scan $perScanMicros µs")
	}
}
