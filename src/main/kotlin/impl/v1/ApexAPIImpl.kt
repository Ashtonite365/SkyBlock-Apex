// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.impl.v1

import java.util.Collections
import java.util.Optional
import net.fabricmc.loader.api.FabricLoader
import dev.ashtonite365.apex.Apex
import dev.ashtonite365.apex.api.v1.ApexAPI
import dev.ashtonite365.apex.api.v1.ApexExtension
import dev.ashtonite365.apex.api.v1.ApexItemWidget
import dev.ashtonite365.apex.util.Client

object ApexAPIImpl : ApexAPI() {

	@JvmField
	val INSTANCE: ApexAPI = this

	private val loaded = ArrayList<ApexExtension>(2)
	private val view: List<ApexExtension> = Collections.unmodifiableList(loaded)

	override fun getExtensions(): List<ApexExtension> = view

	override fun getHoveredItemWidget(): Optional<ApexItemWidget> {
		val screen = Client.screen ?: return Optional.empty()
		val mouse = Client.game.mouseHandler
		val under = screen.getChildAt(mouse.getScaledXPos(Client.window), mouse.getScaledYPos(Client.window)).orElse(null)
		return if (under is ApexItemWidget) Optional.of(under) else Optional.empty()
	}

	fun loadExtensions() {
		for (found in FabricLoader.getInstance().getEntrypointContainers(ApexExtension.ENTRYPOINT_NAME, ApexExtension::class.java)) {
			Apex.logger.info("Loading extension ${found.entrypoint} from ${found.provider.metadata.name}")
			loadExtension(found.entrypoint)
		}
		for (i in loaded.indices) loaded[i].onLoad()
	}

	fun loadExtension(entrypoint: ApexExtension) {
		loaded.add(entrypoint)
	}
}
