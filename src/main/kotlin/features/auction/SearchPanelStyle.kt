// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.auction

import dev.ashtonite365.apex.features.menus.style.Shapes
import dev.ashtonite365.apex.features.menus.style.StyleCanvas
import dev.ashtonite365.apex.features.menus.style.StylePalette
import dev.ashtonite365.apex.features.menus.style.ForgeMode
import dev.ashtonite365.apex.features.menus.style.StyleState
import net.minecraft.util.StringRepresentable

enum class SearchOverlayStyle(private val id: String) : StringRepresentable {
	SKYGLASS("skyglass"), FORGE("forge");
	override fun getSerializedName() = id
}

object SearchPanelStyle {

	fun paletteFor(state: StyleState): StylePalette? = if (!state.customMenus) null else StylePalette.of(state)

	fun panelPalette(overrideOn: Boolean, forced: SearchOverlayStyle, state: StyleState): StylePalette? = when {
		!overrideOn -> paletteFor(state)
		forced == SearchOverlayStyle.SKYGLASS -> StylePalette.SKYGLASS
		state.forgeMode == ForgeMode.LIGHT -> StylePalette.FORGE_LIGHT
		else -> StylePalette.FORGE_DARK
	}

	fun skipScreenBlur(p: StylePalette?, inWorld: Boolean) = inWorld && p?.blurWorld == true

	fun besideSign(width: Int, height: Int): Pair<Int, Int> {
		val w = signPanelWidth(width)
		val right = width / 2 + 64
		val left = if (right + w <= width - 4) right else maxOf(4, width / 2 - 64 - w)
		return left to 40
	}

	const val FROST_WHITE = 0x2EFFFFFF
	const val FROST_BORDER = 0x3DFFFFFF

	fun signPanelWidth(width: Int): Int {
		val side = width - (width / 2 + 64) - 4
		return side.coerceIn(120, SignSearchScreen.PANEL_WIDTH)
	}

	data class Row(val label: String, val icon: Boolean, val price: String?)

	fun inputFrame(c: StyleCanvas, p: StylePalette?, left: Int, top: Int, frosted: Boolean = false) {
		if (frosted) {
			val r = p?.cardRadius ?: 3
			c.frost(left + 2, top + 2, SignSearchScreen.PANEL_WIDTH - 4, 22, r)
			Shapes.roundFrame(c, left + 2, top + 2, SignSearchScreen.PANEL_WIDTH - 4, 22, r, FROST_WHITE, p?.border ?: FROST_BORDER, true)
			return
		}
		p ?: return
		if (p.blurWorld) c.frost(left + 2, top + 2, SignSearchScreen.PANEL_WIDTH - 4, 22, p.controlRadius)
		Shapes.roundFrame(c, left + 2, top + 2, SignSearchScreen.PANEL_WIDTH - 4, 22, p.controlRadius, p.well, p.borderHover, p.blurWorld)
	}

	fun draw(c: StyleCanvas, p: StylePalette?, left: Int, top: Int, title: String, hint: String?, rows: List<Row>, hovered: Int?,
		w: Int = SignSearchScreen.PANEL_WIDTH, visibleRows: Int = SignSearchScreen.VISIBLE_ROWS, listOffset: Int = 26, frosted: Boolean = false) {
		val rh = SignSearchScreen.ROW_HEIGHT
		val listTop = top + listOffset
		val listH = visibleRows * rh
		if (frosted) {
			val r = p?.cardRadius ?: 3
			c.frost(left, listTop, w, listH, r)
			Shapes.roundFrame(c, left, listTop, w, listH, r, FROST_WHITE, p?.border ?: FROST_BORDER, true)
		}
		else if (p == null) c.fill(left, listTop, left + w, listTop + listH, 0xC0101010.toInt())
		else {
			if (p.blurWorld) c.frost(left, listTop, w, listH, p.cardRadius)
			Shapes.roundFrame(c, left, listTop, w, listH, p.cardRadius, p.window, p.border, p.blurWorld)
		}
		val text = if (frosted) 0xFFFFFFFF.toInt() else p?.text ?: 0xFFFFFFFF.toInt()
		val dim = if (frosted) 0xFFD8D8D8.toInt() else p?.textDim ?: 0xFFA0A0A0.toInt()
		val shadow = frosted || (p?.textShadow ?: false)
		if (hint != null) c.text(hint, left + 6, listTop + 5, dim, shadow)
		for ((row, r) in rows.withIndex()) {
			val y = listTop + row * rh
			if (row == hovered) {
				if (p == null) c.fill(left, y, left + w, y + rh, 0x40FFFFFF)
				else Shapes.round(c, left + 1, y, w - 2, rh, p.controlRadius, p.buttonHover)
			}
			val textX = if (r.icon) { c.itemHint(left + 2, y + 1, 16, "item"); left + 22 }
			else { c.text("⟲", left + 6, y + 5, p?.textDim ?: 0xFF808080.toInt(), shadow); left + 18 }
			c.text(r.label, textX, y + 5, text, shadow)
			r.price?.let { c.text(it, left + w - 4 - c.textWidth(it), y + 5, p?.accent2 ?: 0xFFFFAA00.toInt(), shadow) }
		}
		c.text(title, left, top - 10, p?.accent ?: 0xFFFFFFFF.toInt(), shadow)
	}
}
