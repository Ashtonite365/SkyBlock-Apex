/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.texengine

import net.minecraft.client.renderer.item.ItemModel
import net.minecraft.client.renderer.item.MissingItemModel
import net.minecraft.resources.Identifier

object ItemModelIndex : ItemModelCatalog {

	@Volatile
	private var drawable: Set<Identifier> = emptySet()

	@JvmStatic
	fun rebuild(bakedItemModels: Map<Identifier, ItemModel>) {
		val ids = HashSet<Identifier>(bakedItemModels.size * 2)
		for ((id, model) in bakedItemModels) {
			if (model !is MissingItemModel) ids.add(id)
		}
		drawable = ids
	}

	override fun hasItemModel_Apex(identifier: Identifier): Boolean = identifier in drawable
}
