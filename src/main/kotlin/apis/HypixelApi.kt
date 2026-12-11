// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.apis

import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.coroutines.future.await
import dev.ashtonite365.apex.Apex
import dev.ashtonite365.apex.util.net.HttpUtil

object HypixelApi {
	const val BASE = "https://api.hypixel.net/"
	private val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(20)

	private val PROFILES = Regex("^v1/hypixel/v2/profiles/([0-9a-fA-F-]{32,36})$")
	private val PLAYER = Regex("^v1/hypixel/v2/player/([0-9a-fA-F-]{32,36})$")
	private val GARDEN = Regex("^v1/hypixel/v2/garden/([0-9a-fA-F-]{32,36})$")
	private val MUSEUM = Regex("^v1/hypixel/v2/museum/([0-9a-fA-F-]{32,36})$")

	fun pathFor(ursaPath: String): String? {
		PROFILES.matchEntire(ursaPath)?.let { return "v2/skyblock/profiles?uuid=${it.groupValues[1]}" }
		PLAYER.matchEntire(ursaPath)?.let { return "v2/player?uuid=${it.groupValues[1]}" }
		GARDEN.matchEntire(ursaPath)?.let { return "v2/skyblock/garden?profile=${it.groupValues[1]}" }
		MUSEUM.matchEntire(ursaPath)?.let { return "v2/skyblock/museum?profile=${it.groupValues[1]}" }
		return null
	}

	suspend fun requestRaw(path: String, key: String): RawResponse {
		val request = HttpUtil.request(BASE + path)
		request.request.timeout(REQUEST_TIMEOUT)
		request.header("API-Key", key)
		val response = request.execute(HttpResponse.BodyHandlers.ofString()).await()
		if (response.statusCode() != 200) Apex.logger.warn("Hypixel API answered ${response.statusCode()} (${path.substringBefore('?')})")
		return RawResponse(response.statusCode(), response.body() ?: "")
	}

	fun noKeyMessage(ursa: ProfileApiException): String =
		"profile API unavailable (${statusText(ursa)}). Set your Hypixel API key in /apex settings to use the fallback"

	fun failureMessage(e: ProfileApiException): String = when (e.status) {
		403 -> "Hypixel API key rejected (403). Check your key in /apex settings, then retry"
		429 -> "Hypixel API rate limit reached (429). Wait a minute, then retry"
		else -> "profile API unavailable (Ursa and Hypixel API: ${statusText(e)}), retry"
	}

	private fun statusText(e: ProfileApiException) = when { e.badBody -> "bad response"; e.status == null -> "network error"; else -> e.status.toString() }
}
