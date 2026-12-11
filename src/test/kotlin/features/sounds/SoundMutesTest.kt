package dev.ashtonite365.apex.features.sounds

import dev.ashtonite365.apex.util.SkyBlockIsland
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SoundMutesTest {
	private val v = SoundMutes.VACUUM.copy(enabled = { true })
	private val wither = "minecraft:entity.wither.shoot"

	@Test fun vacuumOnlyOnTheGardenWhileHoldingOne() {
		assertTrue(v.mutes(wither, SoundMutes.Ctx(SkyBlockIsland.GARDEN, "SKYMART_TURBO_VACUUM")))
		assertFalse(v.mutes(wither, SoundMutes.Ctx(SkyBlockIsland.GARDEN, "FARMING_WAND")))
		assertFalse(v.mutes(wither, SoundMutes.Ctx(null, "SKYMART_VACUUM")))
		assertFalse(v.mutes("minecraft:entity.wither.ambient", SoundMutes.Ctx(SkyBlockIsland.GARDEN, "SKYMART_VACUUM")))
		assertFalse(SoundMutes.VACUUM.copy(enabled = { false }).mutes(wither, SoundMutes.Ctx(SkyBlockIsland.GARDEN, "SKYMART_VACUUM")))
	}

	@Test fun everyMoveRowLivesOnTheSoundsTab() {
		val rows = java.io.File(System.getProperty("apex.projectDir")!!).resolve("src/main/resources/assets/apex/settings/migration-map.tsv").readLines().map { it.split('\t') }
		for (key in SoundMutes.MOVED + "sounds.mute-vacuum-sound") {
			val r = rows.filter { it[0] == key }
			assertTrue(r.size == 1 && r[0][1].startsWith("sounds."), "$key -> $r")
		}
	}
}
