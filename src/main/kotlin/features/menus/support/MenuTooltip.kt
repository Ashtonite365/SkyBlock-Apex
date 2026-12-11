// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.menus.support

import dev.ashtonite365.apex.util.stripSectionCodes
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.world.item.ItemStack

object MenuTooltip {

	var itemLines: (ItemStack) -> List<Component> = { net.minecraft.client.gui.screens.Screen.getTooltipFromItem(dev.ashtonite365.apex.util.Client.game, it) }

	private fun key(s: String) = s.stripSectionCodes().trim().lowercase()

	fun extras(item: List<String>, apex: List<String>): List<String> {
		val seen = item.map(::key).filter { it.isNotEmpty() }.toHashSet()
		return apex.filter { val k = key(it); k.isNotEmpty() && seen.add(k) }
	}

	fun lines(stack: ItemStack?, apex: List<String>): List<Component> = raw(stack, apex).map(::dropRequires)

	private fun raw(stack: ItemStack?, apex: List<String>): List<Component> {
		if (stack == null || stack.isEmpty) return apex.map { Component.literal(it) }
		val item = runCatching { itemLines(stack) }.getOrNull() ?: return apex.map { Component.literal(it) }
		val extra = extras(item.map { it.string }, apex)
		return if (extra.isEmpty()) item else item + Component.literal("") + extra.map { Component.literal(it) }
	}

	fun dropRequires(line: Component): Component {
		val segs = mutableListOf<Pair<Style, String>>()
		line.visit({ style, text -> if (text.isNotEmpty()) segs += style to text; java.util.Optional.empty<Unit>() }, Style.EMPTY)
		val all = segs.joinToString("") { it.second }
		val mask = MenuText.requiresMask(all) ?: return line
		val out = Component.empty(); var at = 0
		for ((style, text) in segs) {
			val kept = buildString { text.forEachIndexed { i, c -> if (!mask[at + i]) append(c) } }
			at += text.length
			if (kept.isNotEmpty()) out.append(Component.literal(kept).setStyle(style))
		}
		return out
	}
}
