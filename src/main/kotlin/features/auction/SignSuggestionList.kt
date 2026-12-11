// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.auction

import com.mojang.blaze3d.platform.InputConstants
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.HandledScreenKeyPressedEvent
import dev.ashtonite365.apex.events.ScreenRenderPostEvent
import dev.ashtonite365.apex.features.menus.style.GuiCanvas
import dev.ashtonite365.apex.features.menus.style.MenuStyle
import dev.ashtonite365.apex.keybindings.GenericInputAction
import dev.ashtonite365.apex.mixins.accessor.AccessorSignEditScreen
import dev.ashtonite365.apex.repo.ExpensiveItemCacheApi
import dev.ashtonite365.apex.repo.ItemCache.asItemStack
import dev.ashtonite365.apex.repo.RepoManager
import dev.ashtonite365.apex.util.ApexFormatters
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.ItemId
import dev.ashtonite365.apex.util.mc.NeedsComponents
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen
import net.minecraft.world.item.ItemStack

object SignSuggestionList {

	val WIDTH get() = SignSearchScreen.PANEL_WIDTH
	val ROWS get() = SignSearchScreen.VISIBLE_ROWS

	private var screen: AbstractSignEditScreen? = null
	private var kind: AuctionTools.SearchKind? = null
	private var lastQuery: String? = null
	private var entries: List<SignSearchScreen.Entry> = listOf()
	private val icons = mutableMapOf<ItemId, ItemStack>()

	fun queryOf(lines: List<String>): String = lines.take(2).joinToString(" ") { it.trim() }.trim()

	fun linesFor(label: String, current: List<String>): List<String> {
		val q = AuctionTools.splitIntoSignLines(label)
		return listOf(q[0], q[1]) + current.drop(2)
	}

	fun rowAt(mx: Double, my: Double, left: Int, listTop: Int, count: Int, width: Int = WIDTH): Int? {
		if (mx < left || mx >= left + width || my < listTop) return null
		val r = ((my - listTop) / SignSearchScreen.ROW_HEIGHT).toInt()
		return r.takeIf { it < ROWS && it < count }
	}

	fun detach() { screen = null; kind = null; lastQuery = null; entries = listOf() }

	fun attach(sign: AbstractSignEditScreen, k: AuctionTools.SearchKind) { screen = sign; kind = k }

	private fun active(s: Any?) = s != null && s === screen && kind != null

	fun clearBackground(s: Any?): Boolean = active(s)

	private fun refresh(lines: List<String>) {
		val q = queryOf(lines)
		if (q == lastQuery) return
		lastQuery = q
		val k = kind ?: return
		entries = SignSearchScreen.suggestions(k, q)
	}

	private fun place(s: AbstractSignEditScreen) = SearchPanelStyle.besideSign(s.width, s.height)

	@OptIn(ExpensiveItemCacheApi::class, NeedsComponents::class)
	@Subscribe
	fun onRender(event: ScreenRenderPostEvent) {
		val s = event.screen as? AbstractSignEditScreen ?: return
		if (!active(s)) return
		val lines = (s as AccessorSignEditScreen).messages_Apex.toList()
		refresh(lines)
		val (left, listTop) = place(s)
		val ctx = event.drawContext
		ctx.nextStratum()

		val palette = SearchPanelStyle.panelPalette(AuctionTools.TConfig.overrideSearchOverlay, AuctionTools.TConfig.overrideStyle, MenuStyle.state)
		val hint = if (entries.isNotEmpty()) null else if (queryOf(lines).isEmpty()) "Type on the sign to search" else "No matching items"
		val shown = entries.take(ROWS)
		val title = if (kind == AuctionTools.SearchKind.AUCTION) "Auction House" else "Bazaar"
		SearchPanelStyle.draw(GuiCanvas(ctx, Client.font), palette, left, listTop, title, hint,
			shown.map { SearchPanelStyle.Row(it.label, it.id != null, it.price?.let(ApexFormatters::compactNumber)) },
			rowAt(event.mouseX.toDouble(), event.mouseY.toDouble(), left, listTop, shown.size, SearchPanelStyle.signPanelWidth(s.width)),
			SearchPanelStyle.signPanelWidth(s.width), ROWS, 0, frosted = true)
		for ((row, e) in shown.withIndex()) {
			val id = e.id ?: continue
			ctx.item(icons.getOrPut(id) { RepoManager.getCoreItem(id).asItemStack(id).rebuildLive() }, left + 2, listTop + row * SignSearchScreen.ROW_HEIGHT + 1)
		}
	}

	private fun choose(s: AbstractSignEditScreen, label: String) {
		val msgs = (s as AccessorSignEditScreen).messages_Apex
		val next = linesFor(label, msgs.toList())
		for (i in msgs.indices) msgs[i] = next.getOrElse(i) { "" }
		kind?.let { AuctionTools.rememberSearch(it, label) }
		s.onClose()
	}

	@Subscribe
	fun onInit(event: dev.ashtonite365.apex.events.ClientInitEvent) {
		dev.ashtonite365.apex.util.InventoryKeyClose.registerTypingInput({ active(it) }) { event ->
			val s = event.screen as? AbstractSignEditScreen ?: return@registerTypingInput
			val input = event.input as? GenericInputAction.KeyboardInput ?: return@registerTypingInput
			if (input.keyCode == InputConstants.KEY_TAB) entries.firstOrNull()?.let { choose(s, it.label); event.cancel() }
		}
	}

	@Subscribe
	fun onInput(event: HandledScreenKeyPressedEvent) {
		val s = event.screen as? AbstractSignEditScreen ?: return
		if (!active(s) || !event.isLeftClick()) return
		val mc = Client.game
		val (left, listTop) = place(s)
		val row = rowAt(mc.mouseHandler.getScaledXPos(mc.window), mc.mouseHandler.getScaledYPos(mc.window), left, listTop, minOf(ROWS, entries.size), SearchPanelStyle.signPanelWidth(s.width)) ?: return
		choose(s, entries[row].label); event.cancel()
	}
}
