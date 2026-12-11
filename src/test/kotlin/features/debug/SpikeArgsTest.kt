// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.features.debug

import java.io.File
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpikeArgsTest {
	private fun ok(raw: String?): SpikeArgs = (SpikeArgs.parse(raw) as SpikeArgs.Result.Ok).args
	private fun err(raw: String?): String = (SpikeArgs.parse(raw) as SpikeArgs.Result.Error).message

	@AfterEach fun off() = FrameTimeLogger.resetForTests()

	@Test fun defaults() {
		for (raw in listOf(null, "", "   ")) {
			val a = ok(raw)
			assertEquals(4.0, a.thresholdMs); assertEquals(10.0, a.seconds)
			assertEquals(4_000_000L, a.thresholdNanos); assertEquals(10_000_000_000L, a.windowNanos)
		}
	}

	@Test fun thresholdOnly() {
		assertEquals(SpikeArgs(3.0, 10.0), ok("3"))
		assertEquals(2_500_000L, ok("2.5").thresholdNanos)
		assertEquals("2.5", ok("2.5").thresholdText)
		assertEquals(SpikeArgs(0.5, 10.0), ok("0.5"))
		assertEquals(SpikeArgs(100.0, 10.0), ok("100"))
		assertEquals(SpikeArgs(2.5, 10.0), ok("2,5"))
	}

	@Test fun thresholdAndSeconds() {
		assertEquals(SpikeArgs(3.0, 10.0), ok("3 10"))
		assertEquals(SpikeArgs(2.5, 30.0), ok("  2.5   30 "))
		assertEquals(SpikeArgs(4.0, 1.0), ok("4 1"))
		assertEquals(SpikeArgs(4.0, 300.0), ok("4 300"))
		assertEquals(1_500_000_000L, ok("4 1.5").windowNanos)
	}

	@Test fun rejects() {
		assertTrue(err("0.4").contains("out of range"))
		assertTrue(err("100.1").contains("out of range"))
		assertTrue(err("-3").contains("out of range"))
		assertTrue(err("abc").contains("not a number"))
		assertTrue(err("NaN").contains("not a number"))
		assertTrue(err("Infinity").contains("not a number"))
		assertTrue(err("3 0.5").contains("out of range"))
		assertTrue(err("3 301").contains("out of range"))
		assertTrue(err("3 ten").contains("not a number"))
		assertTrue(err("3 10 5").contains("Too many"))
	}

	@Test fun customCaptureUsesThresholdAndWindow() {
		val written = mutableListOf<String>(); val chats = mutableListOf<String>()
		FrameTimeLogger.resetForTests()
		FrameTimeLogger.folder = { File("/tmp/apex-perf-test") }
		FrameTimeLogger.sink = { _, line -> written += line }
		FrameTimeLogger.chat = { chats += it }
		FrameTimeLogger.wallClock = { 1_793_000_000_000L }
		var t = 1_000_000_000L
		FrameTimeLogger.armSpike(t, ok("2.5 2"))
		assertTrue(written[0].contains("threshold=2.5 ms duration=2 s"), written[0])
		FrameTimeLogger.frameEnd(t)
		t += 3_000_000; FrameTimeLogger.frameEnd(t)
		t += 2_000_000; FrameTimeLogger.frameEnd(t)
		assertEquals(1, written.count { it.contains("frame=") })
		assertTrue(FrameTimeLogger.spikeArmed)
		t += 2_000_000_000L; FrameTimeLogger.frameEnd(t)
		assertFalse(FrameTimeLogger.spikeArmed)
		assertTrue(chats.single().contains("threshold 2.5 ms, 2 s"), chats.single())
		assertTrue(written.last().contains("over 2.5 ms in 2 s"), written.last())
	}
}
