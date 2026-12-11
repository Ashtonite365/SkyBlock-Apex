// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.features.debug

import java.io.File
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FrameTimeLoggerTest {
	private val written = mutableListOf<Pair<String, String>>()
	private val chats = mutableListOf<String>()

	private fun setUp() {
		FrameTimeLogger.resetForTests()
		FrameTimeLogger.folder = { File("/tmp/apex-perf-test") }
		FrameTimeLogger.sink = { f, line -> written += f.name to line }
		FrameTimeLogger.chat = { chats += it }
		FrameTimeLogger.wallClock = { 1_793_000_000_000L }
	}

	@AfterEach fun off() = FrameTimeLogger.resetForTests()

	@Test fun lowsAndWorst() {
		val s = FrameTimeStats()
		var t = 0L
		repeat(990) { t += 5_000_000; s.add(t, 5_000_000) }
		repeat(10) { t += 50_000_000; s.add(t, 50_000_000) }
		val sum = s.summary()
		assertEquals(1000, sum.frames)
		assertEquals(50.0, sum.worstMs, 1e-9)
		assertEquals(20.0, sum.low1Fps, 1e-6)
		assertEquals(20.0, sum.low01Fps, 1e-6)
		assertEquals(1000 / 5.45, sum.avgFps, 1e-6)
	}

	@Test fun windowDropsOldFrames() {
		val s = FrameTimeStats(capacity = 100, windowNanos = 1_000)
		s.add(0, 10); s.add(500, 10); s.add(1_600, 10)
		assertEquals(1, s.count)
	}

	@Test fun offDoesNothing() {
		setUp()
		ApexWorkTimer.add("x", 1)
		for (i in 1..100) FrameTimeLogger.frameEnd(i * 50_000_000L)
		assertEquals(0, FrameTimeLogger.stats.count)
		assertTrue(written.isEmpty())
	}

	@Test fun summaryEveryTenSeconds() {
		setUp()
		FrameTimeLogger.optionOn = true
		var t = 1_000_000_000L
		repeat(1300) { t += 16_000_000; FrameTimeLogger.frameEnd(t) }
		val summaries = written.filter { it.first.startsWith("frametimes-") }
		assertEquals(2, summaries.size)
		assertTrue(summaries[0].second.contains("1%low="), summaries[0].second)
	}

	@Test fun spikeCaptureLogsSlowFramesThenDisarms() {
		setUp()
		var t = 1_000_000_000L
		FrameTimeLogger.frameEnd(t)
		val f = FrameTimeLogger.armSpike(t)
		assertTrue(f.name.startsWith("spikes-"))
		assertTrue(ApexWorkTimer.armed)
		t += 3_000_000; FrameTimeLogger.frameEnd(t)
		t += 3_000_000; FrameTimeLogger.frameEnd(t)
		ApexWorkTimer.add("EggScan:scan", 40_000); ApexWorkTimer.add("Mod:onTick", 2_000_000)
		t += 9_000_000; FrameTimeLogger.frameEnd(t)
		val spikes = written.filter { it.first == f.name && it.second.contains("frame=") }
		assertEquals(1, spikes.size)
		val line = spikes[0].second
		assertTrue(line.contains("frame=9.00ms") && line.contains("eggscan=0.040ms") && line.contains("Mod:onTick"), line)
		FrameTimeLogger.frameEnd(t + 3_000_000)
		FrameTimeLogger.frameEnd(t + 10_000_000_000L)
		assertFalse(FrameTimeLogger.spikeArmed)
		assertFalse(ApexWorkTimer.armed)
		assertEquals(2, written.count { it.first == f.name && it.second.contains("frame=") })
		assertEquals(1, chats.size)
		assertTrue(chats[0].contains(f.path))
		assertEquals(0, FrameTimeLogger.stats.count, "logger option off: no summary stats")
	}
}
