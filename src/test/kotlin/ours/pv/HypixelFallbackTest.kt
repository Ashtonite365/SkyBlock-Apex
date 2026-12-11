// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.test.ours.pv

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import dev.ashtonite365.apex.apis.HypixelApi
import dev.ashtonite365.apex.apis.ProfileApiException
import dev.ashtonite365.apex.apis.RawResponse
import dev.ashtonite365.apex.features.profileviewer.ProfileViewer
import dev.ashtonite365.apex.test.testutil.AutoBootstrapExtension
import dev.ashtonite365.apex.test.testutil.RepoFile

@ExtendWith(AutoBootstrapExtension::class)
class HypixelFallbackTest {
	private val ursa500 = RawResponse(500, "500 Internal Error\n\nError id: 42620bd1")
	private val fakeKey = "test-key-not-real"
	private val uuid = "0123456789abcdef0123456789abcdef"
	private val profilesBody = """{"success":true,"profiles":[{"profile_id":"p1","cute_name":"Apple","selected":true,"members":{"$uuid":{"x":1}}}]}"""
	private val ursaCalls = mutableListOf<String>()
	private val hyCalls = mutableListOf<Pair<String, String>>()
	private val sleeps = mutableListOf<Long>()
	private var hyAnswer: (String) -> RawResponse = { RawResponse(200, profilesBody) }
	private var key = fakeKey
	private var enabled = true

	@BeforeEach fun setUp() {
		ProfileViewer.ursaSend = { ursaCalls += it; ursa500 }
		ProfileViewer.hypixelSend = { p, k -> hyCalls += p to k; hyAnswer(p) }
		ProfileViewer.apiKey = { key }; ProfileViewer.fallbackEnabled = { enabled }
		ProfileViewer.sleep = { sleeps += it }
	}
	@AfterEach fun tearDown() {
		ProfileViewer.ursaSend = { dev.ashtonite365.apex.apis.UrsaManager.requestRaw(it.split("/")) }
		ProfileViewer.hypixelSend = { p, k -> HypixelApi.requestRaw(p, k) }
		ProfileViewer.apiKey = { ProfileViewer.TConfig.hypixelApiKey }; ProfileViewer.fallbackEnabled = { ProfileViewer.TConfig.hypixelApiFallback }
		ProfileViewer.sleep = { kotlinx.coroutines.delay(it) }
	}

	@Test fun pathsMapToTheHypixelEndpoints() {
		assertEquals("v2/skyblock/profiles?uuid=$uuid", HypixelApi.pathFor("v1/hypixel/v2/profiles/$uuid"))
		assertEquals("v2/player?uuid=$uuid", HypixelApi.pathFor("v1/hypixel/v2/player/$uuid"))
		assertEquals("v2/skyblock/garden?profile=$uuid", HypixelApi.pathFor("v1/hypixel/v2/garden/$uuid"))
		assertEquals("v2/skyblock/museum?profile=$uuid", HypixelApi.pathFor("v1/hypixel/v2/museum/$uuid"))
		assertNull(HypixelApi.pathFor("v1/other/thing"))
		assertEquals("https://api.hypixel.net/", HypixelApi.BASE)
	}

	@Test fun ursaOkNeverTouchesHypixel() = runBlocking {
		ProfileViewer.ursaSend = { RawResponse(200, profilesBody) }
		val (json, source) = ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid")
		assertEquals(ProfileViewer.Source.URSA, source); assertTrue(json.containsKey("profiles")); assertTrue(hyCalls.isEmpty())
	}

	@Test fun ursaDownUsesHypixelAfterUrsasRetries() = runBlocking {
		val (json, source) = ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid")
		assertEquals(ProfileViewer.Source.HYPIXEL, source)
		assertEquals(3, ursaCalls.size, "Ursa's own retries first"); assertEquals(listOf(600L, 1800L), sleeps)
		assertEquals(listOf("v2/skyblock/profiles?uuid=$uuid" to fakeKey), hyCalls, "key only as the header argument, never in the path")
		assertEquals("Apple", (json["profiles"] as kotlinx.serialization.json.JsonArray).let { (it[0] as kotlinx.serialization.json.JsonObject)["cute_name"].toString().trim('"') })
	}

	@Test fun noKeyGivesTheClearMessage() {
		key = "  "
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid") } }
		assertEquals("profile API unavailable (500). Set your Hypixel API key in /apex settings to use the fallback", e.userMessage)
		assertEquals(500, e.status); assertTrue(hyCalls.isEmpty())
		val r = runBlocking { ProfileViewer.loadSafely("x") { throw e } }
		assertTrue(r is ProfileViewer.LoadResult.Error && r.retryable, "Retry offered")
		assertEquals(e.userMessage, (r as ProfileViewer.LoadResult.Error).message.string)
	}

	@Test fun fallbackOffKeepsUrsasError() {
		enabled = false
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid") } }
		assertEquals("profile API unavailable (500), retry", e.userMessage); assertTrue(hyCalls.isEmpty())
	}

	@Test fun rejectedKey403IsFinalAndClean() {
		hyAnswer = { RawResponse(403, """{"success":false,"cause":"Invalid API key"}""") }
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid") } }
		assertEquals(1, hyCalls.size, "403 is not retried"); assertEquals(403, e.status)
		assertEquals("Hypixel API key rejected (403). Check your key in /apex settings, then retry", e.userMessage)
		assertFalse(e.message!!.contains(fakeKey) || e.userMessage.contains(fakeKey), "key never in a message")
	}

	@Test fun rateLimit429RetriedThenClean() {
		hyAnswer = { RawResponse(429, """{"success":false,"cause":"Key throttle","throttle":true}""") }
		val e = assertThrows<ProfileApiException> { runBlocking { ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid") } }
		assertEquals(3, hyCalls.size, "429 retried with the same backoff")
		assertEquals("Hypixel API rate limit reached (429). Wait a minute, then retry", e.userMessage)

		hyCalls.clear(); var n = 0; hyAnswer = { if (n++ == 0) RawResponse(429, "{}") else RawResponse(200, profilesBody) }
		assertEquals(ProfileViewer.Source.HYPIXEL, runBlocking { ProfileViewer.profileJson("v1/hypixel/v2/profiles/$uuid") }.second)
	}

	@Test fun gardenAndMuseumFallBackToo() = runBlocking {
		hyAnswer = { p -> if (p.contains("garden")) RawResponse(200, """{"success":true,"garden":{"garden_experience":5}}""") else RawResponse(200, """{"success":true,"members":{}}""") }
		assertTrue(ProfileViewer.profileJson("v1/hypixel/v2/garden/$uuid").first.containsKey("garden"))
		assertTrue(ProfileViewer.profileJson("v1/hypixel/v2/museum/$uuid").first.containsKey("members"))
		assertEquals(listOf("v2/skyblock/garden?profile=$uuid", "v2/skyblock/museum?profile=$uuid"), hyCalls.map { it.first })
	}

	@Test fun cacheIsTheLastResortAndSaysSo() {
		val data = ProfileViewer.PlayerProfiles(java.util.UUID.randomUUID(), "n", "n", emptyList(), null)
		ProfileViewer.clearCache(); ProfileViewer.remember(data, now = 0)
		val r = ProfileViewer.fallbackOrThrow(data.uuid, ProfileApiException(429).withMessage(HypixelApi.failureMessage(ProfileApiException(429))), now = 120_000)
		assertEquals(ProfileViewer.Source.CACHE, r.source)
		assertTrue(r.stale!!.string.contains("rate limit reached (429)"), r.stale!!.string)
		ProfileViewer.clearCache()
	}

	@Test fun noKeyInSourcesOrLogs() {
		val api = RepoFile("src/main/kotlin/apis/HypixelApi.kt").readText()
		assertTrue(api.contains("header(\"API-Key\", key)"))
		assertFalse(Regex("logger\\.[a-z]+\\([^)]*\\bkey\\b").containsMatchIn(api), "key never logged")
		val pv = RepoFile("src/main/kotlin/features/profileviewer/ProfileViewer.kt").readText()
		assertTrue(pv.contains("string(\"hypixel-api-key\") { \"\" }"), "no baked-in default key")
		assertTrue(pv.contains("toggle(\"hypixel-api-fallback\") { true }"), "fallback on by default")
		assertFalse(Regex("logger\\.[a-z]+\\([^\\n]*apiKey\\(\\)").containsMatchIn(pv))
	}
}
