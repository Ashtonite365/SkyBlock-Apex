// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.gui.config.storage

import kotlinx.serialization.json.JsonObject
import dev.ashtonite365.apex.util.Faults
import dev.ashtonite365.apex.util.data.IDataHolder

object ConfigHolderLoading {

	fun <T> loadHolders(holders: List<IDataHolder<*>>, configData: JsonObject, key: T?, storageClass: ConfigStorageClass) {
		for (i in holders.indices) {
			val any = holders[i]
			if (any.storageClass != storageClass) continue
			@Suppress("UNCHECKED_CAST")
			val holder = any as IDataHolder<T>
			val problem = attempt { if (key == null) holder.explicitDefaultLoad() else holder.loadFrom(key, configData) } ?: continue
			Faults.logFault("Could not load config $holder ($storageClass); the other configs still load", problem)
			if (holder.isLoaded) continue
			attempt { holder.explicitDefaultLoad() }?.let { Faults.logFault("Could not load defaults for config $holder ($storageClass)", it) }
		}
	}

	fun afterAllLoaded(holders: List<IDataHolder<*>>) {
		for (i in holders.indices) {
			val holder = holders[i]
			attempt { holder.afterAllLoaded() }?.let { Faults.logFault("Config $holder failed after loading", it) }
		}
	}

	private inline fun attempt(action: () -> Unit): Exception? = try { action(); null } catch (e: Exception) { e }
}
