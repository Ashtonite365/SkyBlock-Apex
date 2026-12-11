// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.test.ours.pv

import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import dev.ashtonite365.apex.apis.ProfileApi
import dev.ashtonite365.apex.apis.ProfileApiException
import dev.ashtonite365.apex.apis.RawResponse
import dev.ashtonite365.apex.apis.UrsaManager
import dev.ashtonite365.apex.features.profileviewer.ProfileViewer
import dev.ashtonite365.apex.test.testutil.AutoBootstrapExtension

@ExtendWith(AutoBootstrapExtension::class)
class ProfileApiTest {

	private val ursa500 = RawResponse(500, "500 Internal Error\n\nError id: 42620bd1-6a3a-4055-bec9-54d5ddd69476")

	@Test fun plainText500IsAnApiErrorNotAParserCrash() {
		val e = assertThrows<ProfileApiException> { ProfileApi.decode(ursa500) }
		assertEquals(500, e.status)
		assertFalse(e.badBody)
		assertEquals("profile API unavailable (500), retry", e.userMessage)
		assertNull(e.cause, "the body must never be handed to the JSON parser")
		assertEquals("500 Internal Error", ProfileApi.snippet(ursa500.body))
	}

	@Test fun messagesCarryTheStatus() {
		assertEquals("profile API unavailable (502), retry", ProfileApiException(502).userMessage)
		assertEquals("profile API unavailable (429), retry", ProfileApiException(429).userMessage)
		assertEquals("profile API unavailable (network error), retry", ProfileApiException(null).userMessage)
		assertEquals("profile API unavailable (bad response), retry", ProfileApiException(200, badBody = true).userMessage)
	}

	@Test fun okBodiesAreCheckedBeforeParsing() {
		val ok = ProfileApi.decode(RawResponse(200, " {\"success\": true, \"profiles\": []}\n"))
		assertEquals(JsonPrimitive(true), ok["success"])
		val html = assertThrows<ProfileApiException> { ProfileApi.decode(RawResponse(200, "<html>Cloudflare</html>")) }
		assertTrue(html.badBody); assertEquals(200, html.status)
		val broken = assertThrows<ProfileApiException> { ProfileApi.decode(RawResponse(200, "{\"success\": tr")) }
		assertTrue(broken.badBody)
		val array = assertThrows<ProfileApiException> { ProfileApi.decode(RawResponse(200, "[1]")) }
		assertTrue(array.badBody)
	}

	@Test fun transient500RecoversWithBackoff() = runBlocking {
		val answers = ArrayDeque(listOf(ursa500, RawResponse(503, "busy"), RawResponse(200, "{\"success\":true}")))
		val slept = mutableListOf<Long>()
		var calls = 0
		val json = ProfileApi.fetchJson(send = { calls++; answers.removeFirst() }, sleep = { slept += it })
		assertEquals(JsonPrimitive(true), json["success"])
		assertEquals(3, calls)
		assertEquals(ProfileApi.DEFAULT_BACKOFF_MS, slept)
	}

	@Test fun permanent500GivesUpWithTheCleanError() = runBlocking {
		var calls = 0
		val slept = mutableListOf<Long>()
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileApi.fetchJson(send = { calls++; ursa500 }, sleep = { slept += it }) } }
		assertEquals(500, e.status)
		assertEquals(1 + ProfileApi.DEFAULT_BACKOFF_MS.size, calls)
		assertEquals(ProfileApi.DEFAULT_BACKOFF_MS, slept)
		assertEquals("profile API unavailable (500), retry", e.userMessage)
	}

	@Test fun clientErrorsAreNotRetried() = runBlocking {
		var calls = 0
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileApi.fetchJson(send = { calls++; RawResponse(404, "nope") }, sleep = { error("no sleep") }) } }
		assertEquals(404, e.status); assertEquals(1, calls)
	}

	@Test fun rejectedTokenTriggersOneFreshHandshake() = runBlocking {
		val answers = ArrayDeque(listOf(RawResponse(401, "bad token"), RawResponse(200, "{}")))
		var dropped = 0
		ProfileApi.fetchJson(send = { answers.removeFirst() }, dropSession = { dropped++ }, sleep = { error("no sleep") })
		assertEquals(1, dropped)

		var calls = 0
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileApi.fetchJson(send = { calls++; RawResponse(403, "") }, dropSession = { dropped++ }, sleep = { }) } }
		assertEquals(403, e.status); assertEquals(2, calls); assertEquals(2, dropped)
	}

	@Test fun networkErrorsAreRetriedThenReported() = runBlocking {
		var calls = 0
		val json = ProfileApi.fetchJson(send = { if (calls++ == 0) throw IOException("reset") else RawResponse(200, "{}") }, sleep = { })
		assertTrue(json.isEmpty()); assertEquals(2, calls)
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileApi.fetchJson(send = { throw java.net.http.HttpTimeoutException("slow") }, sleep = { }) } }
		assertNull(e.status)
		assertEquals("profile API unavailable (network error), retry", e.userMessage)
	}

	@Test fun loadSafelyNeverShowsTheRawException() = runBlocking {
		val api = ProfileViewer.loadSafely("Ashtonite365") { throw ProfileApiException(500, detail = "500 Internal Error") }
		api as ProfileViewer.LoadResult.Error
		assertTrue(api.retryable)
		assertEquals("profile API unavailable (500), retry", api.message.string)
		val other = ProfileViewer.loadSafely("x") { throw IllegalStateException("Unexpected JSON token at offset 5") }
		other as ProfileViewer.LoadResult.Error
		assertTrue(other.retryable)
		assertFalse(other.message.string.contains("Unexpected JSON"), other.message.string)
	}

	@Test fun fallsBackToThisSessionsLastGoodCopy() {
		ProfileViewer.clearCache()
		val uuid = UUID(7, 8)
		val e = ProfileApiException(500)
		assertThrows<ProfileApiException> { ProfileViewer.fallbackOrThrow(uuid, e) }
		val data = ProfileViewer.PlayerProfiles(uuid, "Ash", "§7Ash", listOf(), null)
		ProfileViewer.remember(data, now = 1_000_000)
		val fallback = ProfileViewer.fallbackOrThrow(uuid, e, now = 1_000_000 + 5 * 60_000)
		assertEquals(data, fallback.data)
		assertEquals("§eCached 5m ago: profile API unavailable (500), retry", fallback.stale!!.string)
		assertThrows<ProfileApiException> { ProfileViewer.fallbackOrThrow(UUID(9, 9), e) }
		ProfileViewer.clearCache()
	}

	@Test fun profilesEndpointUrl() {
		val uuid = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5")
		assertEquals("https://ursa.notenoughupdates.org/v1/hypixel/v2/profiles/069a79f4-44e9-4726-a5be-fca90e38aaf5",
			UrsaManager.urlFor("ursa.notenoughupdates.org", "v1/hypixel/v2/profiles/$uuid".split("/")).toString())
	}
}
