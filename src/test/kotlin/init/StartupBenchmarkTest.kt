// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.init

import com.google.gson.Gson
import java.lang.management.ManagementFactory
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalSerializationApi::class)
class StartupBenchmarkTest {
	private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
	private fun allocated() = threads.getThreadAllocatedBytes(Thread.currentThread().id)
	@Volatile private var sink: Any? = null
	@Volatile private var on = false

	data class R(val ns: Double, val bytes: Double)

	private fun measure(ops: Int, body: () -> Unit): R {
		repeat(3) { body() }
		val times = DoubleArray(7); var bytes = 0.0
		for (r in times.indices) {
			val a0 = allocated(); val t0 = System.nanoTime()
			body()
			times[r] = (System.nanoTime() - t0).toDouble() / ops
			if (r == times.lastIndex) bytes = (allocated() - a0).toDouble() / ops
		}
		times.sort()
		return R(times[times.size / 2], bytes)
	}

	private fun base() = Json { isLenient = true; allowComments = true; allowTrailingComma = true; ignoreUnknownKeys = true; encodeDefaults = true }

	@Test fun bootAndFrameCostsAreNoWorse() {
		val n = 200
		val results = linkedMapOf<String, Pair<R, R>>()

		results["json flavours at class init"] = measure(n) {
			repeat(n) { val j = base(); sink = Json(j) { prettyPrint = true; prettyPrintIndent = "  " }; sink = Json(j) { explicitNulls = false }; sink = Gson() }
		} to measure(n) { repeat(n) { sink = base() } }

		val frames = 100_000
		val spot = Any()
		val line: () -> Any? = { null }
		results["hud readouts, all off (per frame)"] = measure(frames) {
			repeat(frames) {
				val rows = listOf(Triple(on, spot, line), Triple(on, spot, line), Triple(on, spot, line), Triple(on, spot, line))
				for ((enabled, _, l) in rows) if (enabled) sink = l()
			}
		} to measure(frames) {
			repeat(frames) { if (on) sink = line(); if (on) sink = line(); if (on) sink = line(); if (on) sink = line() }
		}

		val report = buildString {
			appendLine("case | old ns/op | new ns/op | old B/op | new B/op")
			for ((k, v) in results) appendLine("$k | %.1f | %.1f | %.1f | %.1f".format(v.first.ns, v.second.ns, v.first.bytes, v.second.bytes))

			val clock = BootClock()
			val steps = 20
			val timed = measure(steps) { val c = BootClock(); repeat(steps) { c.time("s") {} }; sink = c }
			appendLine("boot clock overhead per step | - | %.1f | - | %.1f".format(timed.ns, timed.bytes))
			clock.time("probe") {}
			appendLine("boot clock summary sample: ${clock.summary()}")
		}
		println(report)
		java.io.File("build/reports").mkdirs(); java.io.File("build/reports/startup-bench.txt").writeText(report)
		for ((k, v) in results) {
			assertTrue(v.second.bytes <= v.first.bytes + 0.5, "$k allocates more: $report")
			assertTrue(v.second.ns <= v.first.ns * 1.10 + 0.5, "$k is slower: $report")
		}
	}

	@Test fun bootClockRecordsStepsInOrder() {
		var t = 0L
		val clock = BootClock { t }
		clock.time("a") { t += 3_000_000 }
		clock.time("b") { t += 1_000_000 }
		runCatching { clock.time("c") { t += 500_000; error("boom") } }
		assertEquals(listOf("a" to 3_000_000L, "b" to 1_000_000L, "c" to 500_000L), clock.steps())
		assertEquals(4_500_000L, clock.totalNanos)
		assertTrue(clock.summary(1).contains("slowest: a 3.0 ms"), clock.summary(1))
	}
}
