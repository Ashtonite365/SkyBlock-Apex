// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.events

import java.lang.management.ManagementFactory
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.events.ApexEvent
import dev.ashtonite365.apex.events.ApexEventBus

class DispatchBenchmarkTest {
	class Tick(var n: Int) : ApexEvent()
	class Veto : ApexEvent.Cancellable()
	object NewTickBus : ApexEventBus<Tick>()
	object NewVetoBus : ApexEventBus<Veto>()

	class LegacyBus<T : ApexEvent> {
		class H<T>(val f: (T) -> Unit, val rc: Boolean, val known: MutableSet<Class<*>> = mutableSetOf())
		val listeners = CopyOnWriteArrayList<H<T>>()
		fun subscribe(f: (T) -> Unit) { listeners.add(H(f, false)) }
		fun publish(event: T): T = event.also { e -> listeners.forEach { deliver(it, e) } }
		private fun deliver(l: H<T>, e: T) {
			if (e is ApexEvent.Cancellable && e.cancelled && !l.rc) return
			runCatching { l.f(e) }.onFailure { if (it !is Exception) throw it; l.known.add(it.javaClass) }
		}
	}

	private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
	private fun allocated() = threads.getThreadAllocatedBytes(Thread.currentThread().id)
	@Volatile private var sink = 0

	data class Result(val nsPerOp: Double, val bytesPerOp: Double)

	private fun measure(ops: Int, body: () -> Unit): Result {
		repeat(3) { body() }
		val times = DoubleArray(7); var bytes = 0.0
		for (r in times.indices) {
			val a0 = allocated(); val t0 = System.nanoTime()
			body()
			times[r] = (System.nanoTime() - t0).toDouble() / ops
			if (r == times.lastIndex) bytes = (allocated() - a0).toDouble() / ops
		}
		times.sort()
		return Result(times[times.size / 2], bytes)
	}

	@Test fun newDispatchIsNoSlower() {
		val legacy = LegacyBus<Tick>(); val legacyVeto = LegacyBus<Veto>()
		repeat(6) { i -> legacy.subscribe { sink += it.n + i }; NewTickBus.subscribe("bench$i") { sink += it.n + i } }
		repeat(3) { legacyVeto.subscribe { sink++ }; NewVetoBus.subscribe("veto$it") { sink++ } }
		val emptyLegacy = LegacyBus<Tick>()
		val n = 400_000
		val ev = Tick(1)
		val rows = linkedMapOf<String, Pair<Result, Result>>()
		rows["publish, 6 listeners"] = measure(n) { repeat(n) { legacy.publish(ev) } } to measure(n) { repeat(n) { NewTickBus.publish(ev) } }
		rows["publish cancellable, 3 listeners"] = measure(n) { repeat(n) { legacyVeto.publish(Veto()) } } to measure(n) { repeat(n) { NewVetoBus.publish(Veto()) } }

		rows["slot frame, no listeners (per slot)"] = measure(n) { repeat(n) { emptyLegacy.publish(Tick(it)) } } to
			measure(n) { repeat(n) { if (EmptyBus.hasHandlers) EmptyBus.publish(Tick(it)) } }

		var spare: Tick? = null
		rows["slot frame, 6 listeners (per slot)"] = measure(n) { repeat(n) { legacy.publish(Tick(it)) } } to
			measure(n) { repeat(n) { val e = spare?.also { s -> spare = null; s.n = it } ?: Tick(it); NewTickBus.publish(e); spare = e } }
		val report = buildString {
			appendLine("case | old ns/op | new ns/op | old B/op | new B/op")
			for ((k, v) in rows) appendLine("%s | %.1f | %.1f | %.1f | %.1f".format(k, v.first.nsPerOp, v.second.nsPerOp, v.first.bytesPerOp, v.second.bytesPerOp))
		}
		println(report)
		java.io.File("build/reports").mkdirs(); java.io.File("build/reports/rewrite-bench.txt").writeText(report)
		for ((k, v) in rows) {
			assertTrue(v.second.bytesPerOp <= v.first.bytesPerOp + 0.5, "$k allocates more: $report")
			assertTrue(v.second.nsPerOp <= v.first.nsPerOp * 1.10 + 0.5, "$k is slower: $report")
		}
	}

	object EmptyBus : ApexEventBus<Tick>()
}
