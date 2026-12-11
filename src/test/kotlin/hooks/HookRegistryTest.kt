// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.hooks

import dev.ashtonite365.apex.events.ApexEvent
import dev.ashtonite365.apex.events.ApexEventBus
import dev.ashtonite365.apex.hooks.HookRegistry
import dev.ashtonite365.apex.modules.EventHandlesBinding
import dev.ashtonite365.apex.modules.ModuleLifecycle
import dev.ashtonite365.apex.modules.SubscribedHandle
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class HookRegistryTest {

	class WorldKeyboardEvent : ApexEvent() { class Bus : ApexEventBus<WorldKeyboardEvent>() }
	class OtherEvent : ApexEvent() { class Bus : ApexEventBus<OtherEvent>() }

	@BeforeEach fun clean() { HookRegistry.resetForTests(); ModuleLifecycle.resetForTests() }
	@AfterEach fun after() { HookRegistry.resetForTests(); ModuleLifecycle.resetForTests() }

	@Test fun refCounting() {
		val h = HookRegistry.HUD
		assertFalse(HookRegistry.hud)
		HookRegistry.acquire(h, "a"); HookRegistry.acquire(h, "a")
		assertTrue(HookRegistry.hud)
		HookRegistry.release(h, "a")
		assertTrue(HookRegistry.hud, "one hold left")
		HookRegistry.release(h, "a")
		assertFalse(HookRegistry.hud)
		HookRegistry.release(h, "a")
		assertFalse(HookRegistry.hud)
		assertEquals(emptySet<String>(), HookRegistry.holders(h))
	}

	@Test fun sharedHookStaysWhileAnyUserHoldsIt() {
		val h = HookRegistry.ITEM_BAR
		HookRegistry.acquire(h, "a"); HookRegistry.acquire(h, "b")
		HookRegistry.release(h, "a")
		assertTrue(HookRegistry.itemBar)
		assertEquals(setOf("b"), HookRegistry.holders(h))
		HookRegistry.release(h, "b")
		assertFalse(HookRegistry.itemBar)
		assertFalse(HookRegistry.hud, "other hooks untouched")
	}

	@Test fun busSubscriptionsHoldTheirHook() {
		val bus = WorldKeyboardEvent.Bus()
		val other = OtherEvent.Bus()
		val a = bus.subscribe("ModA:onKey") {}
		other.subscribe("ModA:onOther") {}
		assertTrue(HookRegistry.worldKeyboard)
		val b = bus.subscribe("ModB:onKey") {}
		bus.unsubscribe(a)
		assertTrue(HookRegistry.worldKeyboard, "ModB still uses it")
		bus.unsubscribe(b)
		assertFalse(HookRegistry.worldKeyboard)
		bus.resubscribe(a)
		assertTrue(HookRegistry.worldKeyboard)
	}

	@Test fun lifecycleTogglesListenersAndHooksImmediately() {
		val bus = WorldKeyboardEvent.Bus()
		val log = mutableListOf<String>()
		val ha = bus.subscribe("A:onKey") { log += "a" }
		val hb = bus.subscribe("B:onKey") { log += "b" }
		ModuleLifecycle.install(
			mapOf("mod-a" to EventHandlesBinding(listOf(SubscribedHandle(bus, ha))), "mod-b" to EventHandlesBinding(listOf(SubscribedHandle(bus, hb)))),
			mapOf("mod-a" to "enabled", "mod-b" to "enabled"))
		assertTrue(ModuleLifecycle.isEnabled("mod-a"))

		assertTrue(ModuleLifecycle.setEnabled("mod-a", false))
		assertFalse(ModuleLifecycle.setEnabled("mod-a", false), "no-op when already off")
		bus.publish(WorldKeyboardEvent())
		assertEquals(listOf("b"), log)
		assertTrue(HookRegistry.worldKeyboard, "shared hook: mod-b still on")

		ModuleLifecycle.setEnabled("mod-b", false)
		assertFalse(HookRegistry.worldKeyboard)
		assertFalse(bus.hasHandlers)

		ModuleLifecycle.setEnabled("mod-a", true)
		assertTrue(HookRegistry.worldKeyboard)
		bus.publish(WorldKeyboardEvent())
		assertEquals(listOf("b", "a"), log)
		assertFalse(ModuleLifecycle.setEnabled("unknown", true))
	}
}
