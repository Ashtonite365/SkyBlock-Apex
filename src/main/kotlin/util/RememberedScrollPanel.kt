// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util

import io.github.notenoughupdates.moulconfig.gui.GuiComponent
import io.github.notenoughupdates.moulconfig.gui.GuiImmediateContext
import io.github.notenoughupdates.moulconfig.gui.component.ScrollPanelComponent
import java.lang.invoke.MethodHandles
import java.lang.invoke.VarHandle

class RememberedScrollPanel(private val key: String, width: Int, height: Int, private val content: GuiComponent) :
	ScrollPanelComponent(width, height, content) {
	private var restored = false

	override fun render(context: GuiImmediateContext) {
		val offset = OFFSET
		val limit = content.height - height
		if (offset != null) {
			val start = if (restored) offset.get(this) as Int else ScrollMemory.get(key)
			restored = true
			offset.set(this, ScrollMemory.clamp(start, limit))
		}
		super.render(context)
		if (offset != null) ScrollMemory.put(key, offset.get(this) as Int)
	}

	private companion object {

		val OFFSET: VarHandle? = runCatching {
			MethodHandles.privateLookupIn(ScrollPanelComponent::class.java, MethodHandles.lookup())
				.findVarHandle(ScrollPanelComponent::class.java, "scrollOffset", Int::class.javaPrimitiveType)
		}.getOrNull()
	}
}
