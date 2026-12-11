// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util.perf

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class BackgroundAppender(name: String) {
	private val exec: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, name).apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }

	fun submit(write: () -> Unit) {
		exec.execute { runCatching(write) }
	}

	fun drain(timeoutMs: Long = 5_000) {
		exec.submit {}.get(timeoutMs, TimeUnit.MILLISECONDS)
	}
}
