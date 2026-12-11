// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.test.ours.pv

import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import dev.ashtonite365.apex.features.profileviewer.ProfileViewer
import dev.ashtonite365.apex.features.profileviewer.ProfileViewerScreen
import dev.ashtonite365.apex.features.profileviewer.ProfileViewerScreen.Page
import dev.ashtonite365.apex.test.golden.HeadlessGui
import dev.ashtonite365.apex.test.testutil.AutoBootstrapExtension

@ExtendWith(AutoBootstrapExtension::class)
class ProfileViewerLayoutIsolationTest {
	private val sizes = listOf(320 to 240, 427 to 240, 480 to 270, 640 to 360, 683 to 384, 960 to 540, 1920 to 1080, 360 to 150)

	@Test fun panelIsCentredSizedAndTabsAttached() {
		for ((w, h) in sizes) for (footer in listOf(false, true)) {
			val l = ProfileViewerScreen.layout(w, h, Page.entries.size, footer)
			val what = "${w}x$h footer=$footer: $l"
			assertEquals(3, l.tabRows, what)
			assertEquals(ProfileViewerScreen.PANEL_WIDTH, l.width, what)
			assertTrue(l.height in ProfileViewerScreen.MIN_PANEL_HEIGHT..ProfileViewerScreen.MAX_PANEL_HEIGHT, what)

			assertTrue(kotlin.math.abs((w - l.right) - l.left) <= 1 || l.left == 0, what)

			assertEquals(l.top, l.tabTop + l.tabRows * ProfileViewerScreen.TAB_HEIGHT, what)
			val tabs = Page.entries.indices.map { l.tab(it) }
			for (t in tabs) {
				assertTrue(t[0] >= l.left && t[0] + t[2] <= l.right, "tab outside the panel width: ${t.toList()} $what")
				assertTrue(t[1] >= l.tabTop && t[1] + t[3] <= l.top, "tab overlaps the panel: ${t.toList()} $what")
			}
			assertEquals(l.right, tabs[ProfileViewerScreen.TAB_COLUMNS - 1].let { it[0] + it[2] }, what)
			for (i in tabs.indices) for (j in i + 1 until tabs.size) {
				val a = tabs[i]; val b = tabs[j]
				assertFalse(a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3], "tabs $i/$j overlap $what")
			}

			val blockTop = l.tabTop; val blockBottom = l.bottom + l.footerHeight
			if (blockBottom - blockTop <= h) {
				assertTrue(blockTop >= 0 && blockBottom <= h, what)
				assertTrue(kotlin.math.abs((h - blockBottom) - blockTop) <= 1, what)
			}
		}

		assertEquals(ProfileViewerScreen.MAX_PANEL_HEIGHT, ProfileViewerScreen.layout(960, 540, Page.entries.size, false).height)
		assertEquals(270 - 8 - 42, ProfileViewerScreen.layout(480, 270, Page.entries.size, false).height)
	}

	private fun json(s: String) = Json.parseToJsonElement(s) as JsonObject

	private fun screen(result: ProfileViewer.LoadResult?, retry: (() -> Unit)? = null): ProfileViewerScreen {
		val s = ProfileViewerScreen("Tester")
		s.onRetry = retry
		fun set(c: Class<*>, n: String, v: Any?) = c.getDeclaredField(n).also { it.isAccessible = true }.set(s, v)
		set(Screen::class.java, "width", 480); set(Screen::class.java, "height", 270)
		set(Screen::class.java, "minecraft", HeadlessGui.fakeGame); set(Screen::class.java, "font", HeadlessGui.font)
		@Suppress("UNCHECKED_CAST")
		fun <T> get(n: String) = ProfileViewerScreen::class.java.getDeclaredField(n).also { it.isAccessible = true }.get(s) as T
		get<MutableSet<String>>("gardenLoading") += "p1"; get<MutableSet<String>>("museumLoading") += "p1"
		if (result != null) s.setResult(result)
		return s
	}

	private fun setField(s: ProfileViewerScreen, n: String, v: Any?) = ProfileViewerScreen::class.java.getDeclaredField(n).also { it.isAccessible = true }.set(s, v)
	private fun rebuild(s: ProfileViewerScreen) = Screen::class.java.getDeclaredMethod("rebuildWidgets").also { it.isAccessible = true }.invoke(s)
	private fun buttons(s: ProfileViewerScreen) = s.children().filterIsInstance<Button>()

	private fun frame(s: ProfileViewerScreen): List<String> {
		val style = dev.ashtonite365.apex.features.menus.style.MenuStyle
		val oldFile = style.file
		val old = style.state
		style.file = java.io.File.createTempFile("pv-style", ".json").also { it.deleteOnExit() }
		try {
			style.setStyle(dev.ashtonite365.apex.features.menus.style.Style.FORGE)
			val ops = HeadlessGui.record { s.extractRenderState(it, 0, 0, 0f) }
			assertTrue(ops.none { it.startsWith("!") }, "frame threw: " + ops.lastOrNull())
			return ops
		} finally {
			style.update { old }
			style.file = oldFile
		}
	}

	private fun loaded(stale: Component? = null): ProfileViewer.LoadResult.Success {
		val member = json("""{"leveling": {"experience": 2345}, "currencies": {"coin_purse": 10}, "inventory": {},
			"bestiary": {"kills": {"zombie_1": 3}}, "sacks_counts": {"WHEAT": 5}}""")
		val p = ProfileViewer.SkyblockProfile("p1", "Apple", null, true, 1.0, member, 1)
		return ProfileViewer.LoadResult.Success(ProfileViewer.PlayerProfiles(UUID(1, 2), "Tester", "§7Tester", listOf(p), null), stale)
	}

	private fun loadConfigs() = dev.ashtonite365.apex.test.gui.config.storage.MainConfigRegistry.registered.filter {
			!it.isLoaded || (it is dev.ashtonite365.apex.util.data.ManagedConfig && it.sortedOptions.any { o -> o._actualValue == null })
		}.forEach { it.explicitDefaultLoad() }

	private fun pinStatics() {
		val h = dev.ashtonite365.apex.repo.HypixelStaticData
		h.lowestBin = emptyMap()
		fun set(n: String, v: Any?) = h.javaClass.getDeclaredField(n).also { it.isAccessible = true }.set(h, v)
		set("bazaarData", emptyMap<Any, Any>())
		set("collectionDataState", dev.ashtonite365.apex.repo.HypixelStaticData.CollectionDataState.LOADING)
	}

	@Test fun everyPageShowsOnlyItsOwnWidgetsAndContent() = HeadlessGui.withFakeGame {
		loadConfigs()
		pinStatics()
		val s = screen(loaded())
		val l = s.currentLayout()
		val kindLabels = ProfileViewerScreen.InventoryKind.entries.map { it.label }.toSet()
		for (page in Page.entries) {
			setField(s, "page", page); setField(s, "cachedItems", null); rebuild(s)
			val bs = buttons(s)
			val tabs = bs.filter { it.y < l.top }
			assertEquals(Page.entries.size, tabs.size, "$page tabs")
			for (b in tabs) assertTrue(b.x >= l.left && b.x + b.width <= l.right && b.y >= l.tabTop && b.y + b.height <= l.top, "$page tab ${b.message.string} at ${b.x},${b.y}")
			assertEquals(listOf(page), Page.entries.filterIndexed { i, _ -> !tabs[i].active }, "only the open tab is highlighted")
			val inside = bs.filter { it.y >= l.top }
			for (b in inside) assertTrue(b.x >= l.left && b.x + b.width <= l.right && b.y + b.height <= l.bottom, "$page button ${b.message.string} outside the panel")
			val subTabs = inside.filter { it.message.string in kindLabels }
			if (page == Page.INVENTORIES) assertEquals(kindLabels.size, subTabs.size) else assertTrue(subTabs.isEmpty(), "$page shows Items sub-tabs")
			val ops = frame(s)
			assertTrue(ops.none { it.contains("widget/button") }, "$page draws vanilla buttons under the panel")
			val text = ops.joinToString("\n")
			if (page != Page.OVERVIEW) assertFalse(text.contains("SkyBlock Level"), "$page shows Info content")
		}

		setField(s, "page", Page.INVENTORIES)
		for (k in ProfileViewerScreen.InventoryKind.entries) {
			setField(s, "inventoryKind", k); setField(s, "cachedItems", null); rebuild(s)
			val kinds = buttons(s).filter { it.message.string in kindLabels }
			assertEquals(listOf(k.label), kinds.filter { !it.active }.map { it.message.string })
		}
	}

	@Test fun clickingATabSwitchesToThatPageOnly() = HeadlessGui.withFakeGame {
		loadConfigs()
		pinStatics()
		val s = screen(loaded())
		val items = buttons(s).first { it.message.string == Page.INVENTORIES.label.string }
		items.onPress(net.minecraft.client.input.KeyEvent(257, 0, 0))
		val page = ProfileViewerScreen::class.java.getDeclaredField("page").also { it.isAccessible = true }.get(s)
		assertEquals(Page.INVENTORIES, page)
		assertEquals(Page.entries.size + ProfileViewerScreen.InventoryKind.entries.size, buttons(s).size)
	}

	@Test fun failureStateShowsCleanMessageAndRetry() = HeadlessGui.withFakeGame {
		loadConfigs()
		var retried = 0
		val s = screen(ProfileViewer.LoadResult.Error(Component.literal("profile API unavailable (500), retry"), retryable = true)) { retried++ }
		val l = s.currentLayout()
		assertEquals(0, l.tabRows, "no tabs without data")
		val bs = buttons(s)
		assertEquals(1, bs.size)
		val retry = bs.single()
		assertTrue(retry.x >= l.left && retry.x + retry.width <= l.right && retry.y >= l.top && retry.y + retry.height <= l.bottom)
		val text = frame(s).joinToString("\n")
		assertTrue(text.contains("profile API unavailable (500), retry"), text)
		assertFalse(text.contains("Unexpected JSON"))
		assertFalse(text.contains("widget/button"))

		assertTrue(kotlin.math.abs((270 - l.bottom) - l.top) <= 1)
		retry.onPress(net.minecraft.client.input.KeyEvent(257, 0, 0))
		assertEquals(1, retried)
		assertNull(ProfileViewerScreen::class.java.getDeclaredField("result").also { it.isAccessible = true }.get(s), "back to Loading...")
		assertTrue(buttons(s).isEmpty())

		assertTrue(buttons(screen(ProfileViewer.LoadResult.Error(Component.literal("Unknown player: x")), retry = {})).isEmpty())
	}

	@Test fun cachedFallbackShowsNoticeAndRetryUnderThePanel() = HeadlessGui.withFakeGame {
		loadConfigs()
		pinStatics()
		var retried = 0
		val s = screen(loaded(Component.literal("§eCached 5m ago: profile API unavailable (500), retry"))) { retried++ }
		val l = s.currentLayout()
		assertEquals(ProfileViewerScreen.FOOTER_HEIGHT, l.footerHeight)
		val retry = buttons(s).single { it.y >= l.bottom }
		assertTrue(retry.x + retry.width <= l.right && retry.y + retry.height <= l.footerTop + l.footerHeight && l.footerTop + l.footerHeight <= 270, "retry ${retry.x},${retry.y} $l")
		val noticeWidth = HeadlessGui.font.width("Cached 5m ago: profile API unavailable (500), retry")
		assertTrue(l.left + 2 + noticeWidth < retry.x, "notice overlaps Retry ($noticeWidth px)")
		val ops = frame(s).joinToString("\n")
		assertTrue(ops.contains("Cached 5m ago"), ops)
		retry.onPress(net.minecraft.client.input.KeyEvent(257, 0, 0))
		assertEquals(1, retried)
	}
}
