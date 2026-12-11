// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.auction

import dev.ashtonite365.apex.features.auction.SignSuggestionList
import dev.ashtonite365.apex.features.auction.SearchOverlayStyle
import dev.ashtonite365.apex.features.auction.AuctionTools
import dev.ashtonite365.apex.features.auction.SearchPanelStyle
import dev.ashtonite365.apex.features.auction.SignSearchScreen
import dev.ashtonite365.apex.features.menus.style.ForgeMode
import dev.ashtonite365.apex.features.menus.style.RecordingCanvas
import dev.ashtonite365.apex.features.menus.style.Style
import dev.ashtonite365.apex.features.menus.style.StylePalette
import dev.ashtonite365.apex.features.menus.style.StyleState
import dev.ashtonite365.apex.test.testutil.RepoFile
import dev.ashtonite365.apex.util.ItemId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class SearchMenuTest {
	private fun w(q: String) = q.split(' ')

	@Test fun enchantedBooksMatchByNameAndLevel() {
		val m = SignSearchScreen::matchesEntry
		assertTrue(m("SHARPNESS;5", "Sharpness V", w("sharpness")))
		assertTrue(m("SHARPNESS;5", "Sharpness V", w("sharpness 5")))
		assertTrue(m("SHARPNESS;5", "Sharpness V", w("sharpness v")))
		assertFalse(m("SHARPNESS;6", "Sharpness VI", w("sharpness 5")))
		assertFalse(m("SHARPNESS;4", "Sharpness IV", w("sharpness v")))
		assertTrue(m("ULTIMATE_WISE;5", "Ultimate Wise V", w("ultimate wise")))
		assertTrue(m("ULTIMATE_WISE;5", "Ultimate Wise V", w("wise")))
		assertTrue(m("ULTIMATE_WISE;1", "Ultimate Wise I", w("ultimate wise 1")))
		assertFalse(m("SHARPNESS;5", "Sharpness V", w("wise")))
		assertTrue(m("ENCHANTED_WHEAT", "Enchanted Wheat", w("wheat")))
		assertEquals(4, SignSearchScreen.romanValue("iv")); assertNull(SignSearchScreen.romanValue("iiii")); assertNull(SignSearchScreen.romanValue("wise"))
	}

	@Test fun vanillaSearchSignTypesInsteadOfFiringKeyBindings() {

		val src = java.io.File(System.getProperty("apex.projectDir")!!).resolve("src/main/kotlin/util/InventoryKeyClose.kt").readText()
		val body = src.substringAfter("fun textInputFocused(screen: Screen): Boolean {").substringBefore("\n\t}")
		assertTrue(body.contains("isSignEditor(screen)"), body)
		assertTrue(src.contains("screen is net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen"))
	}

	@Test fun signSuggestionsAndOverride() {
		assertEquals("ench diamond", SignSuggestionList.queryOf(listOf(" ench", "diamond ", "^^^^^^^^^^^^^^^", "Enter query")))
		assertEquals(listOf("Ultimate Wise V", "", "^^^^^^^^^^^^^^^", "Enter query"),
			SignSuggestionList.linesFor("Ultimate Wise V", listOf("ult", "", "^^^^^^^^^^^^^^^", "Enter query")))
		val (l, _) = SearchPanelStyle.besideSign(960, 540)
		assertTrue(l >= 480 + 64)
		val st = dev.ashtonite365.apex.features.menus.style.MenuStyle.state
		assertEquals(dev.ashtonite365.apex.features.menus.style.StylePalette.SKYGLASS, SearchPanelStyle.panelPalette(true, SearchOverlayStyle.SKYGLASS, st))
		assertTrue(SearchPanelStyle.panelPalette(true, SearchOverlayStyle.FORGE, st)?.blurWorld != true)
		assertEquals(SearchPanelStyle.paletteFor(st), SearchPanelStyle.panelPalette(false, SearchOverlayStyle.FORGE, st))
		assertTrue(SearchPanelStyle.skipScreenBlur(dev.ashtonite365.apex.features.menus.style.StylePalette.SKYGLASS, true))
		assertFalse(SearchPanelStyle.skipScreenBlur(dev.ashtonite365.apex.features.menus.style.StylePalette.SKYGLASS, false))
		assertTrue(java.io.File(System.getProperty("apex.projectDir")!!).resolve("src/main/kotlin/features/auction/AuctionTools.kt").readText().contains("toggle(\"override-search-overlay\") { false }"))
	}

	@Test fun spacesInTheQuery() {
		val p = SignSearchScreen::searchPhrase
		assertEquals("sharpness", p(" sharpness"))
		assertEquals("ultimate wise", p("ultimate  wise"))
		assertEquals("wise", p("wise "))
		assertEquals("wise", p(" wise"))
		fun finds(q: String, id: String, name: String): Boolean {
			val ph = p(q)
			return SignSearchScreen.matchesEntry(id, name.lowercase(), dev.ashtonite365.apex.features.auction.SearchMatcher.words(ph)) &&
				SignSearchScreen.matchesPhrase(id, name.lowercase(), ph)
		}
		for (q in listOf("ultimate  wise", "wise ", " wise", "wise", "ultimate wise", "ultimate wise 5"))
			assertTrue(finds(q, "ULTIMATE_WISE;5", "Ultimate Wise V"), q)
		assertTrue(finds(" sharpness", "SHARPNESS;5", "Sharpness V"))
		assertTrue(finds("ultimate  wise", "ULTIMATE_WISE;5", "Ultimate  Wise V"))

	}

	@Test fun booksAreLabelledAndNoLongerCollapse() {
		assertEquals("Ultimate Wise V", SignSearchScreen.searchLabel("ULTIMATE_WISE;5", "§fEnchanted Book", listOf()))
		assertEquals("Sharpness V", SignSearchScreen.searchLabel("SHARPNESS;5", "Enchanted Book", listOf()))
		assertEquals("Enchanted Wheat", SignSearchScreen.searchLabel("ENCHANTED_WHEAT", "Enchanted Wheat", listOf()))
		val items = listOf("SHARPNESS;5", "SHARPNESS;6", "ULTIMATE_WISE;5").map { ItemId(it) to SignSearchScreen.searchLabel(it, "Enchanted Book", listOf()) }
		val any = { _: ItemId, _: String -> SignSearchScreen.Quote(null, 1.0) }
		assertEquals(listOf("Sharpness V", "Sharpness VI"), SignSearchScreen.rank("sharpness", items, any).map { it.label })
		assertEquals(listOf("Ultimate Wise V"), SignSearchScreen.rank("ultimate wise", items, any).map { it.label })
		assertEquals(listOf("Ultimate Wise V"), SignSearchScreen.rank("wise", items, any).map { it.label })
		assertEquals(listOf("Sharpness V"), SignSearchScreen.rank("sharpness v", items, any).map { it.label })
	}

	@Test fun followsTheMainMenuStyleLive() {
		val sky = StyleState(style = Style.SKYGLASS)
		val dark = StyleState(style = Style.FORGE, forgeMode = ForgeMode.DARK)
		val light = StyleState(style = Style.FORGE, forgeMode = ForgeMode.LIGHT)
		assertSame(StylePalette.SKYGLASS, SearchPanelStyle.paletteFor(sky))
		assertSame(StylePalette.FORGE_DARK, SearchPanelStyle.paletteFor(dark))
		assertSame(StylePalette.FORGE_LIGHT, SearchPanelStyle.paletteFor(light))
		assertNull(SearchPanelStyle.paletteFor(sky.copy(customMenus = false)))

		assertNotEquals(scene(SearchPanelStyle.paletteFor(sky)).ops, scene(SearchPanelStyle.paletteFor(dark)).ops)
		assertNotEquals(scene(SearchPanelStyle.paletteFor(dark)).ops, scene(SearchPanelStyle.paletteFor(light)).ops)

		val src = RepoFile("src/main/kotlin/features/auction/SignSearchScreen.kt").readText()
		val render = src.substringAfter("override fun extractRenderState(")
		assertTrue(render.contains("currentPalette()") && src.contains("AuctionTools.TConfig.overrideStyle, MenuStyle.state)"))
		assertFalse(RepoFile("src/main/kotlin/features/auction/AuctionTools.kt").readText().contains("search-menu-style"))
	}

	@Test fun vanillaKeepsTheOriginalColours() {
		val ops = scene(null).ops
		assertTrue(ops.any { it.startsWith("F ") && it.endsWith(" c0101010") })
		assertTrue(ops.any { it.startsWith("T ") && it.contains(" ffffaa00 ") })
	}

	private var W = 320; private var H = 260

	private fun scene(p: StylePalette?, frosted: Boolean = false): RecordingCanvas {
		val c = RecordingCanvas(); world(c)
		val left = (W - SignSearchScreen.PANEL_WIDTH) / 2; val top = H / 2 - (SignSearchScreen.VISIBLE_ROWS * SignSearchScreen.ROW_HEIGHT + 30) / 2
		SearchPanelStyle.inputFrame(c, p, left, top, frosted)
		if (frosted) {
			c.text("wise", left + 8, top + 9, 0xFFFFFFFF.toInt())
			SearchPanelStyle.draw(c, p, left, top, "Bazaar", null, oldRows, 1, frosted = true)
			return c
		}

		c.fill(left + 4, top + 4, left + SignSearchScreen.PANEL_WIDTH - 4, top + 22, 0xFFA0A0A0.toInt())
		c.fill(left + 5, top + 5, left + SignSearchScreen.PANEL_WIDTH - 5, top + 21, 0xFF000000.toInt())
		c.text("wise", left + 8, top + 9, 0xFFE0E0E0.toInt())
		val rows = listOf(
			SearchPanelStyle.Row("Ultimate Wise V", true, "1.2M"), SearchPanelStyle.Row("Ultimate Wise IV", true, "640k"),
			SearchPanelStyle.Row("Ultimate Wise I", true, "52k"), SearchPanelStyle.Row("Wise Dragon Helmet", true, null),
			SearchPanelStyle.Row("sharpness", false, null),
		)
		SearchPanelStyle.draw(c, p, left, top, "Bazaar", null, rows, 1)
		return c
	}

	private val oldRows = listOf(
		SearchPanelStyle.Row("Ultimate Wise V", true, "1.2M"), SearchPanelStyle.Row("Ultimate Wise IV", true, "640k"),
		SearchPanelStyle.Row("Ultimate Wise I", true, "52k"), SearchPanelStyle.Row("Wise Dragon Helmet", true, null),
		SearchPanelStyle.Row("sharpness", false, null),
	)

	@Test fun previews() {
		val dir = File(System.getenv("APEX_SEARCH_PREVIEW_DIR") ?: "build/previews/bz-search").apply { mkdirs() }
		for ((name, p) in listOf("skyglass" to StylePalette.SKYGLASS, "forge-dark" to StylePalette.FORGE_DARK, "forge-light" to StylePalette.FORGE_LIGHT, "vanilla" to null))
			ImageIO.write(raster(scene(p).ops), "png", File(dir, "search-$name.png"))

		ImageIO.write(raster(signScene(StylePalette.SKYGLASS).ops), "png", File(dir, "search-sign-default.png"))
		W = 512; H = 288
		try {
			for ((name, p) in listOf("skyglass" to StylePalette.SKYGLASS, "forge-dark" to StylePalette.FORGE_DARK, "vanilla" to null))
				ImageIO.write(raster(signScene(p).ops), "png", File(dir, "sign-search-frosted-$name.png"))

			for ((name, p) in listOf("skyglass" to StylePalette.SKYGLASS, "forge-dark" to StylePalette.FORGE_DARK, "vanilla" to null))
				ImageIO.write(raster(scene(p, frosted = true).ops), "png", File(dir, "sign-search-oldstyle-$name.png"))
		} finally { W = 320; H = 260 }

		ImageIO.write(raster(scene(SearchPanelStyle.panelPalette(true, SearchOverlayStyle.SKYGLASS, dev.ashtonite365.apex.features.menus.style.MenuStyle.state)).ops), "png", File(dir, "search-override-skyglass.png"))
		ImageIO.write(raster(scene(StylePalette.FORGE_DARK).ops), "png", File(dir, "search-override-forge.png"))
	}

	@Test fun signSearchPanelIsFrostedLikeTheOverlay() {
		for (p in listOf(StylePalette.SKYGLASS, StylePalette.FORGE_DARK, null)) {
			val ops = signScene(p).ops
			assertTrue(ops.count { it.startsWith("B ") } == 1, "one frost, only behind the panel: $ops")
			assertEquals(SignSearchScreen.PANEL_WIDTH, SignSuggestionList.WIDTH)
			assertEquals(SignSearchScreen.VISIBLE_ROWS, SignSuggestionList.ROWS)
		}
		for (w in listOf(512, 640, 960)) {
			val (l, _) = SearchPanelStyle.besideSign(w, 288)
			assertTrue(l >= w / 2 + 64 && l + SearchPanelStyle.signPanelWidth(w) <= w - 4, "w=$w l=$l")
		}
		assertEquals(SignSearchScreen.PANEL_WIDTH, SearchPanelStyle.signPanelWidth(960))
	}

	@Test fun oldStyleSignSearchFrostsTextBoxAndList() {
		for (p in listOf(StylePalette.SKYGLASS, StylePalette.FORGE_DARK, null)) {
			val ops = scene(p, frosted = true).ops
			assertEquals(2, ops.count { it.startsWith("B ") }, "frost behind the text box and the list only: $ops")
		}
	}

	@Test fun worldStaysSharpOnlyPanelsFrost() {
		val ops = scene(StylePalette.SKYGLASS).ops
		assertTrue(ops.count { it.startsWith("B ") } >= 2)
		assertTrue(SearchPanelStyle.skipScreenBlur(StylePalette.SKYGLASS, true))
	}

	private fun world(c: RecordingCanvas) {
		for (y in 0 until H step 12) c.fill(0, y, W, y + 12, if ((y / 12) % 2 == 0) 0xFF5C8A4E.toInt() else 0xFF6E9A5A.toInt())
		c.fill(0, 0, W, 70, 0xFF8EC3EE.toInt())
		for (x in 0 until W step 24) c.fill(x, 70, x + 10, 90, 0xFF3B2A1A.toInt())
	}

	private fun signScene(p: StylePalette?): RecordingCanvas {
		val c = RecordingCanvas(); world(c)
		val sx = W / 2 - 60
		c.fill(sx, 40, sx + 120, 100, 0xFFB08850.toInt()); c.fill(sx + 56, 100, sx + 64, 150, 0xFF6B4F2A.toInt())
		c.text("wise", sx + 46, 44, 0xFF000000.toInt()); c.text("^^^^^^^^^^^^^^^", sx + 22, 54, 0xFF000000.toInt())
		val (lx, ly) = SearchPanelStyle.besideSign(W, H)
		val rows = listOf(SearchPanelStyle.Row("Ultimate Wise V", true, "1.2M"), SearchPanelStyle.Row("Ultimate Wise IV", true, "640k"),
			SearchPanelStyle.Row("Wise Dragon Helmet", true, null))
		SearchPanelStyle.draw(c, p, lx, ly, "", null, rows, 0, SearchPanelStyle.signPanelWidth(W), SignSuggestionList.ROWS, 0, frosted = true)
		return c
	}

	private fun raster(ops: List<String>): BufferedImage {
		val k = 2
		val img = BufferedImage(W * k, H * k, BufferedImage.TYPE_INT_ARGB)
		val g = img.createGraphics()
		for (op in ops) {
			val t = op.split(" ")
			if (t[0] == "B") {
				val x = t[1].toInt() * k; val y = t[2].toInt() * k; val w = t[3].toInt() * k; val h = t[4].toInt() * k
				val n = 9; val kern = java.awt.image.Kernel(n, n, FloatArray(n * n) { 1f / (n * n) })
				val blurred = java.awt.image.ConvolveOp(kern, java.awt.image.ConvolveOp.EDGE_NO_OP, null).filter(img, null)
				val cx = x.coerceIn(0, W * k); val cy = y.coerceIn(0, H * k)
				val cw = (w).coerceAtMost(W * k - cx); val ch = h.coerceAtMost(H * k - cy)
				if (cw > 0 && ch > 0) {
					g.drawImage(blurred.getSubimage(cx, cy, cw, ch), cx, cy, null)
					g.color = Color(0x40FFFFFF, true); g.fillRect(cx, cy, cw, ch)
				}
			} else paint(g, listOf(op), k)
		}
		g.dispose(); return img
	}

	private fun paint(g: java.awt.Graphics2D, ops: List<String>, k: Int) {
		g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 8 * k)
		g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
		for (op in ops) {
			val t = op.split(" ")
			when (t[0]) {
				"F" -> { g.color = Color(java.lang.Long.parseLong(t[5], 16).toInt(), true); g.fillRect(t[1].toInt() * k, t[2].toInt() * k, (t[3].toInt() - t[1].toInt()) * k, (t[4].toInt() - t[2].toInt()) * k) }
				"T" -> {
					val x = t[1].toInt() * k; val y = (t[2].toInt() + 7) * k; val s = t.drop(5).joinToString(" ")
					if (t[4] == "true") { g.color = Color(0x80000000.toInt(), true); g.drawString(s, x + k, y + k) }
					g.color = Color(java.lang.Long.parseLong(t[3], 16).toInt(), true); g.drawString(s, x, y)
				}
				"I" -> { g.color = Color(0xB0C08040.toInt(), true); val n = t[3].toInt(); g.fillRect((t[1].toInt() + n / 6) * k, (t[2].toInt() + n / 6) * k, n * 2 / 3 * k, n * 2 / 3 * k) }
			}
		}
	}
}
