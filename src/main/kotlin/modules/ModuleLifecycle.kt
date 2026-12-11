// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.modules

import dev.ashtonite365.apex.gui.config.ManagedOption

object ModuleLifecycle {

	val ALWAYS_ON_EVENTS = setOf(
		"CommandEvent", "SubCommand", "ClientInitEvent", "ClientStartedEvent", "ReloadRegistrationEvent",
		"FinalizeResourceManagerEvent", "ComponentsLoadedEvent", "WorldReadyEvent", "ProfileSwitchEvent",
		"SkyblockServerUpdateEvent", "ServerConnectedEvent", "JoinServerEvent",
	)

	private val bindings = LinkedHashMap<String, ModuleBinding>()
	private val enabled = HashSet<String>()

	private val masterOf = HashMap<String, String>()

	@Volatile var ready = false; private set

	var runner: (() -> Unit) -> Unit = { dev.ashtonite365.apex.util.Client.onClientThread(it) }

	var afterChange: () -> Unit = {}

	@Synchronized
	fun install(moduleBindings: Map<String, ModuleBinding>, masters: Map<String, String>) {
		bindings.clear(); bindings.putAll(moduleBindings)
		enabled.clear(); enabled.addAll(moduleBindings.keys)
		masterOf.clear()
		for ((id, option) in masters) masterOf["$id.$option"] = id
		ready = true
	}

	fun isEnabled(module: String): Boolean = synchronized(this) { module in enabled }

	val modules: Set<String> get() = synchronized(this) { bindings.keys.toSet() }

	fun setEnabled(module: String, on: Boolean): Boolean {
		val b: ModuleBinding
		synchronized(this) {
			b = bindings[module] ?: return false
			if (on == (module in enabled)) return false
			if (on) enabled += module else enabled -= module
		}
		if (on) b.attach() else b.detach()
		return true
	}

	fun sync(states: Map<String, ModuleState>) {
		for (id in modules) states[id]?.let { setEnabled(id, it.active) }
	}

	@JvmStatic
	fun optionChanged(option: ManagedOption<*>) {
		if (!ready) return
		val id = synchronized(this) { masterOf[option.element.name + "." + option.propertyName] } ?: return
		val on = option.value as? Boolean ?: return
		runner {
			setEnabled(id, on)
			afterChange()
		}
	}

	@Synchronized
	fun resetForTests() {
		bindings.clear(); enabled.clear(); masterOf.clear(); ready = false
		runner = { it() }; afterChange = {}
	}
}
