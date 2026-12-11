// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.gui.config.styled

import com.mojang.blaze3d.platform.InputConstants
import dev.ashtonite365.apex.keybindings.GenericInputButton
import dev.ashtonite365.apex.keybindings.InputModifiers
import dev.ashtonite365.apex.keybindings.SavedKeyBinding

object InlineKeyCapture {
	const val PROMPT = "> press a key <"

	sealed interface Result {
		data object Cancel : Result
		data object Wait : Result
		data class Bind(val binding: SavedKeyBinding) : Result
	}

	private val MODIFIER_KEYS = (InputModifiers.controlKeys + InputModifiers.shiftKeys + InputModifiers.altKeys + InputModifiers.superKeys).toSet()

	fun onKey(keyCode: Int, mods: InputModifiers): Result = when (keyCode) {
		InputConstants.KEY_ESCAPE -> Result.Cancel
		InputConstants.KEY_BACKSPACE, InputConstants.KEY_DELETE -> Result.Bind(SavedKeyBinding.unbound())
		in MODIFIER_KEYS -> Result.Wait
		else -> Result.Bind(SavedKeyBinding(GenericInputButton.ofKeyCode(keyCode), mods))
	}

	fun onRelease(keyCode: Int): Result =
		if (keyCode in MODIFIER_KEYS) Result.Bind(SavedKeyBinding.keyWithoutMods(keyCode)) else Result.Wait

	fun onMouse(button: Int, mods: InputModifiers): Result = Result.Bind(SavedKeyBinding(GenericInputButton.mouse(button), mods))

	fun label(capturing: Boolean, binding: SavedKeyBinding): String =
		if (capturing) PROMPT else if (!binding.button.isBound()) "None" else binding.format().string

	fun conflicts(binding: SavedKeyBinding, others: List<SavedKeyBinding>): Boolean =
		binding.button.isBound() && others.any { it == binding }
}
