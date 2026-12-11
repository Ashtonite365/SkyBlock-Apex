// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.debug

import java.util.Locale

data class SpikeArgs(val thresholdMs: Double, val seconds: Double) {
	val thresholdNanos: Long get() = Math.round(thresholdMs * 1_000_000.0)
	val windowNanos: Long get() = Math.round(seconds * 1_000_000_000.0)
	val thresholdText: String get() = fmt(thresholdMs)
	val secondsText: String get() = fmt(seconds)

	sealed interface Result {
		data class Ok(val args: SpikeArgs) : Result
		data class Error(val message: String) : Result
	}

	companion object {
		const val MIN_MS = 0.5
		const val MAX_MS = 100.0
		const val MIN_SECONDS = 1.0
		const val MAX_SECONDS = 300.0
		val DEFAULT = SpikeArgs(FrameTimeLogger.SPIKE_FRAME_NANOS / 1e6, FrameTimeLogger.SPIKE_WINDOW_NANOS / 1e9)
		const val USAGE = "/apex perf spike [ms 0.5-100] [seconds 1-300]"

		fun fmt(v: Double): String =
			if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString()
			else String.format(Locale.ROOT, "%.3f", v).trimEnd('0').trimEnd('.')

		private fun num(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

		fun parse(raw: String?): Result {
			val parts = raw?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: emptyList()
			if (parts.size > 2) return Result.Error("Too many arguments. Usage: $USAGE")
			var ms = DEFAULT.thresholdMs
			var sec = DEFAULT.seconds
			if (parts.isNotEmpty()) {
				val v = num(parts[0]) ?: return Result.Error("'${parts[0]}' is not a number of milliseconds. Usage: $USAGE")
				if (v < MIN_MS || v > MAX_MS) return Result.Error("Threshold ${parts[0]} ms is out of range (${fmt(MIN_MS)}-${fmt(MAX_MS)} ms).")
				ms = v
			}
			if (parts.size == 2) {
				val v = num(parts[1]) ?: return Result.Error("'${parts[1]}' is not a number of seconds. Usage: $USAGE")
				if (v < MIN_SECONDS || v > MAX_SECONDS) return Result.Error("Duration ${parts[1]} s is out of range (${fmt(MIN_SECONDS)}-${fmt(MAX_SECONDS)} s).")
				sec = v
			}
			return Result.Ok(SpikeArgs(ms, sec))
		}
	}
}
