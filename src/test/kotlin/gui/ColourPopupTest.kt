package dev.ashtonite365.apex.gui

import dev.ashtonite365.apex.gui.config.styled.ColourPopup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ColourPopupTest {
	@Test fun hexRoundTripsAndKeepsAlpha() {
		val c = ColourPopup.parseHex("#FF0000", 200)!!
		assertEquals("#FF0000", c.hex); assertEquals(200, c.a)
		assertEquals(0x80, ColourPopup.parseHex("8000FF00", 1)!!.a)
		assertNull(ColourPopup.parseHex("#GG0000", 255))
	}

	@Test fun partsAndPicking() {
		assertEquals(ColourPopup.Part.OUTSIDE, ColourPopup.partAt(10, 10, 5.0, 5.0))
		val sq = ColourPopup.partAt(10, 10, 10.0 + ColourPopup.PAD, 10.0 + ColourPopup.PAD)
		assertEquals(ColourPopup.Part.SQUARE, sq)
		val p = ColourPopup.pick(ColourPopup.Hsva(0f, 1f, 1f, 255), sq, 10, 10, 10.0 + ColourPopup.PAD, 10.0 + ColourPopup.PAD)
		assertEquals(0f, p.s); assertEquals(1f, p.v)
		val (x, y) = ColourPopup.place(1000, 500, 400, 300)
		assertEquals(400 - ColourPopup.W - 4, x); assertEquals(300 - ColourPopup.H - 4, y)
	}
}
