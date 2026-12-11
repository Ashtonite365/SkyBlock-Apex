package dev.ashtonite365.apex.test.gui.config

import dev.ashtonite365.apex.test.testutil.RepoFile
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EditRoutingTest {
	@Test fun everyEditorIsInline() {
		val screen = RepoFile("src/main/kotlin/gui/config/styled/StyledSettingsScreen.kt").readText()
		assertFalse("getOptionEditor" in screen)
		assertFalse("\"Edit…\"" in screen)
		for (h in listOf("ColourHandler", "KeyBindingHandler", "StringHandler", "IntegerInputHandler", "DecimalHandler", "DurationHandler", "HudMetaHandler"))
			assertTrue("is dev.ashtonite365.apex.gui.config.$h ->" in screen, h)
		assertTrue("ApexWaypointManagerHandler ->" in screen && "Line.WpAdd" in screen)
		val cfg = RepoFile("src/main/java/dev/ashtonite365/apex/util/data/ManagedConfig.kt").readText()
		assertFalse("getOptionEditor" in cfg || "EditorScreen" in cfg)
	}
}
