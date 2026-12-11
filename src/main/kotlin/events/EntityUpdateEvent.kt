// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.events

import com.mojang.datafixers.util.Pair
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.item.ItemStack
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.util.Client

sealed class EntityUpdateEvent : ApexEvent() {
	abstract val entity: Entity

	data class AttributeUpdate(override val entity: LivingEntity, val snapshots: List<ClientboundUpdateAttributesPacket.AttributeSnapshot>) :
		EntityUpdateEvent()

	data class TrackedDataUpdate(override val entity: Entity, val dataValues: List<SynchedEntityData.DataValue<*>>) :
		EntityUpdateEvent()

	data class EquipmentUpdate(override val entity: Entity, val changedSlots: List<Pair<EquipmentSlot, ItemStack>>) :
		EntityUpdateEvent()

	companion object Companion : ApexEventBus<EntityUpdateEvent>() {

		private val WORN = arrayOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.OFFHAND)
		private val MENU_SLOT = intArrayOf(8, 7, 6, 5, 45)

		@Subscribe
		fun onPlayerInventoryUpdate(event: PlayerInventoryUpdate) {
			if (!hasHandlers) return
			val player = Client.player ?: return
			var changed: ArrayList<Pair<EquipmentSlot, ItemStack>>? = null
			for (i in WORN.indices) {
				val stack = event.getOrNull(MENU_SLOT[i]) ?: continue
				(changed ?: ArrayList<Pair<EquipmentSlot, ItemStack>>(WORN.size).also { changed = it }).add(Pair.of(WORN[i], stack))
			}
			changed?.let { publish(EquipmentUpdate(player, it)) }
		}
	}
}
