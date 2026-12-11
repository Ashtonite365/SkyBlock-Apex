// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.features.events.hoppity

import java.util.Base64
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EggScanTest {
	@Test fun foundLine() {
		assertEquals("Breakfast", EggScan.foundKind("HOPPITY'S HUNT You found a Chocolate Breakfast Egg in the Hub fountain!"))
		assertEquals("Déjeuner", EggScan.foundKind("HOPPITY'S HUNT You found a Chocolate Déjeuner Egg behind the bank!"))
		assertEquals("Supper", EggScan.foundKind("HOPPITY'S HUNT You found a Chocolate Supper Egg!"))
		assertNull(EggScan.foundKind("HOPPITY'S HUNT You found a Hitman Egg!"))
		assertNull(EggScan.foundKind("Someone said You found a Chocolate Lunch Egg"))
	}

	@Test fun sharedHeadLabels() {
		assertEquals("Breakfast/Brunch", EggScan.label("Brunch"))
		assertEquals("Lunch/Déjeuner", EggScan.label("Lunch"))
		assertEquals("Dinner/Supper", EggScan.label("Supper"))
	}

	@Test fun skinHashFromTextures() {
		val json = """{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/abc123"}}}"""
		assertEquals("abc123", EggScan.skinHash(Base64.getEncoder().encodeToString(json.toByteArray())))
		assertNull(EggScan.skinHash("not base64 json"))
	}

	private fun egg(x: Int, z: Int) = EggScan.Egg(BlockPos(x, 64, z), "Lunch/Déjeuner")

	@Test fun hideFoundNearAndFar() {
		val eggs = listOf(egg(2, 0), egg(10, 0), egg(20, 0), egg(300, 0))
		val me = Vec3(0.5, 64.5, 0.5)
		assertEquals(listOf(egg(10, 0), egg(20, 0)), EggScan.visible(eggs, setOf(BlockPos(20, 64, 0)), me, false, 3, 160))
		assertEquals(listOf(egg(10, 0)), EggScan.visible(eggs, setOf(BlockPos(20, 64, 0)), me, true, 3, 160))
		assertEquals(listOf(egg(2, 0), egg(10, 0), egg(20, 0)), EggScan.visible(eggs, emptySet(), me, true, 0, 160))
	}

	@Test fun routeNearestFirstThenOnward() {
		val r = EggScan.route(Vec3(0.0, 64.0, 0.0), listOf(egg(50, 0), egg(5, 0), egg(-20, 0), egg(30, 0)))
		assertEquals(listOf(egg(5, 0), egg(-20, 0), egg(30, 0), egg(50, 0)), r)
		assertEquals(emptyList<EggScan.Egg>(), EggScan.route(Vec3.ZERO, emptyList()))
	}

	@Test fun foundMarksNearestHeadInReach() {
		val heads = listOf(BlockPos(4, 64, 0) to "h1", BlockPos(1, 64, 1) to "h2", BlockPos(40, 64, 0) to "h3")
		assertEquals(BlockPos(1, 64, 1) to "h2", EggScan.nearestHead(heads, Vec3(0.5, 64.5, 0.5)))
		assertNull(EggScan.nearestHead(heads.takeLast(1), Vec3(0.5, 64.5, 0.5)))
	}

	@Test fun knownHeadsWithoutLearning() {
		val h = EggScan.KNOWN_HEADS.keys.first()
		assertEquals("Breakfast/Brunch", EggScan.classify(h, emptyMap()))
		assertEquals(3, EggScan.KNOWN_HEADS.size)
	}
	@Test fun onlyExactTexturesCount() {
		assertEquals(null, EggScan.classify("ff", emptyMap()))
		assertEquals(null, EggScan.classify(null, emptyMap()))
		assertEquals(null, EggScan.classify(EggScan.KNOWN_HEADS.keys.first().dropLast(1), emptyMap()))
		assertEquals("Lunch/Déjeuner", EggScan.classify("ff", mapOf("ff" to "Lunch/Déjeuner")))
		assertEquals(20, EggScan.MAX_MARKS)
	}
	@Test fun exactKindFromAppeared() {
		assertEquals("Brunch", EggScan.appearedKind("HOPPITY'S HUNT A Chocolate Brunch Egg has appeared!"))
		assertEquals("Supper", EggScan.exactKind("Dinner/Supper", setOf("Supper")))
		assertEquals("Dinner/Supper", EggScan.exactKind("Dinner/Supper", setOf("Dinner", "Supper")))
		assertEquals("Dinner/Supper", EggScan.exactKind("Dinner/Supper", emptySet()))
	}
	@Test fun realLogLines() {
		assertEquals("Supper", EggScan.appearedKind("HOPPITY'S HUNT A Chocolate Supper Egg has appeared!"))
		assertEquals("Déjeuner", EggScan.foundKind("HOPPITY'S HUNT You found a Chocolate Déjeuner Egg within the wither cage!"))
		assertEquals("Brunch", EggScan.foundKind("HOPPITY'S HUNT You found a Chocolate Brunch Egg within the red roof treehouse!"))
		assertEquals("Dinner", EggScan.foundKind("You have already collected this Chocolate Dinner Egg! Try again when it respawns!"))
		assertEquals(null, EggScan.foundKind("HOPPITY'S HUNT You found Able (COMMON)!"))
		assertEquals(null, EggScan.foundKind("There are no hidden Chocolate Rabbit Eggs nearby! Try again later!"))
	}
}
