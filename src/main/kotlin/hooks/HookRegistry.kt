// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.hooks

object HookRegistry {
	const val HUD = 0
	const val HOTBAR_ITEM = 1
	const val ITEM_BAR = 2
	const val ENTITY_TINT = 3
	const val WORLD_KEYBOARD = 4
	const val COUNT = 5

	val names = listOf("hud", "hotbar-item", "item-bar", "entity-tint", "world-keyboard")

	@JvmField @Volatile var hud = false
	@JvmField @Volatile var hotbarItem = false
	@JvmField @Volatile var itemBar = false
	@JvmField @Volatile var entityTint = false
	@JvmField @Volatile var worldKeyboard = false

	private val holds = Array(COUNT) { HashMap<String, Int>() }

	private val byEvent = mapOf(
		"HudRenderEvent" to HUD,
		"HotbarItemRenderEvent" to HOTBAR_ITEM,
		"DurabilityBarEvent" to ITEM_BAR,
		"EntityRenderTintEvent" to ENTITY_TINT,
		"WorldKeyboardEvent" to WORLD_KEYBOARD,
	)

	fun hookForEvent(eventClass: Class<*>): Int = byEvent[eventClass.simpleName] ?: -1

	@Synchronized
	fun acquire(hookId: Int, moduleId: String) {
		if (hookId !in 0 until COUNT) return
		holds[hookId].merge(moduleId, 1, Int::plus)
		set(hookId, true)
	}

	@Synchronized
	fun release(hookId: Int, moduleId: String) {
		if (hookId !in 0 until COUNT) return
		val m = holds[hookId]
		val left = (m[moduleId] ?: return) - 1
		if (left <= 0) m.remove(moduleId) else m[moduleId] = left
		if (m.isEmpty()) set(hookId, false)
	}

	fun isActive(hookId: Int): Boolean = when (hookId) {
		HUD -> hud; HOTBAR_ITEM -> hotbarItem; ITEM_BAR -> itemBar; ENTITY_TINT -> entityTint; WORLD_KEYBOARD -> worldKeyboard
		else -> false
	}

	@Synchronized
	fun holders(hookId: Int): Set<String> = holds.getOrNull(hookId)?.keys?.toSet() ?: emptySet()

	@Synchronized
	fun resetForTests() {
		holds.forEach { it.clear() }
		for (i in 0 until COUNT) set(i, false)
	}

	private fun set(hookId: Int, on: Boolean) {
		when (hookId) {
			HUD -> hud = on
			HOTBAR_ITEM -> hotbarItem = on
			ITEM_BAR -> itemBar = on
			ENTITY_TINT -> entityTint = on
			WORLD_KEYBOARD -> worldKeyboard = on
		}
	}
}
