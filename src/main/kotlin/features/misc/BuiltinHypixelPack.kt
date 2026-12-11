/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.misc

object BuiltinHypixelPack {
	private val KEEP = listOf(
		Regex("^assets/[^/]+/font/.+\\.json$"),
		Regex("^assets/hypixel_skyblock/textures/gui/(stats|skills|icons|mobs|weather)\\.png$"),
		Regex("^assets/hypixel_skyblock/textures/gui/icons/[^/]+\\.png$"),
		Regex("^assets/hypixel_skyblock/textures/gui/emblems/[^/]+\\.png$"),
		Regex("^assets/hypixel_skyblock/textures/menu/map/[^/]+\\.png$"),
		Regex("^assets/[^/]+/textures/gui/sprites/tooltip/[^/]+\\.png(\\.mcmeta)?$"),
		Regex("^assets/minecraft/shaders/core/text\\.(vsh|fsh)$"),
		Regex("^assets/minecraft/shaders/include/[^/]+\\.glsl$"),
	)
	private val META = setOf("pack.mcmeta", "pack.png", "LICENSE", "README-APEX.txt", "APEX-FIXES.txt")

	fun isGlyphOrTooltip(path: String): Boolean = KEEP.any { it.matches(path) }

	fun serves(path: String, skipOn: Boolean): Boolean =
		path in META || isGlyphOrTooltip(path)

	enum class ToggleAction { NONE, POP_SERVER_PACK, RELOAD, REAPPLY_SERVER_PACK }

	fun onToggle(prev: Boolean?, now: Boolean, onHypixel: Boolean, serverPackApplied: Boolean): ToggleAction = when {
		prev == null || prev == now -> ToggleAction.NONE
		now && serverPackApplied -> ToggleAction.POP_SERVER_PACK
		now -> ToggleAction.RELOAD
		onHypixel -> ToggleAction.REAPPLY_SERVER_PACK
		else -> ToggleAction.RELOAD
	}
}
