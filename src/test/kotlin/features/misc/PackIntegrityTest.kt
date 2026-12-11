// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.misc

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import dev.ashtonite365.apex.features.misc.BuiltinHypixelPack
import dev.ashtonite365.apex.features.misc.HypixelPackApi
import dev.ashtonite365.apex.features.misc.HypixelPackCache
import dev.ashtonite365.apex.features.misc.HypixelPackFetcher
import dev.ashtonite365.apex.features.misc.PackHash
import dev.ashtonite365.apex.features.misc.PackIncomplete
import dev.ashtonite365.apex.features.misc.PackIntegrity

class PackIntegrityTest {
	@TempDir lateinit var tmp: Path

	private val oldKeep = listOf(
		Regex("^assets/[^/]+/font/.+\\.json$"),
		Regex("^assets/hypixel_skyblock/textures/gui/(stats|skills|icons|mobs|weather)\\.png$"),
		Regex("^assets/hypixel_skyblock/textures/gui/icons/[^/]+\\.png$"),
		Regex("^assets/[^/]+/textures/gui/sprites/tooltip/[^/]+\\.png(\\.mcmeta)?$"),
		Regex("^assets/minecraft/shaders/core/text\\.(vsh|fsh)$"),
		Regex("^assets/minecraft/shaders/include/[^/]+\\.glsl$"),
	)
	private val oldMeta = setOf("pack.mcmeta", "pack.png", "LICENSE", "README-APEX.txt", "APEX-FIXES.txt")
	private val oldServes: (String) -> Boolean = { it in oldMeta || oldKeep.any { r -> r.matches(it) } }

	private val four = listOf(
		"assets/hypixel_skyblock/textures/gui/emblems/guilty_emblem.png",
		"assets/hypixel_skyblock/textures/gui/emblems/innocent_emblem.png",
		"assets/hypixel_skyblock/textures/gui/emblems/vote_emblem.png",
		"assets/hypixel_skyblock/textures/menu/map/hub_map.png",
	)

	private fun zip(entries: Map<String, String>): ByteArray {
		val bo = ByteArrayOutputStream()
		ZipOutputStream(bo).use { z -> for ((n, t) in entries) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
		return bo.toByteArray()
	}

	private fun bitmap(file: String) = """{"type":"bitmap","file":"${file}","ascent":8,"height":8,"chars":["a"]}"""

	private fun miniPack(without: Set<String> = emptySet()): Map<String, String> {
		val m = linkedMapOf(
			"pack.mcmeta" to """{"pack":{"pack_format":97,"description":"orig"}}""",
			"assets/minecraft/font/default.json" to """{"providers":[
				${bitmap("hypixel_skyblock:gui/stats.png")},
				${bitmap("hypixel_skyblock:gui/emblems/guilty_emblem.png")},
				${bitmap("hypixel_skyblock:gui/emblems/innocent_emblem.png")},
				${bitmap("hypixel_skyblock:gui/emblems/vote_emblem.png")},
				${bitmap("minecraft:font/ascii.png")}]}""",
			"assets/hypixel_skyblock/font/map.json" to """{"providers":[${bitmap("hypixel_skyblock:menu/map/hub_map.png")},{"type":"space","advances":{"a":-1}}]}""",
			"assets/hypixel_skyblock/textures/gui/stats.png" to "stats",
			"assets/hypixel_skyblock/textures/gui/sprites/tooltip/epic_frame.png" to "frame",
			"assets/hypixel_skyblock/textures/item/sword.png" to "dropped",
		)
		for (f in four) m[f] = "png:$f"
		without.forEach { m.remove(it) }
		return m
	}

	private fun files(root: Path) = Files.walk(root).use { s -> s.filter { Files.isRegularFile(it) }.map { root.relativize(it).toString().replace('\\', '/') }.toList() }

	private class Api(val sha: String) { fun body() = """{"success":true,"packs":[{"id":"SkyBlock","versions":[{"packFormat":97,"hash":"$sha","url":"https://resourcepacks.hypixel.net/SkyBlock/t/97.zip"}]}]}""" }
	private class Http(val bytes: ByteArray) : HypixelPackFetcher.Http {
		val calls = mutableListOf<String>()
		override fun get(url: String, maxBytes: Long): ByteArray { calls += url; return if (url == HypixelPackApi.PACKS_URL) Api(PackHash.sha1(bytes)).body().toByteArray() else bytes }
	}
	private class Notes : HypixelPackFetcher.Notifier {
		val ready = mutableListOf<Path>(); val recovered = mutableListOf<List<String>>(); val unavailable = mutableListOf<String>()
		override fun ready(root: Path, downloaded: Boolean) { ready.add(root) }
		override fun recovered(files: List<String>) { recovered += files }
		override fun unavailable(reason: String) { unavailable += reason }
	}

	@Test
	fun newKeepListNeedsNoRecovery() {
		val b = zip(miniPack())
		val cache = HypixelPackCache(tmp)
		val ex = cache.extractChecked(cache.store(b, PackHash.sha1(b)), "d")
		assertEquals(emptyList<String>(), ex.recovered)
		for (f in four) assertTrue(Files.isRegularFile(ex.root.resolve(f)), f)
		assertFalse(Files.exists(ex.root.resolve("assets/hypixel_skyblock/textures/item/sword.png")), "non-referenced items stay dropped")
		assertTrue(BuiltinHypixelPack.serves(four[0], true) && BuiltinHypixelPack.serves(four[3], true))
	}

	@Test
	fun oldKeepListIsCaughtAndRecoveredExactly() {
		val b = zip(miniPack())
		val cache = HypixelPackCache(tmp, keep = oldServes)
		val ex = cache.extractChecked(cache.store(b, PackHash.sha1(b)), "d")
		assertEquals(four.sorted(), ex.recovered.sorted())
		for (f in four) assertEquals("png:$f", Files.readString(ex.root.resolve(f)))
		assertFalse(Files.exists(ex.root.resolve("assets/hypixel_skyblock/textures/item/sword.png")), "only referenced files come back")

		assertEquals(emptyList<String>(), cache.extractChecked(cache.store(b, PackHash.sha1(b)), "d").recovered)
	}

	@Test
	fun aReusedExtractionIsVerifiedToo() {

		val b = zip(miniPack())
		val cache = HypixelPackCache(tmp, keep = oldServes)
		val cached = cache.store(b, PackHash.sha1(b))
		val root = cache.extractChecked(cached, "d").root
		Files.delete(root.resolve(four[0])); Files.delete(root.resolve(four[3]))
		assertTrue(Files.isRegularFile(root.resolve(".apex-complete")))
		val again = cache.extractChecked(cached, "d")
		assertEquals(listOf(four[0], four[3]), again.recovered.sorted())
		assertTrue(Files.isRegularFile(root.resolve(four[0])))
	}

	@Test
	fun fetcherReportsRecoveryAndNotifies() {
		val b = zip(miniPack()); val notes = Notes(); val http = Http(b)
		val r = HypixelPackFetcher(HypixelPackCache(tmp, keep = oldServes), http, notes).run()
		assertTrue(r is HypixelPackFetcher.Result.Fresh, "$r"); r as HypixelPackFetcher.Result.Fresh
		assertEquals(four.sorted(), r.recovered.sorted())
		assertEquals(listOf(four.sorted()), notes.recovered.map { it.sorted() })
		assertEquals(1, notes.ready.size); assertEquals(0, notes.unavailable.size)
		assertEquals(2, http.calls.size, "api + one zip download, no re-download when the zip had everything")
		val clean = Notes()
		val r2 = HypixelPackFetcher(HypixelPackCache(tmp.resolve("n")), Http(b), clean).run() as HypixelPackFetcher.Result.Fresh
		assertEquals(emptyList<String>(), r2.recovered); assertEquals(0, clean.recovered.size)
	}

	@Test
	fun missingFromTheZipTooRedownloadsOnceThenSkipsThePack() {
		val b = zip(miniPack(without = setOf(four[1])))
		val notes = Notes(); val http = Http(b)
		val r = HypixelPackFetcher(HypixelPackCache(tmp), http, notes).run()
		assertTrue(r is HypixelPackFetcher.Result.Unavailable, "$r")
		assertEquals(0, notes.ready.size, "a pack that would break the default font is never registered")
		assertEquals(1, notes.unavailable.size)
		assertTrue(notes.unavailable[0].contains("innocent_emblem.png"), notes.unavailable[0])
		assertEquals(listOf(HypixelPackApi.PACKS_URL, "https://resourcepacks.hypixel.net/SkyBlock/t/97.zip", "https://resourcepacks.hypixel.net/SkyBlock/t/97.zip"), http.calls, "exactly one retry download")

		val off = Notes()
		val r2 = HypixelPackFetcher(HypixelPackCache(tmp), object : HypixelPackFetcher.Http { override fun get(url: String, maxBytes: Long): ByteArray = throw IOException("offline") }, off).run()
		assertTrue(r2 is HypixelPackFetcher.Result.Unavailable, "$r2"); assertEquals(0, off.ready.size)

		val cache = HypixelPackCache(tmp.resolve("x"))
		val e = assertThrows(PackIncomplete::class.java) { cache.extractChecked(cache.store(b, PackHash.sha1(b)), "d") }
		assertEquals(listOf(four[1]), e.report.missing)
	}

	@Test
	fun referencesCoverFontProvidersShadersAndTextures() {
		val root = tmp.resolve("pack")
		fun put(rel: String, text: String) { val p = root.resolve(rel); Files.createDirectories(p.parent); Files.writeString(p, text) }
		put("assets/a/font/f.json", """{"providers":[
			{"type":"bitmap","file":"a:x/y.png","chars":["a"]},
			{"type":"bitmap","file":"plain.png","chars":["a"]},
			{"type":"ttf","file":"b:t.ttf","size":8},
			{"type":"reference","id":"a:other"},
			{"type":"legacy_unicode","sizes":"a:s.bin","template":"a:uni/page_%s.png"},
			{"type":"space","advances":{"a":1}},
			{"type":"bitmap","file":"a:../evil.png","chars":["a"]}]}""")
		put("assets/a/sprites/s.json", """{"layers":[{"texture":"a:gui/lay"},{"texture":"a:gui/lay2.png"}]}""")
		put("assets/minecraft/shaders/core/text.fsh", "#moj_import <minecraft:fog.glsl>\n#moj_import <a:inc.glsl>\n#moj_import <dynamictransforms.glsl>\n")
		put("pack.mcmeta", """{"pack":{"texture":"ignored:x"}}""")
		val want = setOf(
			"assets/a/textures/x/y.png", "assets/minecraft/textures/plain.png", "assets/b/font/t.ttf", "assets/a/font/other.json",
			"assets/a/textures/uni/page_%s.png", "a:../evil.png", "assets/a/textures/gui/lay.png", "assets/a/textures/gui/lay2.png",
			"assets/minecraft/shaders/include/fog.glsl", "assets/a/shaders/include/inc.glsl", "assets/minecraft/shaders/include/dynamictransforms.glsl",
		)
		assertEquals(want, PackIntegrity.referenced(root))

		val rep = PackIntegrity.verify(root, null)
		assertEquals(want.toList().sorted(), rep.missing.sorted()); assertEquals(emptyList<String>(), rep.recovered)
	}

	@Test
	fun minecraftFilesThePackDoesNotShipAreLeftToTheGame() {
		val b = zip(miniPack())
		val cache = HypixelPackCache(tmp)
		val cached = cache.store(b, PackHash.sha1(b))
		val root = cache.extractChecked(cached, "d").root
		val rep = PackIntegrity.verify(root, cached.zip)
		assertEquals(emptyList<String>(), rep.missing)
		assertEquals(listOf("assets/minecraft/textures/font/ascii.png"), rep.vanilla)
	}

	@Test
	fun realHypixelPack() {
		val path = System.getenv("APEX_HYPIXEL_PACK_ZIP")
		assumeTrue(path != null && Files.isRegularFile(Path.of(path)), "APEX_HYPIXEL_PACK_ZIP not set")
		val bytes = Files.readAllBytes(Path.of(path!!)); val sha = PackHash.sha1(bytes)

		val oldCache = HypixelPackCache(tmp.resolve("old"), keep = oldServes)
		val before = oldCache.store(bytes, sha)
		val old = oldCache.extractChecked(before, "d")
		println("REAL PACK, OLD keep-list: recovered " + old.recovered.size + ": " + old.recovered.sorted())
		assertEquals(four.sorted(), old.recovered.sorted())
		for (f in four) assertTrue(Files.size(old.root.resolve(f)) > 0, f)

		val newCache = HypixelPackCache(tmp.resolve("new"))
		val now = newCache.extractChecked(newCache.store(bytes, sha), "d")
		println("REAL PACK, NEW keep-list: recovered " + now.recovered.size)
		assertEquals(emptyList<String>(), now.recovered)
		assertEquals(PackIntegrity.verify(now.root, null).missing, emptyList<String>())

		assertEquals(files(now.root).filter { it != ".apex-complete" }.sorted(), files(old.root).filter { it != ".apex-complete" }.sorted())
	}
}
