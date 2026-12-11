// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.misc

import dev.ashtonite365.apex.features.misc.MiscRender
import dev.ashtonite365.apex.settings.MigrationMap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ZoomSensitivityTest {
	@Test fun scaleIsFovRatioOnlyWhileZoomed() {

		assertEquals(0.25, MiscRender.zoomSensitivityScale(true, 4, true), 1e-9)
		assertEquals(0.5, MiscRender.zoomSensitivityScale(true, 2, true), 1e-9)
		assertEquals(0.1, MiscRender.zoomSensitivityScale(true, 10, true), 1e-9)
	}

	@Test fun offOrNotZoomingRestoresFullSensitivity() {
		assertEquals(1.0, MiscRender.zoomSensitivityScale(false, 4, true), 1e-9)
		assertEquals(1.0, MiscRender.zoomSensitivityScale(true, 4, false), 1e-9)
		assertEquals(1.0, MiscRender.zoomSensitivityScale(false, 4, false), 1e-9)
	}

	@Test fun badFactorIsSafe() = assertEquals(1.0, MiscRender.zoomSensitivityScale(true, 0, true), 1e-9)

	@Test fun onlyOneToggleExistsAndLivesWithZoom() {
		val rows = MigrationMap.bundled().entries.filter { it.oldKey == "misc-render.zoom-scale-sensitivity" }
		assertEquals(1, rows.size, "a second copy of the option must not be added")
		assertEquals("misc.camera-zoom.zoom-scale-sensitivity", rows.single().newPath.toString())
		assertNotNull(MigrationMap.bundled()["misc-render.zoom-key"])
		assertNotNull(MigrationMap.bundled()["misc-render.zoom-factor"])
		assertTrue(rows.single().newPath.toString().startsWith("misc.camera-zoom."))
	}
}
