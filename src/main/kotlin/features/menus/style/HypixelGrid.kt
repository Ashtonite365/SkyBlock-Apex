// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.menus.style

object HypixelGrid {
	const val COLS = 9; const val ROWS = 6
	const val W = 176; const val H = 222
	const val TEX_CHEST_H = ROWS * 18 + 17
	const val FILLER = "black_stained_glass_pane"

	const val DIVIDER = "gray_stained_glass_pane"
	const val PREV = 45; const val BACK = 48; const val CLOSE = 49; const val NEXT = 53

	val CONTENT: List<Int> = (1..4).flatMap { r -> (1..7).map { c -> r * COLS + c } }

	fun slotPos(left: Int, top: Int, slot: Int) = (left + 8 + (slot % COLS) * 18) to (top + 18 + (slot / COLS) * 18)

	fun slotAt(left: Int, top: Int, mx: Double, my: Double): Int {
		val cx = mx - left - 7; val cy = my - top - 17
		if (cx < 0 || cy < 0) return -1
		val c = (cx / 18).toInt(); val r = (cy / 18).toInt()
		return if (c in 0 until COLS && r in 0 until ROWS) r * COLS + c else -1
	}

	data class Icon(val item: String, val name: String, val lore: List<String>, val action: String?, val glint: Boolean = false)

	fun tooltip(i: Icon): List<String> = buildList {
		add(i.name); addAll(i.lore.map { "§7$it" })
		if (i.action != null) { if (i.lore.isNotEmpty()) add(""); add("§e${i.action}") }
	}

	fun layout(items: List<Icon>, page: Int, inSection: Boolean, title: String, backTo: String = "SkyBlock Apex"): Array<Icon?> {
		val pages = maxOf(1, (items.size + CONTENT.size - 1) / CONTENT.size)
		val p = page.coerceIn(0, pages - 1)
		val out = arrayOfNulls<Icon>(ROWS * COLS)
		for (s in out.indices) if (s !in CONTENT) out[s] = Icon(FILLER, " ", emptyList(), null)
		items.drop(p * CONTENT.size).take(CONTENT.size).forEachIndexed { i, it -> out[CONTENT[i]] = it }
		for (s in CONTENT) if (out[s] == null) out[s] = null
		out[4] = Icon("nether_star", "§a$title", listOf("SkyBlock Apex settings."), null)
		out[CLOSE] = Icon("barrier", "§cClose", emptyList(), null)
		if (inSection) out[BACK] = Icon("arrow", "§aGo Back", listOf("To $backTo"), null)
		if (p > 0) out[PREV] = Icon("arrow", "§aPrevious Page", listOf("Page $p"), null)
		if (p < pages - 1) out[NEXT] = Icon("arrow", "§aNext Page", listOf("Page ${p + 2}"), null)
		return out
	}

	fun pages(n: Int) = maxOf(1, (n + CONTENT.size - 1) / CONTENT.size)

	fun sectionItem(id: String?): String = when (id) {
		null -> "amethyst_shard"; "timers" -> "clock"; "gui" -> "painting"; "hud" -> "item_frame"; "waypoints" -> "compass"
		"dungeons" -> "wither_skeleton_skull"; "secrets" -> "chest"; "mining" -> "diamond_pickaxe"; "farming" -> "wheat"
		"fishing" -> "fishing_rod"; "custom_menus" -> "ender_chest"; "experimentation" -> "enchanting_table"
		"sounds" -> "note_block"; "misc" -> "comparator"; else -> "book"
	}

	fun settingItem(toggle: Boolean, on: Boolean) = if (!toggle) "paper" else if (on) "lime_dye" else "gray_dye"

	fun toggleIcon(name: String, lore: List<String>, on: Boolean): Icon =
		Icon(settingItem(true, on), name, lore + listOf("", if (on) "§aEnabled" else "§cDisabled"), "Click to toggle!", glint = on)

	val DIVIDER_ICON = Icon(DIVIDER, " ", emptyList(), null)
	fun isPane(i: Icon?) = i != null && (i.item == FILLER || i.item == DIVIDER)

	fun pack(groups: List<List<Icon>>): List<Icon> = pack(groups, DIVIDER_ICON)

	fun <T> pack(groups: List<List<T>>, divider: T, cols: Int = 7): List<T> {
		val out = mutableListOf<T>()
		for (g in groups.filter { it.isNotEmpty() }) {
			if (out.isNotEmpty() && out.size % cols != 0) repeat(cols - out.size % cols) { out += divider }
			out += g
		}
		return out
	}
}

class HypixelNav<L : Any> {
	private val stack = ArrayDeque<L>()

	private val pages = ArrayDeque<Int>()
	var page = 0; private set
	val level: L? get() = stack.lastOrNull()
	val depth get() = stack.size
	val atRoot get() = stack.isEmpty()
	fun open(l: L) { stack.addLast(l); pages.addLast(page); page = 0 }

	fun back(): Boolean { if (stack.isEmpty()) return false; stack.removeLast(); page = pages.removeLast(); return true }
	fun reset() { stack.clear(); pages.clear(); page = 0 }
	fun setPage(p: Int) { page = maxOf(0, p) }

	val parent: L? get() = if (stack.size >= 2) stack[stack.size - 2] else null
}
