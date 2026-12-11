// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.debug

class FrameTimeStats(private val capacity: Int = 16384, private val windowNanos: Long = 10_000_000_000L) {
	private val endAt = LongArray(capacity)
	private val dur = LongArray(capacity)
	private var head = 0
	private var size = 0
	private val scratch = LongArray(capacity)

	fun clear() { head = 0; size = 0 }

	fun add(now: Long, nanos: Long) {
		endAt[head] = now
		dur[head] = nanos
		head = (head + 1) % capacity
		if (size < capacity) size++
		trim(now)
	}

	private fun trim(now: Long) {
		while (size > 0) {
			val oldest = (head - size + capacity) % capacity
			if (now - endAt[oldest] <= windowNanos) break
			size--
		}
	}

	val count: Int get() = size

	fun averageNanos(): Double {
		if (size == 0) return 0.0
		var sum = 0L
		for (i in 0 until size) sum += dur[(head - 1 - i + capacity) % capacity]
		return sum.toDouble() / size
	}

	data class Summary(val frames: Int, val avgFps: Double, val low1Fps: Double, val low01Fps: Double, val worstMs: Double, val avgMs: Double) {
		fun line(): String = "frames=%d avg=%.1ffps (%.2fms) 1%%low=%.1ffps 0.1%%low=%.1ffps worst=%.2fms"
			.format(frames, avgFps, avgMs, low1Fps, low01Fps, worstMs)
	}

	fun summary(): Summary {
		val n = size
		if (n == 0) return Summary(0, 0.0, 0.0, 0.0, 0.0, 0.0)
		for (i in 0 until n) scratch[i] = dur[(head - 1 - i + capacity) % capacity]
		java.util.Arrays.sort(scratch, 0, n)
		var sum = 0L
		for (i in 0 until n) sum += scratch[i]
		val avgMs = sum / n / 1e6
		fun lowFps(fraction: Double): Double {
			val k = maxOf(1, (n * fraction).toInt())
			var s = 0L
			for (i in n - k until n) s += scratch[i]
			val ms = s / k / 1e6
			return if (ms > 0) 1000 / ms else 0.0
		}
		return Summary(n, if (avgMs > 0) 1000 / avgMs else 0.0, lowFps(0.01), lowFps(0.001), scratch[n - 1] / 1e6, avgMs)
	}
}
