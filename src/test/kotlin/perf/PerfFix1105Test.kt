// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.test.perf

import dev.ashtonite365.apex.features.combat.DeployableNames
import dev.ashtonite365.apex.features.misc.ActionBarStats
import dev.ashtonite365.apex.features.misc.RepoMobTable
import dev.ashtonite365.apex.features.render.farterrain.surface.BlockClass
import dev.ashtonite365.apex.features.render.farterrain.surface.BlockClassifier
import dev.ashtonite365.apex.features.render.farterrain.surface.ColumnReader
import dev.ashtonite365.apex.features.render.farterrain.surface.SurfaceChunk
import dev.ashtonite365.apex.features.render.farterrain.surface.SurfaceExtractor
import dev.ashtonite365.apex.util.perf.BackgroundAppender
import dev.ashtonite365.apex.util.perf.SameInputCache
import java.nio.file.Files
import java.util.concurrent.Executor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PerfFix1105Test {
	private fun nsPerOp(reps: Int, body: () -> Unit): Double {
		repeat(reps / 4 + 1) { body() }
		val samples = DoubleArray(5)
		for (s in samples.indices) {
			val t0 = System.nanoTime()
			repeat(reps) { body() }
			samples[s] = (System.nanoTime() - t0).toDouble() / reps
		}
		samples.sort()
		return samples[2]
	}

	private val bar = "§c1,234/1,500❤     §a512§a❈ Defense     §b800/1,000✎ Mana"

	@Test
	fun sameInputCacheReturnsTheSameResultAsParsing() {
		val cache = SameInputCache<String, ActionBarStats.Parsed> { ActionBarStats.parse(it) }
		val texts = listOf(bar, bar, bar, "§c99/100❤", "§c99/100❤", bar)
		for (t in texts) assertEquals(ActionBarStats.parse(t), cache[t], t)
		assertEquals(3L, cache.misses)
		assertEquals(3L, cache.hits)
	}

	@Test
	fun actionBarParseBenchmark() {
		val cache = SameInputCache<String, ActionBarStats.Parsed> { ActionBarStats.parse(it) }
		var sink = 0
		val before = nsPerOp(20_000) { sink += ActionBarStats.parse(bar).health ?: 0 }
		val after = nsPerOp(20_000) { sink += cache[bar].health ?: 0 }
		println("[perffix-1105] action bar parse per packet: before %.0f ns, after (repeat text) %.0f ns (sink $sink)".format(before, after))
		assertTrue(after < before, "cache hit should be cheaper than a parse")
	}

	@Test
	fun repoTableWarmsInTheBackgroundAndRebuildsOnReload() {
		val queued = ArrayList<Runnable>()
		val exec = Executor { queued.add(it) }
		var src = mapOf("a" to 1)
		var builds = 0
		val t = RepoMobTable(source = { src }, executor = exec) { m -> builds++; m.keys.sorted() }
		t.warmIfStale(); t.warmIfStale()
		assertEquals(1, queued.size)
		queued.removeAt(0).run()
		assertEquals(listOf("a"), t.get())
		assertEquals(0, t.syncBuilds)
		t.warmIfStale(); assertTrue(queued.isEmpty())
		src = mapOf("a" to 1, "b" to 2)
		assertEquals(listOf("a", "b"), t.get())
		assertEquals(1, t.syncBuilds)
		assertEquals(2, builds)
	}

	@Test
	fun repoTableFirstUseBenchmark() {
		val mobs = (0 until 3000).associate { "mob$it" to "Damage: ${it * 7}" }
		val build: (Map<String, String>) -> List<Pair<String, Int>> = { m -> m.map { (k, v) -> k to Regex("\\d+").find(v)!!.value.toInt() } }
		val t0 = System.nanoTime(); build(mobs); val lazyFirstUseNs = System.nanoTime() - t0
		val direct = Executor { it.run() }
		val t = RepoMobTable(source = { mobs }, executor = direct, build = build)
		t.warmIfStale()
		val t1 = System.nanoTime(); val got = t.get(); val warmFirstUseNs = System.nanoTime() - t1
		assertSame(got, t.get())
		println("[perffix-1105] repo mob table first use on game thread: before (lazy) %.3f ms, after (warmed) %.4f ms".format(lazyFirstUseNs / 1e6, warmFirstUseNs / 1e6))
		assertTrue(warmFirstUseNs < lazyFirstUseNs)
	}

	private val deployRegex = "((?:Radiant|Mana Flux|Overflux|Plasmaflux|Warning Flare|Alert Flare|SOS Flare))(?: Power Orb)? (\\d+)s".toRegex()
	private val lanternRegex = Regex("^(.*?(?:Lantern|Lamp|Campfire).*?)\\s+(?:(?:(\\d+)m\\s*)?(\\d+)s|(\\d+):(\\d{2}))$")

	@Test
	fun preCheckNeverRejectsAMatchingName() {
		val match = listOf("Radiant 12s", "Mana Flux Power Orb 30s", "Overflux 59s", "Plasmaflux Power Orb 1s", "SOS Flare 170s",
			"Alert Flare 3s", "Warning Flare 90s", "§aOverflux §e20s")
		for (n in match) if (deployRegex.find(n) != null) assertTrue(DeployableNames.mayBeDeployable(n), n)
		val lanterns = listOf("Mithril Lantern 1m 20s", "Glacite Lamp 80s", "Cozy Campfire 1:20")
		for (n in lanterns) { assertTrue(lanternRegex.matchEntire(n) != null, n); assertTrue(DeployableNames.mayBeLantern(n), n) }
		for (n in listOf("[Lv25] Zombie 100/100❤", "Bank", "CLICK", "Jerry")) {
			assertFalse(DeployableNames.mayBeDeployable(n)); assertFalse(DeployableNames.mayBeLantern(n))
		}
	}

	@Test
	fun nameTagScanBenchmark() {

		val names = (0 until 300).map { "§c[Lv${it}] §fSkeleton Master §a${it * 13}/${it * 20}❤" }
		var sink = 0
		val before = nsPerOp(200) { for (n in names) { if (deployRegex.find(n) != null) sink++; if (lanternRegex.matchEntire(n.trim()) != null) sink++ } }
		val after = nsPerOp(200) { for (n in names) {
			if (DeployableNames.mayBeDeployable(n) && deployRegex.find(n) != null) sink++
			if (DeployableNames.mayBeLantern(n) && lanternRegex.matchEntire(n.trim()) != null) sink++
		} }
		println("[perffix-1105] DeployableHud pattern work for 300 name tags: before %.1f us, after %.1f us (+ one shared stand scan instead of two, sink $sink)".format(before / 1e3, after / 1e3))
		assertTrue(after < before)
	}

	@Test
	fun backgroundAppenderKeepsOrder() {
		val f = Files.createTempFile("apex-perffix", ".log")
		val w = BackgroundAppender("test-writer")
		for (i in 0 until 200) w.submit { Files.writeString(f, "$i\n", java.nio.file.StandardOpenOption.APPEND) }
		w.drain()
		assertEquals((0 until 200).map { "$it" }, Files.readAllLines(f))
		Files.deleteIfExists(f)
	}

	private val classifier = BlockClassifier { s ->
		when (s) { SurfaceChunk.AIR -> BlockClass.AIR; WATER -> BlockClass.TRANSPARENT; else -> BlockClass.OPAQUE }
	}

	private class ArrayReader(val h: Int, val f: (Int, Int, Int) -> String) : ColumnReader {
		override val minY = 0
		override fun maxY(lx: Int, lz: Int) = h - 1
		override fun has(lx: Int, lz: Int) = true
		override fun state(lx: Int, y: Int, lz: Int) = f(lx, y, lz)
		override fun biome(lx: Int, y: Int, lz: Int) = "minecraft:ocean"
	}

	@Test
	fun surfaceExtractionBenchmark() {

		val land = ArrayReader(256) { _, y, _ -> if (y <= 64) "minecraft:stone" else SurfaceChunk.AIR }
		val ocean = ArrayReader(256) { lx, y, lz -> when { y <= 20 + ((lx * 7 + lz * 3) % 5) -> "minecraft:sand"; y <= 62 -> WATER; else -> SurfaceChunk.AIR } }
		var sink = 0
		val landNs = nsPerOp(50) { sink += SurfaceExtractor.extract(0, 0, land, classifier, 1L).storedBlocks() }
		val oceanNs = nsPerOp(50) { sink += SurfaceExtractor.extract(0, 0, ocean, classifier, 1L).storedBlocks() }
		println("[perffix-1105] far-terrain extraction per chunk (was on the main thread, 4/tick; now on the worker): land %.3f ms, deep water %.3f ms; 4 per tick = %.2f ms (sink $sink)"
			.format(landNs / 1e6, oceanNs / 1e6, 4 * oceanNs / 1e6))
		assertTrue(oceanNs > 0)
	}

	companion object { const val WATER = "minecraft:water[level=0]" }
}
