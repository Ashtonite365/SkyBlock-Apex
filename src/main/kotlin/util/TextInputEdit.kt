// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util

import com.mojang.blaze3d.platform.InputConstants
import dev.ashtonite365.apex.keybindings.InputModifiers
import net.minecraft.client.input.KeyEvent
import com.mojang.blaze3d.platform.MacosUtil

object TextInputEdit {
	enum class Command { PASTE, COPY, CUT, SELECT_ALL }

	val MENU = listOf(Command.PASTE, Command.COPY, Command.CUT, Command.SELECT_ALL)

	fun label(cmd: Command): String = when (cmd) {
		Command.PASTE -> "Paste"
		Command.COPY -> "Copy"
		Command.CUT -> "Cut"
		Command.SELECT_ALL -> "Select all"
	}

	fun controlDown(event: KeyEvent): Boolean =
		controlDown(InputModifiers.of(event)) || runCatching { controlDown(InputModifiers.current()) }.getOrDefault(false)

	fun controlDown(mods: InputModifiers): Boolean =
		mods.ctrl || (MacosUtil.IS_MACOS && mods.`super`)

	fun command(event: KeyEvent): Command? = if (controlDown(event)) commandForKey(event.key()) else null

	fun command(key: Int, ctrl: Boolean): Command? = if (ctrl) commandForKey(key) else null

	private fun commandForKey(key: Int): Command? = when (key) {
		InputConstants.KEY_V -> Command.PASTE
		InputConstants.KEY_C -> Command.COPY
		InputConstants.KEY_X -> Command.CUT
		InputConstants.KEY_A -> Command.SELECT_ALL
		else -> null
	}

	fun sanitize(raw: String, maxLength: Int, digitsOnly: Boolean = false): String {
		val flat = buildString(raw.length) {
			for (ch in raw) {
				if (ch == '\n' || ch == '\r') continue
				if (digitsOnly) { if (ch.isDigit()) append(ch) }
				else if (ch >= ' ' && ch != '\u007f') append(ch)
			}
		}
		return flat.take(maxLength.coerceAtLeast(0))
	}

	data class Buffer(
		val text: String,
		val maxLength: Int = 2000,
		val digitsOnly: Boolean = false,
		val caret: Int = text.length,
		val sel: Int = -1,
	) {
		fun clamped(): Buffer {
			val t = text.take(maxLength)
			val c = caret.coerceIn(0, t.length)
			val s = if (sel < 0) -1 else sel.coerceIn(0, t.length)
			return copy(text = t, caret = c, sel = if (s == c) -1 else s)
		}

		fun hasSelection(): Boolean = sel >= 0 && sel != caret
		fun selectionStart(): Int = if (hasSelection()) minOf(sel, caret) else caret
		fun selectionEnd(): Int = if (hasSelection()) maxOf(sel, caret) else caret
		fun selectedText(): String = if (hasSelection()) text.substring(selectionStart(), selectionEnd()) else ""

		fun copyText(): String = if (hasSelection()) selectedText() else text

		fun type(raw: String): Buffer = replace(sanitize(raw, maxLength - (text.length - (selectionEnd() - selectionStart())), digitsOnly))

		fun backspace(): Buffer = if (hasSelection()) replace("") else if (caret <= 0) this
			else copy(text = text.removeRange(caret - 1, caret), caret = caret - 1, sel = -1)

		fun selectAll(): Buffer = copy(sel = 0, caret = text.length)

		fun cut(): Pair<Buffer, String> {
			val copied = copyText()
			val next = if (hasSelection()) replace("") else copy(text = "", caret = 0, sel = -1)
			return next to copied
		}

		fun paste(clipboard: String): Buffer = type(clipboard)

		fun apply(cmd: Command, clipboard: String): Result = when (cmd) {
			Command.PASTE -> Result(paste(clipboard), clipboardWrite = null)
			Command.COPY -> Result(this, clipboardWrite = copyText())
			Command.CUT -> cut().let { (buf, copied) -> Result(buf, clipboardWrite = copied) }
			Command.SELECT_ALL -> Result(selectAll(), clipboardWrite = null)
		}

		private fun replace(insert: String): Buffer {
			val a = selectionStart()
			val b = selectionEnd()
			val room = (maxLength - (text.length - (b - a))).coerceAtLeast(0)
			val add = insert.take(room)
			val next = text.substring(0, a) + add + text.substring(b)
			return copy(text = next, caret = a + add.length, sel = -1)
		}
	}

	data class Result(val buffer: Buffer, val clipboardWrite: String?)

	data class Menu(val x: Int, val y: Int, val width: Int = 88, val rowH: Int = 14) {
		val height: Int get() = MENU.size * rowH
		fun commandAt(mx: Int, my: Int): Command? {
			if (mx < x || mx >= x + width || my < y || my >= y + height) return null
			return MENU[((my - y) / rowH).coerceIn(0, MENU.lastIndex)]
		}
		fun contains(mx: Int, my: Int): Boolean = mx >= x && mx < x + width && my >= y && my < y + height
		fun rowTop(i: Int): Int = y + i * rowH
	}

	fun menuAt(mx: Int, my: Int, width: Int = 88, rowH: Int = 14): Menu = Menu(mx, my, width, rowH)
}
