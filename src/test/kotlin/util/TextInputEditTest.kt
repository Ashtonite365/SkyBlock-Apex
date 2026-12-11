// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.util

import com.mojang.blaze3d.platform.InputConstants
import dev.ashtonite365.apex.keybindings.InputModifiers
import dev.ashtonite365.apex.util.TextInputEdit
import dev.ashtonite365.apex.util.TextInputEdit.Command
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TextInputEditTest {
	private fun buf(text: String, max: Int = 32, digits: Boolean = false, caret: Int = text.length, sel: Int = -1) =
		TextInputEdit.Buffer(text, max, digits, caret, sel).clamped()

	@Test fun sanitizeDropsNewlinesAndCaps() {
		assertEquals("ab cd", TextInputEdit.sanitize("ab\r\n cd\n", 32))
		assertEquals("abc", TextInputEdit.sanitize("abcdef", 3))
		assertEquals("123", TextInputEdit.sanitize("1a2\n3", 8, digitsOnly = true))
		assertEquals("", TextInputEdit.sanitize("\n\r", 8))
	}

	@Test fun shortcutsNeedControl() {
		assertEquals(Command.PASTE, TextInputEdit.command(InputConstants.KEY_V, true))
		assertEquals(Command.COPY, TextInputEdit.command(InputConstants.KEY_C, true))
		assertEquals(Command.CUT, TextInputEdit.command(InputConstants.KEY_X, true))
		assertEquals(Command.SELECT_ALL, TextInputEdit.command(InputConstants.KEY_A, true))
		assertNull(TextInputEdit.command(InputConstants.KEY_V, false))
		assertNull(TextInputEdit.command(InputConstants.KEY_E, true))
		assertEquals(Command.PASTE, TextInputEdit.command(InputConstants.KEY_V, TextInputEdit.controlDown(InputModifiers.of(ctrl = true))))
		assertNull(TextInputEdit.command(InputConstants.KEY_V, TextInputEdit.controlDown(InputModifiers.none())))
	}

	@Test fun pasteAppendsAndRespectsMax() {
		val r = buf("ab", max = 5).apply(Command.PASTE, "c\nde")
		assertEquals("abcde", r.buffer.text)
		assertNull(r.clipboardWrite)
		assertEquals("ab123", buf("ab", max = 5, digits = true).paste("x1\n2y3").text)
	}

	@Test fun pasteReplacesSelection() {
		assertEquals("aXZd", buf("abcd", caret = 3, sel = 1).paste("XZ").text)
	}

	@Test fun copyAndCut() {
		val all = buf("hello").apply(Command.COPY, "")
		assertEquals("hello", all.clipboardWrite)
		assertEquals("hello", all.buffer.text)
		val cut = buf("hello", caret = 4, sel = 1).apply(Command.CUT, "")
		assertEquals("ell", cut.clipboardWrite)
		assertEquals("ho", cut.buffer.text)
		val cutAll = buf("hello").apply(Command.CUT, "")
		assertEquals("hello", cutAll.clipboardWrite)
		assertEquals("", cutAll.buffer.text)
	}

	@Test fun selectAllThenPasteReplaces() {
		val selected = buf("old").apply(Command.SELECT_ALL, "").buffer
		assertEquals(0, selected.sel)
		assertEquals(3, selected.caret)
		assertEquals("new", selected.paste("new").text)
	}

	@Test fun backspaceDeletesSelectionOrOne() {
		assertEquals("ad", buf("abcd", caret = 3, sel = 1).backspace().text)
		assertEquals("ab", buf("abc").backspace().text)
	}

	@Test fun contextMenuHitTesting() {
		val m = TextInputEdit.menuAt(10, 20, width = 80, rowH = 10)
		assertEquals(Command.PASTE, m.commandAt(12, 22))
		assertEquals(Command.COPY, m.commandAt(12, 31))
		assertEquals(Command.CUT, m.commandAt(12, 41))
		assertEquals(Command.SELECT_ALL, m.commandAt(12, 51))
		assertNull(m.commandAt(9, 22))
		assertNull(m.commandAt(12, 60))
		assertEquals(4, TextInputEdit.MENU.size)
	}
}
