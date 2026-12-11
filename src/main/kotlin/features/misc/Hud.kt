// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.misc

import org.joml.Vector2i
import net.minecraft.network.chat.Component
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.HudRenderEvent
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.ManagedConfig
import dev.ashtonite365.apex.gui.config.HudMeta
import dev.ashtonite365.apex.util.render.drawHudLines
import dev.ashtonite365.apex.util.tr

object Hud {
	val identifier: String get() = "hud"

	@Config
	object TConfig : ManagedConfig(category = Category.GENERAL, name = identifier) {
		var dayCount by toggle("day-count") { false }
		val dayCountHud by position("day-count-hud", 80, 10) { Vector2i() }
		var fpsCount by toggle("fps-count") { false }
		val fpsCountHud by position("fps-count-hud", 80, 10) { Vector2i() }
		var pingCount by toggle("ping-count") { false }
		val pingCountHud by position("ping-count-hud", 80, 10) { Vector2i() }
		var coordinates by toggle("coordinates") { false }
		val coordinatesFacing by toggle("coordinates-facing") { true }
		val coordinatesHud by position("coordinates-hud", 120, 10) { Vector2i(0, 30) }

		val editorSnap by toggle("editor-snap") { true }

		val hiddenElements = option("hidden-elements", { emptySet<String>() }, dev.ashtonite365.apex.gui.config.StringSetHandler(this))
	}

	private fun fill(pattern: Component, value: Any): Component = Component.literal(pattern.string.format(value))

	private fun dayLine(): Component =
		fill(tr("apex.config.hud.day-count-hud.display", "Day: %s"), (Client.level?.gameTime ?: 0L) / 24000)

	private fun fpsLine(): Component = fill(tr("apex.config.hud.fps-count-hud.display", "FPS: %s"), Client.game.fps)

	private fun pingLine(): Component {
		val me = Client.player?.uuid
		val ms = if (me == null) -1 else Client.connection?.getPlayerInfo(me)?.latency ?: -1
		return fill(tr("apex.config.hud.ping-count-hud.display", "Ping: %s ms"), ms)
	}

	private fun coordinateLine(): Component? {
		val me = Client.player ?: return null
		val facing = if (TConfig.coordinatesFacing) " \u00a77" + me.direction.name.lowercase().replaceFirstChar(Char::uppercase) else ""
		return Component.literal("XYZ: ${me.blockX} ${me.blockY} ${me.blockZ}$facing")
	}

	private fun HudRenderEvent.line(where: HudMeta, text: Component?) {
		if (text != null) drawHudLines(where, listOf(text))
	}

	@Subscribe
	fun drawInfoLines(event: HudRenderEvent) {
		val c = TConfig
		if (c.dayCount) event.line(c.dayCountHud, dayLine())
		if (c.fpsCount) event.line(c.fpsCountHud, fpsLine())
		if (c.coordinates) event.line(c.coordinatesHud, coordinateLine())
		if (c.pingCount) event.line(c.pingCountHud, pingLine())
	}
}
