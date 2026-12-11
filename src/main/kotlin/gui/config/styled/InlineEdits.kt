package dev.ashtonite365.apex.gui.config.styled

import dev.ashtonite365.apex.util.TextInputEdit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

object InlineEdits {

	data class Field(val text: String, val digitsOnly: Boolean = false, val max: Int = 2000, val caret: Int = text.length, val sel: Int = -1) {
		fun buffer(): TextInputEdit.Buffer = TextInputEdit.Buffer(text, max, digitsOnly, caret, sel).clamped()
		private fun of(b: TextInputEdit.Buffer) = copy(text = b.text, caret = b.caret, sel = b.sel)
		fun type(s: String): Field = of(buffer().type(s))
		fun backspace(): Field = of(buffer().backspace())
		fun apply(cmd: TextInputEdit.Command, clipboard: String): TextInputEdit.Result = buffer().apply(cmd, clipboard)
		fun withBuffer(b: TextInputEdit.Buffer) = of(b)
	}

	fun visible(text: String, width: Int, widthOf: (String) -> Int, typing: Boolean): String {
		if (widthOf(text) <= width) return text
		if (typing) { var s = text; while (s.isNotEmpty() && widthOf("…$s") > width) s = s.drop(1); return "…$s" }
		var s = text; while (s.isNotEmpty() && widthOf("$s…") > width) s = s.dropLast(1); return "$s…"
	}

	fun stepDecimal(value: Double, step: Double, dir: Int, shift: Boolean, snap: (Double) -> Double): Double =
		snap(value + dir * step * (if (shift) 10 else 1))

	fun durationStep(min: Duration, max: Duration): Duration = (max - min).inWholeMilliseconds.let {
		when { it <= 10_000 -> 100.milliseconds; it <= 300_000 -> 1000.milliseconds; else -> 5000.milliseconds }
	}

	fun stepDuration(value: Duration, min: Duration, max: Duration, dir: Int, shift: Boolean): Duration =
		(value + durationStep(min, max) * dir * (if (shift) 10 else 1)).coerceIn(min, max)
}
