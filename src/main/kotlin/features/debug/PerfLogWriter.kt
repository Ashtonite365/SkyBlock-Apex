// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.debug

import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

object PerfLogWriter {
	private class Line(val file: File, val text: String)

	private val queue = LinkedBlockingQueue<Line>(50_000)
	@Volatile var dropped = 0L; private set
	@Volatile private var started = false

	fun append(file: File, text: String) {
		ensureStarted()
		if (!queue.offer(Line(file, text))) dropped++
	}

	@Synchronized
	private fun ensureStarted() {
		if (started) return
		started = true
		Thread(::run, "Apex perf log writer").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
	}

	private fun run() {
		val batch = ArrayList<Line>(512)
		while (true) {
			try {
				val first = queue.poll(1, TimeUnit.SECONDS) ?: continue
				batch += first
				queue.drainTo(batch, 4096)
				for ((file, lines) in batch.groupBy { it.file }) {
					file.parentFile?.mkdirs()
					file.appendText(lines.joinToString("") { it.text + "\n" })
				}
			} catch (e: InterruptedException) {
				return
			} catch (e: Exception) {
				dev.ashtonite365.apex.Apex.logger.warn("Apex perf log write failed", e)
			} finally {
				batch.clear()
			}
		}
	}

	fun flush(maxMillis: Long = 500) {
		val until = System.currentTimeMillis() + maxMillis
		while (queue.isNotEmpty() && System.currentTimeMillis() < until) Thread.sleep(10)
	}
}
