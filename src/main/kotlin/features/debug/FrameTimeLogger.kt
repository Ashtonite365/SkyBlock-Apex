// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.debug

import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object FrameTimeLogger {
	const val SUMMARY_EVERY_NANOS = 10_000_000_000L
	const val SPIKE_WINDOW_NANOS = 10_000_000_000L
	const val SPIKE_FRAME_NANOS = 4_000_000L

	@JvmField @Volatile var optionOn = false

	@JvmField @Volatile var sessionOn = false

	val loggerOn: Boolean get() = optionOn || sessionOn

	@JvmField @Volatile var spikeArmed = false
	private var spikeUntil = 0L
	private var spikeFile: File? = null
	private var spikeFrames = 0
	private var spikeLogged = 0
	private var spikeThresholdNanos = SPIKE_FRAME_NANOS
	private var spikeWindowNanos = SPIKE_WINDOW_NANOS

	val stats = FrameTimeStats()
	private var lastFrameAt = 0L
	private var nextSummaryAt = 0L
	private var tickStartedAt = 0L
	private var tickNanos = 0L
	private var ticks = 0

	var folder: () -> File = { net.fabricmc.loader.api.FabricLoader.getInstance().configDir.resolve("apex/perf").toFile() }
	var sink: (File, String) -> Unit = PerfLogWriter::append
	var chat: (String) -> Unit = { msg ->
		dev.ashtonite365.apex.util.Client.onClientThread { dev.ashtonite365.apex.util.Client.showChat(net.minecraft.network.chat.Component.literal(msg)) }
	}
	var wallClock: () -> Long = System::currentTimeMillis

	private val active get() = optionOn || sessionOn || spikeArmed

	@JvmStatic
	fun tickStart() {
		if (!active) return
		tickStartedAt = System.nanoTime()
	}

	@JvmStatic
	fun tickEnd() {
		if (!active || tickStartedAt == 0L) return
		tickNanos += System.nanoTime() - tickStartedAt
		ticks++
		tickStartedAt = 0L
	}

	@JvmStatic
	fun frameEnd() {
		if (!active) { lastFrameAt = 0L; return }
		frameEnd(System.nanoTime())
	}

	fun frameEnd(now: Long) {
		if (!active) { lastFrameAt = 0L; return }
		val last = lastFrameAt
		lastFrameAt = now
		val frameTick = tickNanos; val frameTicks = ticks
		tickNanos = 0; ticks = 0
		if (last == 0L) { ApexWorkTimer.clear(); nextSummaryAt = now + SUMMARY_EVERY_NANOS; return }
		val dt = now - last
		if (loggerOn) {
			stats.add(now, dt)
			if (now >= nextSummaryAt) {
				nextSummaryAt = now + SUMMARY_EVERY_NANOS
				sink(summaryFile(), stamp() + " " + stats.summary().line())
			}
		}
		if (spikeArmed) {
			spikeFrames++
			if (dt > spikeThresholdNanos) {
				spikeLogged++
				sink(spikeFile!!, spikeLine(dt, frameTick, frameTicks, ApexWorkTimer.drain()))
			} else ApexWorkTimer.clear()
			if (now >= spikeUntil) disarm()
		}
	}

	private fun spikeLine(dt: Long, tick: Long, ticks: Int, work: List<ApexWorkTimer.Entry>): String = buildString {
		append(stamp()).append(" frame=").append("%.2f".format(dt / 1e6)).append("ms")
		append(" tick=").append("%.2f".format(tick / 1e6)).append("ms (").append(ticks).append(" ticks)")
		val total = work.sumOf { it.nanos }
		append(" apex=").append("%.3f".format(total / 1e6)).append("ms")
		val egg = work.filter { it.label.startsWith("EggScan") }.sumOf { it.nanos }
		append(" eggscan=").append("%.3f".format(egg / 1e6)).append("ms")
		if (work.isNotEmpty()) {
			append(" modules=[")
			append(work.groupBy { it.module }.mapValues { e -> e.value.sumOf { it.nanos } }.entries.sortedByDescending { it.value }
				.joinToString(", ") { "%s %.3f".format(it.key, it.value / 1e6) })
			append("] listeners=[")
			append(work.joinToString(", ") { "%s %.3fms x%d".format(it.label, it.nanos / 1e6, it.calls) })
			append("]")
		}
	}

	fun armSpike(now: Long = System.nanoTime(), args: SpikeArgs = SpikeArgs.DEFAULT): File {
		spikeThresholdNanos = args.thresholdNanos
		spikeWindowNanos = args.windowNanos
		val f = File(folder(), "spikes-" + FILE_STAMP.format(local()) + ".log")
		spikeFile = f
		spikeUntil = now + spikeWindowNanos
		spikeFrames = 0; spikeLogged = 0
		ApexWorkTimer.clear()
		sink(f, stamp() + " spike capture armed: threshold=${args.thresholdText} ms duration=${args.secondsText} s (every frame over ${args.thresholdText} ms for ${args.secondsText} s)")
		ApexWorkTimer.armed = true
		spikeArmed = true
		return f
	}

	private fun disarm() {
		spikeArmed = false
		ApexWorkTimer.armed = false
		ApexWorkTimer.clear()
		val f = spikeFile ?: return
		sink(f, stamp() + " spike capture done: $spikeLogged of $spikeFrames frames over ${SpikeArgs.fmt(spikeThresholdNanos / 1e6)} ms in ${SpikeArgs.fmt(spikeWindowNanos / 1e9)} s")
		chat("§e[Apex] Spike capture done (threshold ${SpikeArgs.fmt(spikeThresholdNanos / 1e6)} ms, ${SpikeArgs.fmt(spikeWindowNanos / 1e9)} s): $spikeLogged of $spikeFrames frames over threshold, written to ${f.path}")
	}

	fun setSession(on: Boolean) {
		sessionOn = on
		if (!loggerOn) stats.clear()
	}

	fun dumpLines(): List<String> = listOf("Frame times (last 10 s): " + stats.summary().line(),
		"logger " + (if (loggerOn) "on" else "off") + ", spike capture " + (if (spikeArmed) "armed" else "idle") + ", file " + summaryFile().path)

	fun summaryFile(): File = File(folder(), "frametimes-" + DATE.format(local()) + ".log")

	private fun local() = LocalDateTime.ofInstant(Instant.ofEpochMilli(wallClock()), ZoneId.systemDefault())
	private fun stamp(): String = STAMP.format(local())

	fun resetForTests() {
		optionOn = false; sessionOn = false; spikeArmed = false; ApexWorkTimer.armed = false; ApexWorkTimer.clear()
		stats.clear(); lastFrameAt = 0; tickNanos = 0; ticks = 0; tickStartedAt = 0; spikeFile = null
		spikeThresholdNanos = SPIKE_FRAME_NANOS; spikeWindowNanos = SPIKE_WINDOW_NANOS
	}

	private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
	private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")
	private val FILE_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
}
