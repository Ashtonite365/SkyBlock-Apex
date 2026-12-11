package dev.ashtonite365.apex.gui.config.styled

import dev.ashtonite365.apex.features.menus.style.StylePalette
import dev.ashtonite365.apex.gui.config.RiskLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RiskOutlineTest {
	@Test fun noOutlineWithoutRisk() {
		for (p in listOf(StylePalette.VANILLA, StylePalette.SKYGLASS, StylePalette.FORGE_DARK, StylePalette.FORGE_LIGHT))
			assertNull(RiskOutline.colour(RiskLevel.NONE, p))
	}
	@Test fun redAndPurplePerLook() {
		assertEquals(RiskOutline.RED_PLAIN, RiskOutline.colour(RiskLevel.GREY_AREA, StylePalette.VANILLA))
		assertEquals(RiskOutline.PURPLE_PLAIN, RiskOutline.colour(RiskLevel.RISKY, StylePalette.VANILLA))
		assertEquals(RiskOutline.RED_GLASS, RiskOutline.colour(RiskLevel.GREY_AREA, StylePalette.SKYGLASS))
		assertEquals(RiskOutline.PURPLE_GLASS, RiskOutline.colour(RiskLevel.RISKY, StylePalette.SKYGLASS))
		assertEquals(RiskOutline.RED_FORGE, RiskOutline.colour(RiskLevel.GREY_AREA, StylePalette.FORGE_DARK))
		assertEquals(RiskOutline.PURPLE_FORGE, RiskOutline.colour(RiskLevel.RISKY, StylePalette.FORGE_LIGHT))
	}
	@Test fun roundedLikeEachLook() {
		assertEquals(5, RiskOutline.radius(StylePalette.SKYGLASS))
		assertEquals(3, RiskOutline.radius(StylePalette.FORGE_DARK))
		assertEquals(3, RiskOutline.radius(StylePalette.FORGE_LIGHT))
		assertEquals(0, RiskOutline.radius(StylePalette.VANILLA))
	}
}
