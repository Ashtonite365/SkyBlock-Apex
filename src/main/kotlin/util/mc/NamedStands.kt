// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util.mc

import dev.ashtonite365.apex.util.bareText
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB

object NamedStands {
	class Tag(val stand: ArmorStand, val text: String)

	const val RADIUS = 64.0

	private var tick = Int.MIN_VALUE
	private var level: Level? = null
	private var player: Player? = null
	private var tags: List<Tag> = emptyList()

	var scans = 0L
		private set

	fun around(player: Player, tickCount: Int): List<Tag> {
		val lvl = player.level()
		if (tick != tickCount || level !== lvl || this.player !== player) {
			tags = lvl.getEntitiesOfClass(ArmorStand::class.java, player.boundingBox.inflate(RADIUS)) { it.hasCustomName() }
				.mapNotNull { s -> s.customName?.bareText?.let { Tag(s, it) } }
			tick = tickCount; level = lvl; this.player = player
			scans++
		}
		return tags
	}

	fun within(player: Player, tickCount: Int, r: Double): List<Tag> {
		require(r <= RADIUS) { "radius $r over $RADIUS" }
		val box: AABB = player.boundingBox.inflate(r)
		return around(player, tickCount).filter { it.stand.boundingBox.intersects(box) }
	}
}
