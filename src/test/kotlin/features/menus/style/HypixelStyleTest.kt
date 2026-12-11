// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.menus.style

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.features.menus.VanillaStyleDropdown
import dev.ashtonite365.apex.features.menus.style.*

class HypixelStyleTest {
	private fun lum(c: Int) = ((c shr 16 and 255) * 299 + (c shr 8 and 255) * 587 + (c and 255) * 114) / 1000

	private fun over(top: Int, under: Int): Int { val a = (top ushr 24) / 255.0
		fun ch(sh: Int) = ((top shr sh and 255) * a + (under shr sh and 255) * (1 - a)).toInt()
		return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0) }
	private fun stateOf(ch: StyleChoice) = if (ch.style == null) StyleState(customMenus = false) else StyleState(style = ch.style!!)

	@Test fun gridLayout() {
		assertEquals(28, HypixelGrid.CONTENT.size)
		assertTrue(HypixelGrid.CONTENT.all { it / 9 in 1..4 && it % 9 in 1..7 })
		val icons = (1..30).map { HypixelGrid.Icon("paper", "§aX$it", listOf("d"), "Click to toggle!") }
		val p0 = HypixelGrid.layout(icons, 0, true, "T")
		assertEquals("black_stained_glass_pane", p0[0]!!.item)
		assertEquals("barrier", p0[HypixelGrid.CLOSE]!!.item)
		assertEquals("arrow", p0[HypixelGrid.BACK]!!.item); assertEquals("§aNext Page", p0[HypixelGrid.NEXT]!!.name)
		assertNotEquals("§aPrevious Page", p0[HypixelGrid.PREV]!!.name)
		val p1 = HypixelGrid.layout(icons, 1, false, "T")
		assertEquals("§aPrevious Page", p1[HypixelGrid.PREV]!!.name); assertEquals("§aX29", p1[10]!!.name)
		assertNull(p1[12]); assertEquals("black_stained_glass_pane", p1[HypixelGrid.BACK]!!.item)
		assertEquals(listOf("§aX1", "§7d", "", "§eClick to toggle!"), HypixelGrid.tooltip(icons[0]))
		assertEquals(10 to 20, HypixelGrid.slotPos(2, 2, 0)); assertEquals(HypixelGrid.NEXT, HypixelGrid.slotAt(0, 0, 8 + 8 * 18 + 3.0, 18 + 5 * 18 + 3.0))
		assertEquals("lime_dye", HypixelGrid.settingItem(true, true)); assertEquals("gray_dye", HypixelGrid.settingItem(true, false))

		assertEquals(StyleChoice.HYPIXEL, StyleChoice.of(StyleState(customMenus = false)))
	}

	@Test fun dropdownVisibleInEveryStyle() {
		for (ch in StyleChoice.entries) {
			val s = stateOf(ch); val p = StylePalette.of(s)

			val bar = StyleBar(); val g = StyleBar.geometry(400, 5, s, 300); val c = RecordingCanvas()
			bar.drawButton(c, p, s, g, 0, 0, false)
			val t = c.ops.first { it.startsWith("T ") && it.endsWith(ch.label) }.split(" ")
			val col = t[3].toLong(16).toInt()
			if (p.vanilla) { assertTrue(c.ops.any { it.startsWith("S ") && it.contains("widget/button") }, "$ch sprite"); assertEquals("true", t[4]) }
			else { val look = StyleWidgets.buttonLook(p, StyleWidgets.press(false, false, false)); assertTrue(kotlin.math.abs(lum(col) - lum(over(look.fill, over(p.window, 0xFF000000.toInt())))) > 60, "$ch bar contrast") }
			assertTrue(col ushr 24 != 0, "$ch opaque text")

			val h = RecordingCanvas(); VanillaStyleDropdown.paintHead(h, VanillaStyleDropdown.paletteFor(s), ch.label, 0, 0, 80, 14, false, false)
			assertTrue(h.ops.any { it.startsWith("T ") && it.endsWith(ch.label) }, "$ch head text")
			assertTrue(h.ops.any { it.startsWith("F ") || it.startsWith("S ") }, "$ch head bg")
			val l = RecordingCanvas(); VanillaStyleDropdown.paintList(l, VanillaStyleDropdown.listRect(0, 0, 300, 200), s, 0, 0)
			StyleChoice.entries.forEach { e -> assertTrue(l.ops.any { it.startsWith("T ") && it.endsWith(" ${e.label}") }, "$ch list ${e.label}") }
		}
	}
}

class HypixelPreviewTest {
	private fun tex(path: String): java.awt.image.BufferedImage? =
		HypixelPreviewTest::class.java.getResourceAsStream("/assets/minecraft/textures/$path.png")?.use { javax.imageio.ImageIO.read(it) }
	private fun itemTex(id: String) = tex("item/$id") ?: when (id) {
		"black_stained_glass_pane" -> tex("block/black_stained_glass"); "note_block" -> tex("block/note_block"); "chest", "ender_chest" -> tex("item/${id}") ?: tex("block/oak_planks")
		"comparator" -> tex("item/comparator"); "enchanting_table" -> tex("block/enchanting_table_top"); "wither_skeleton_skull" -> tex("item/wither_skeleton_skull") ?: tex("block/soul_sand")
		else -> tex("block/$id") }

	@Test fun preview() {
		val S = 3; val L = 70; val T = 20; val W = 176 + 260; val H = 222 + 40
		val img = java.awt.image.BufferedImage(W * S, H * S, java.awt.image.BufferedImage.TYPE_INT_ARGB); val g = img.createGraphics()
		g.color = java.awt.Color(0x202028); g.fillRect(0, 0, W * S, H * S)
		val chest = tex("gui/container/generic_54")
		if (chest != null) {
			g.drawImage(chest, L * S, T * S, (L + 176) * S, (T + HypixelGrid.TEX_CHEST_H) * S, 0, 0, 176, HypixelGrid.TEX_CHEST_H, null)
			g.drawImage(chest, L * S, (T + HypixelGrid.TEX_CHEST_H) * S, (L + 176) * S, (T + HypixelGrid.TEX_CHEST_H + 7) * S, 0, 215, 176, 222, null)
		} else { g.color = java.awt.Color(0xC6C6C6); g.fillRect(L * S, T * S, 176 * S, 132 * S) }
		g.font = java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.BOLD, 8 * S - 4)
		g.color = java.awt.Color(0x404040); g.drawString("Sounds", (L + 8) * S, (T + 13) * S)
		val items = listOf(true to "Mute vacuum sound", false to "Mute banshee", true to "Composter: no more noises", false to "Mute phantoms", true to "Mute Diana sounds")
			.map { (on, n) -> HypixelGrid.Icon(HypixelGrid.settingItem(true, on), "§a$n", listOf("Silences this sound.", "", if (on) "§aEnabled" else "§cDisabled"), "Click to toggle!") } +
			HypixelGrid.Icon("paper", "§aMuted Sounds", listOf("Sound ids to mute."), "Click to edit!")
		val slots = HypixelGrid.layout(items, 0, true, "Sounds")
		slots.forEachIndexed { i, ic -> if (ic != null) { val (x, y) = HypixelGrid.slotPos(L, T, i); val t = itemTex(ic.item)
			if (t != null) g.drawImage(t, x * S, y * S, (x + 16) * S, (y + 16) * S, 0, 0, 16, 16, null)
			else { g.color = java.awt.Color(0x8060A0); g.fillRect(x * S + 3, y * S + 3, 10 * S, 10 * S) } } }

		val (hx, hy) = HypixelGrid.slotPos(L, T, 10)
		g.color = java.awt.Color(255, 255, 255, 128); g.fillRect(hx * S, hy * S, 16 * S, 16 * S)
		val lines = HypixelGrid.tooltip(items[0]); val tx = hx + 20; val ty = hy - 10; val tw = 150; val th = lines.size * 10 + 6
		g.color = java.awt.Color(0xF0100010.toInt(), true); g.fillRect(tx * S, ty * S, tw * S, th * S)
		g.color = java.awt.Color(0x5000FF); g.drawRect(tx * S + 2, ty * S + 2, tw * S - 5, th * S - 5)
		val mc = mapOf('a' to 0x55FF55, '7' to 0xAAAAAA, 'e' to 0xFFFF55, 'c' to 0xFF5555, 'f' to 0xFFFFFF)
		lines.forEachIndexed { i, s -> var col = 0xFFFFFF; var txt = s
			while (txt.length >= 2 && txt[0] == '§') { col = mc[txt[1]] ?: col; txt = txt.substring(2) }
			if (txt.startsWith("§")) txt = txt.substring(2)
			g.color = java.awt.Color(col); g.drawString(txt.replace(Regex("§."), ""), (tx + 4) * S, (ty + 11 + i * 10) * S) }
		g.dispose()
		val dir = java.io.File(System.getenv("APEX_HYPIXEL_PREVIEW_DIR") ?: "build/previews/apex-hypixel").apply { mkdirs() }
		javax.imageio.ImageIO.write(img, "png", java.io.File(dir, "apex-hypixel-sounds.png"))
	}
}
