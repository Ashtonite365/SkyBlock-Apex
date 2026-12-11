// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.menus.support

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import dev.ashtonite365.apex.util.mc.view
import dev.ashtonite365.apex.util.mc.loreAccordingToNbt
import dev.ashtonite365.apex.util.bareText
import dev.ashtonite365.apex.util.getLegacyFormatString

object MenuSlots {

	fun snapshot(screen: AbstractContainerScreen<*>): Pair<List<SlotText>, Map<Int, ItemStack>> {
		val texts = mutableListOf<SlotText>()
		val stacks = mutableMapOf<Int, ItemStack>()
		for (slot in screen.menu.slots) {
			if (slot.container is Inventory) continue
			val st = slot.item
			if (st.isEmpty) continue
			val lore = st.view().loreAccordingToNbt

			texts += SlotText(slot.index, st.hoverName.bareText, lore.map { it.bareText },
				st.hoverName.getLegacyFormatString(trimmed = true), lore.map { it.getLegacyFormatString(trimmed = true) })
			stacks[slot.index] = st
		}
		return texts to stacks
	}

	fun signature(screen: AbstractContainerScreen<*>): Int {
		var h = screen.menu.stateId * 31 + screen.menu.containerId
		for (slot in screen.menu.slots) if (slot.container !is Inventory) h = h * 31 + slot.item.hashCode() * 7 + slot.item.count
		return h
	}
}
