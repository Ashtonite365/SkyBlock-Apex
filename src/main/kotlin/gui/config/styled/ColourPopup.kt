// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.gui.config.styled

import java.awt.Color

object ColourPopup {
	const val SQ = 72; const val BAR = 10; const val PAD = 6
	const val W = PAD + SQ + 4 + BAR + 4 + BAR + PAD
	const val H = PAD + SQ + 4 + 14 + PAD

	data class Hsva(val h: Float, val s: Float, val v: Float, val a: Int) {
		val rgb: Int get() = Color.HSBtoRGB(h, s, v) and 0xFFFFFF
		val argb: Int get() = (a shl 24) or rgb
		val hex: String get() = "#%06X".format(rgb)
	}

	fun parseHex(text: String, alpha: Int): Hsva? {
		val t = text.trim().removePrefix("#")
		if (t.length != 6 && t.length != 8 || t.any { it.digitToIntOrNull(16) == null }) return null
		val v = t.toLong(16)
		val a = if (t.length == 8) (v shr 24 and 0xFF).toInt() else alpha
		val rgb = (v and 0xFFFFFF).toInt()
		val f = Color.RGBtoHSB(rgb shr 16 and 0xFF, rgb shr 8 and 0xFF, rgb and 0xFF, null)
		return Hsva(f[0], f[1], f[2], a)
	}

	fun place(bx: Int, by: Int, sw: Int, sh: Int): Pair<Int, Int> =
		(bx + 14).coerceAtMost(sw - W - 4).coerceAtLeast(4) to (by - 4).coerceAtMost(sh - H - 4).coerceAtLeast(4)

	enum class Part { SQUARE, HUE, ALPHA, HEX, NONE, OUTSIDE }

	fun partAt(x: Int, y: Int, mx: Double, my: Double): Part {
		if (mx < x || my < y || mx >= x + W || my >= y + H) return Part.OUTSIDE
		val sx = x + PAD; val sy = y + PAD
		if (my >= sy && my < sy + SQ) {
			if (mx >= sx && mx < sx + SQ) return Part.SQUARE
			if (mx >= sx + SQ + 4 && mx < sx + SQ + 4 + BAR) return Part.HUE
			if (mx >= sx + SQ + 8 + BAR && mx < sx + SQ + 8 + 2 * BAR) return Part.ALPHA
		}
		if (my >= sy + SQ + 4) return Part.HEX
		return Part.NONE
	}

	fun pick(c: Hsva, part: Part, x: Int, y: Int, mx: Double, my: Double): Hsva {
		val sx = x + PAD; val sy = y + PAD
		fun f(v: Double) = v.toFloat().coerceIn(0f, 1f)
		return when (part) {
			Part.SQUARE -> c.copy(s = f((mx - sx) / (SQ - 1)), v = 1f - f((my - sy) / (SQ - 1)))
			Part.HUE -> c.copy(h = f((my - sy) / (SQ - 1)))
			Part.ALPHA -> c.copy(a = (255 * (1f - f((my - sy) / (SQ - 1)))).toInt())
			else -> c
		}
	}
}
