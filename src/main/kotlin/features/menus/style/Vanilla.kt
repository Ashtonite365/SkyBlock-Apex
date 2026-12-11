// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.menus.style

object Vanilla {
	const val FACE = 0xFFC6C6C6.toInt(); const val LIGHT = 0xFFFFFFFF.toInt(); const val DARK = 0xFF555555.toInt()
	const val OUTLINE = 0xFF000000.toInt(); const val LABEL = 0xFF404040.toInt()
	const val BUTTON_TEXT = 0xFFFFFFFF.toInt(); const val BUTTON_TEXT_OFF = 0xFFA0A0A0.toInt()

	fun buttonSprite(s: Press) = when (s) {
		Press.DISABLED -> "widget/button_disabled"
		Press.HOVER, Press.PRESSED, Press.ACTIVE -> "widget/button_highlighted"
		Press.NORMAL -> "widget/button"
	}

	fun button(c: StyleCanvas, x: Int, y: Int, w: Int, h: Int, label: String, s: Press) {
		c.sprite(buttonSprite(s), x, y, w, h)
		c.text(label, x + (w - c.textWidth(label)) / 2, y + (h - 8) / 2, if (s == Press.DISABLED) BUTTON_TEXT_OFF else BUTTON_TEXT, true)
	}

	fun panel(c: StyleCanvas, x: Int, y: Int, w: Int, h: Int) {
		if (w < 6 || h < 6) { c.fill(x, y, x + w, y + h, FACE); return }
		c.fill(x + 1, y, x + w - 1, y + 1, OUTLINE); c.fill(x + 1, y + h - 1, x + w - 1, y + h, OUTLINE)
		c.fill(x, y + 1, x + 1, y + h - 1, OUTLINE); c.fill(x + w - 1, y + 1, x + w, y + h - 1, OUTLINE)
		c.fill(x + 1, y + 1, x + w - 1, y + h - 1, FACE)
		c.fill(x + 1, y + 1, x + w - 3, y + 3, LIGHT); c.fill(x + 1, y + 1, x + 3, y + h - 3, LIGHT)
		c.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, DARK); c.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, DARK)
	}

	fun well(c: StyleCanvas, x: Int, y: Int, w: Int, h: Int) {
		c.fill(x, y, x + w, y + h, 0xFF8B8B8B.toInt())
		c.fill(x, y, x + w - 1, y + 1, 0xFF373737.toInt()); c.fill(x, y, x + 1, y + h - 1, 0xFF373737.toInt())
		c.fill(x + 1, y + h - 1, x + w, y + h, LIGHT); c.fill(x + w - 1, y + 1, x + w, y + h, LIGHT)
	}
}
