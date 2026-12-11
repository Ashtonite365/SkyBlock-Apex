// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.settings

import dev.ashtonite365.apex.settings.LayoutOrder
import dev.ashtonite365.apex.settings.MainSection
import dev.ashtonite365.apex.settings.MigrationMap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SettingsResourcesTabTest {
	private val order = LayoutOrder.bundled
	private val map = MigrationMap.bundled()

	private fun layoutRows(): List<List<String>> =
		LayoutOrder::class.java.getResourceAsStream(LayoutOrder.RESOURCE)!!.bufferedReader().readLines()
			.filter { it.isNotBlank() && !it.startsWith("#") }
			.map { it.split('\t') }

	@Test fun resourcesTabExistsBeforeMisc() {
		assertTrue(MainSection.entries.contains(MainSection.RESOURCES))
		assertEquals(MainSection.MISC, MainSection.entries.last())
		val iRes = MainSection.entries.indexOf(MainSection.RESOURCES)
		val iMisc = MainSection.entries.indexOf(MainSection.MISC)
		assertTrue(iRes >= 0 && iRes < iMisc)
		assertTrue(order.subsections(MainSection.RESOURCES).containsAll(listOf(
			"custom-skyblock-textures", "hypixel-resource-pack", "connected-textures")))
	}

	@Test fun customSkyblockTexturesAreOnTheResourcesTab() {
		val keys = layoutRows().filter { it[0] == "resources" && it[2] == "custom-skyblock-textures" }.map { it[3] }
		assertTrue(keys.contains("custom-skyblock-textures.enabled"), "previously hidden group must be visible: $keys")
		assertTrue(keys.contains("custom-skyblock-textures.skulls-enabled"))
		assertTrue(keys.contains("custom-skyblock-textures.screen-layouts"))
		assertEquals("resources.custom-skyblock-textures.enabled", map["custom-skyblock-textures.enabled"]!!.newPath.toString())
	}

	@Test fun movedPackAndConnectedSettingsLiveOnResources() {
		assertEquals("resources.hypixel-resource-pack.skip-pack", map["hypixel-resource-pack.skip-pack"]!!.newPath.toString())
		assertEquals("resources.hypixel-resource-pack.classic-item-looks", map["hypixel-resource-pack.classic-item-looks"]!!.newPath.toString())
		assertEquals("resources.hypixel-resource-pack.keep-new-item-textures", map["hypixel-resource-pack.keep-new-item-textures"]!!.newPath.toString())
		assertEquals("resources.connected-textures.connected-glass", map["connected-textures.connected-glass"]!!.newPath.toString())
		assertEquals("resources.connected-textures.connected-blocks", map["connected-textures.connected-blocks"]!!.newPath.toString())
		assertEquals("resources.connected-textures.connected-far-terrain", map["connected-textures.connected-far-terrain"]!!.newPath.toString())
		val res = layoutRows().filter { it[0] == "resources" }.map { it[3] }
		assertTrue(res.any { it.startsWith("hypixel-resource-pack.") })
		assertTrue(res.any { it.startsWith("connected-textures.") })
	}

	@Test fun farTerrainStaysUnderMiscTexturesTerrain() {
		assertEquals("misc.textures-terrain.enabled", map["apex-far-terrain.enabled"]!!.newPath.toString())
		assertEquals("misc.textures-terrain.distance", map["apex-far-terrain.distance"]!!.newPath.toString())
		val miscTex = layoutRows().filter { it[0] == "misc" && it[2] == "textures-terrain" }.map { it[3] }
		assertTrue(miscTex.any { it.startsWith("apex-far-terrain.") }, miscTex.toString())
		assertFalse(miscTex.any { it.startsWith("connected-textures.") }, "connected textures must not remain with far terrain: $miscTex")
	}

	@Test fun savedValuesSurviveTheMove() {
		assertEquals("hypixel-resource-pack.skip-pack", map["hypixel-resource-pack.skip-pack"]!!.oldKey)
		assertEquals("connected-textures.connected-glass", map["connected-textures.connected-glass"]!!.oldKey)
		assertEquals("custom-skyblock-textures.enabled", map["custom-skyblock-textures.enabled"]!!.oldKey)
	}
}
