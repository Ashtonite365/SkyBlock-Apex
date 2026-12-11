package dev.ashtonite365.apex.test.features.menus.style

import dev.ashtonite365.apex.features.menus.style.Press
import dev.ashtonite365.apex.features.menus.style.RecordingCanvas
import dev.ashtonite365.apex.features.menus.style.StyleChoice
import dev.ashtonite365.apex.features.menus.style.StylePalette
import dev.ashtonite365.apex.features.menus.style.StyleState
import dev.ashtonite365.apex.features.menus.style.StyleWidgets
import dev.ashtonite365.apex.features.menus.style.Vanilla
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class ApexVanillaStyleTest {
	private val vanillaState = StyleChoice.apply(StyleState(), StyleChoice.HYPIXEL)

	@Test fun vanillaIsLiveAndNotTheRememberedStyle() {
		assertTrue(StylePalette.forApex(vanillaState).vanilla)
		assertFalse(StylePalette.forApex(vanillaState).blurWorld)
		assertEquals(0xFF404040.toInt(), StylePalette.forApex(vanillaState).text)
		assertEquals(StylePalette.SKYGLASS, StylePalette.forApex(StyleChoice.apply(vanillaState, StyleChoice.SKYGLASS)))
	}

	@Test fun vanillaWidgetsAreVanillaSprites() {
		val c = RecordingCanvas(); val p = StylePalette.VANILLA
		StyleWidgets.button(c, p, 0, 0, 60, 20, "Done", Press.NORMAL)
		StyleWidgets.button(c, p, 0, 0, 60, 20, "Done", Press.HOVER)
		StyleWidgets.toggle(c, p, 0, 0, 1.0)
		StyleWidgets.card(c, p, 0, 0, 100, 50)
		assertTrue(c.ops.any { it.endsWith(" widget/button") })
		assertTrue(c.ops.any { it.endsWith(" widget/button_highlighted") })
		assertTrue(c.ops.any { it.endsWith(" widget/checkbox_selected") })
		assertTrue(c.ops.none { it.startsWith("B ") })
	}

	@Test fun preview() {
		val c = RecordingCanvas(); val p = StylePalette.VANILLA
		val W = 360; val H = 240
		c.fill(0, 0, W, H, 0xFF5C8A4E.toInt()); c.fill(0, 0, W, 80, 0xFF8EC3EE.toInt()); c.fill(0, 0, W, H, 0xA0101010.toInt())
		Vanilla.panel(c, 20, 14, W - 40, H - 28)
		c.text("SkyBlock Apex", 30, 22, p.accent)
		Vanilla.well(c, 150, 19, 120, 16); c.text("Search…", 154, 23, p.textDim)
		var x = 28
		for ((i, t) in listOf("Timers", "GUI", "HUD", "Dungeons", "Sounds", "Misc").withIndex()) {
			val w = t.length * 6 + 12; StyleWidgets.button(c, p, x, 42, w, 16, t, if (i == 4) Press.ACTIVE else Press.NORMAL); x += w + 2
		}
		val rows = listOf("Mute vacuum sound" to true, "Mute banshee" to false, "Composter: no more noises" to true, "Mute phantoms" to false)
		for ((i, r) in rows.withIndex()) {
			val y = 68 + i * 22
			c.text(r.first, 32, y + 4, p.text); StyleWidgets.toggle(c, p, W - 80, y + 2, if (r.second) 1.0 else 0.0)
		}
		StyleWidgets.button(c, p, W - 110, H - 44, 80, 20, "Done", Press.HOVER)
		val img = BufferedImage(W * 2, H * 2, BufferedImage.TYPE_INT_ARGB); val g = img.createGraphics()
		g.font = java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.BOLD, 14)
		for (op in c.ops) {
			val t = op.split(" ")
			when (t[0]) {
				"F" -> { g.color = Color(java.lang.Long.parseLong(t[5], 16).toInt(), true); g.fillRect(t[1].toInt() * 2, t[2].toInt() * 2, (t[3].toInt() - t[1].toInt()) * 2, (t[4].toInt() - t[2].toInt()) * 2) }
				"T" -> { val s = t.drop(5).joinToString(" "); val px = t[1].toInt() * 2; val py = (t[2].toInt() + 7) * 2
					if (t[4] == "true") { g.color = Color(0xFF3F3F3F.toInt(), true); g.drawString(s, px + 2, py + 2) }
					g.color = Color(java.lang.Long.parseLong(t[3], 16).toInt(), true); g.drawString(s, px, py) }
				"S" -> {
					val sx = t[1].toInt() * 2; val sy = t[2].toInt() * 2; val sw = t[3].toInt() * 2; val sh = t[4].toInt() * 2
					val hl = t[5].endsWith("highlighted") || t[5].endsWith("selected")
					g.color = Color.BLACK; g.fillRect(sx, sy, sw, sh)
					g.color = if (t[5].startsWith("widget/checkbox")) Color(0x8B8B8B) else if (hl) Color(0x7E88BF) else Color(0x6F6F6F); g.fillRect(sx + 2, sy + 2, sw - 4, sh - 4)
					if (hl && !t[5].startsWith("widget/checkbox")) { g.color = Color.WHITE; g.drawRect(sx, sy, sw - 1, sh - 1) }
					g.color = Color(0xA0A0A0); g.fillRect(sx + 2, sy + 2, sw - 4, 2)
					if (t[5] == "widget/checkbox_selected") { g.color = Color.WHITE; g.drawString("✔", sx + 4, sy + sh - 6) }
				}
			}
		}
		g.dispose()
		val dir = File(System.getenv("APEX_VANILLA_PREVIEW_DIR") ?: "build/previews/apex-vanilla").apply { mkdirs() }
		ImageIO.write(img, "png", File(dir, "apex-vanilla.png"))
	}
}
