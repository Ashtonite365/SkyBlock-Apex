// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.events.ContainerEventHandler
import net.minecraft.client.gui.components.events.GuiEventListener
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.ClientInitEvent
import dev.ashtonite365.apex.events.ScreenRenderPostEvent
import dev.ashtonite365.apex.features.menus.MenuPress

object EditBoxMenus {
	private var menu: TextInputEdit.Menu? = null
	private var target: EditBox? = null

	private fun boxes(root: GuiEventListener, depth: Int = 0): List<EditBox> {
		if (depth > 16) return emptyList()
		val found = mutableListOf<EditBox>()
		if (root is EditBox) found += root
		if (root is ContainerEventHandler) for (c in root.children()) found += boxes(c, depth + 1)
		return found
	}

	private fun apply(box: EditBox, cmd: TextInputEdit.Command) {
		val r = TextInputEdit.Buffer(box.value, 2048).apply(cmd, ClipboardUtils.getTextContents())
		box.value = r.buffer.text
		r.clipboardWrite?.let { ClipboardUtils.setTextContent(it) }
		menu = null
		target = null
	}

	fun handleClick(screen: Screen, click: MouseButtonEvent): Boolean {
		if (!InventoryKeyClose.isApexScreen(screen)) { menu = null; target = null; return false }
		val mx = click.x(); val my = click.y()
		menu?.let { m ->
			m.commandAt(mx.toInt(), my.toInt())?.let { cmd -> target?.let { apply(it, cmd) } } ?: run { menu = null; target = null }
			return true
		}
		if (click.button() != 1) return false
		val box = boxes(screen).lastOrNull { it.isMouseOver(mx, my) } ?: return false
		box.isFocused = true
		target = box
		menu = TextInputEdit.menuAt(mx.toInt(), my.toInt())
		return true
	}

	@Subscribe
	fun onInit(event: ClientInitEvent) {
		ScreenEvents.AFTER_INIT.register(ScreenEvents.AfterInit { _, screen, _, _ ->
			ScreenMouseEvents.allowMouseClick(screen).register { s, click ->
				val handle = { !Faults.attempt("EditBox context menu") { handleClick(s, click) }.orElse { false } }
				if (InventoryKeyClose.isApexScreen(s)) MenuPress.press(handle) else handle()
			}
		})
	}

	@Subscribe
	fun onRender(event: ScreenRenderPostEvent) {
		val m = menu ?: return
		val g = event.drawContext
		g.nextStratum()
		g.fill(m.x, m.y, m.x + m.width, m.y + m.height, 0xE0101010.toInt())
		TextInputEdit.MENU.forEachIndexed { i, cmd ->
			g.text(Client.font, TextInputEdit.label(cmd), m.x + 4, m.rowTop(i) + 3, 0xFFFFFFFF.toInt(), false)
		}
	}
}
