// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.apis

import java.io.IOException
import java.net.http.HttpTimeoutException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import dev.ashtonite365.apex.Apex

class ProfileApiException(val status: Int?, val badBody: Boolean = false, val detail: String = "", cause: Throwable? = null,

	private val custom: String? = null) :
	IOException("profile API call failed: " + (status?.toString() ?: "network error") + (if (detail.isNotEmpty()) " ($detail)" else ""), cause) {

	val userMessage: String get() = custom ?: ProfileApi.unavailableMessage(this)

	fun withMessage(text: String) = ProfileApiException(status, badBody, detail, this, text)
}

data class RawResponse(val status: Int, val body: String)

object ProfileApi {

	val DEFAULT_BACKOFF_MS = listOf(600L, 1800L)

	fun isTransient(status: Int) = status >= 500 || status == 408 || status == 429

	fun isAuthRejected(status: Int) = status == 401 || status == 403

	fun decode(response: RawResponse): JsonObject {
		if (response.status != 200) throw ProfileApiException(response.status, detail = snippet(response.body))
		val text = response.body.trim()
		if (!text.startsWith("{")) throw ProfileApiException(200, badBody = true, detail = snippet(response.body))
		return try {
			Apex.json.parseToJsonElement(text) as? JsonObject ?: throw ProfileApiException(200, badBody = true, detail = snippet(text))
		} catch (e: ProfileApiException) {
			throw e
		} catch (e: Exception) {
			throw ProfileApiException(200, badBody = true, detail = snippet(text), cause = e)
		}
	}

	suspend fun fetchJson(
		send: suspend () -> RawResponse,
		dropSession: () -> Unit = {},

		reauth: Boolean = true,
		backoffMs: List<Long> = DEFAULT_BACKOFF_MS,
		sleep: suspend (Long) -> Unit = { delay(it) },
	): JsonObject {
		var waits = 0
		var reauthed = false
		while (true) {
			val failure: ProfileApiException = try {
				return decode(send())
			} catch (e: ProfileApiException) {
				e
			} catch (e: HttpTimeoutException) {
				ProfileApiException(null, detail = "timeout", cause = e)
			} catch (e: IOException) {
				ProfileApiException(null, detail = e.javaClass.simpleName, cause = e)
			}
			val status = failure.status
			when {
				status != null && isAuthRejected(status) && reauth && !reauthed -> { reauthed = true; dropSession() }
				(status == null || isTransient(status)) && waits < backoffMs.size -> {
					Apex.logger.warn("Profile API attempt ${waits + 1} failed (${failure.message}); retrying in ${backoffMs[waits]} ms")
					sleep(backoffMs[waits++])
				}
				else -> throw failure
			}
		}
	}

	fun unavailableMessage(e: ProfileApiException): String = when {
		e.badBody -> "profile API unavailable (bad response), retry"
		e.status == null -> "profile API unavailable (network error), retry"
		else -> "profile API unavailable (${e.status}), retry"
	}

	fun snippet(body: String): String = body.trim().lineSequence().firstOrNull().orEmpty().take(80)
}
