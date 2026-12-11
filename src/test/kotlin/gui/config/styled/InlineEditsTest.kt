package dev.ashtonite365.apex.gui.config.styled

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class InlineEditsTest {
	@Test fun typingAndBackspace() {
		val f = InlineEdits.Field("ab").type("c\u0007d").backspace()
		assertEquals("abc", f.text)
		assertEquals("12", InlineEdits.Field("", digitsOnly = true).type("1x2").text)
		assertEquals("ab", InlineEdits.Field("", max = 2).type("abc").text)
	}
	@Test fun visibleTail() {
		val w: (String) -> Int = { it.length }
		assertEquals("abc", InlineEdits.visible("abc", 5, w, true))
		assertEquals("…efgh", InlineEdits.visible("abcdefgh", 5, w, true))
		assertEquals("abcd…", InlineEdits.visible("abcdefgh", 5, w, false))
	}
	@Test fun steps() {
		assertEquals(1.5, InlineEdits.stepDecimal(1.0, 0.5, 1, false) { it })
		assertEquals(6.0, InlineEdits.stepDecimal(1.0, 0.5, 1, true) { it })
		assertEquals(100.milliseconds, InlineEdits.durationStep(0.seconds, 5.seconds))
		assertEquals(1.seconds, InlineEdits.durationStep(0.seconds, 60.seconds))
		assertEquals(60.seconds, InlineEdits.stepDuration(59.seconds, 0.seconds, 60.seconds, 1, true))
		assertEquals(0.seconds, InlineEdits.stepDuration(1.seconds, 0.seconds, 60.seconds, -1, true))
	}
}
