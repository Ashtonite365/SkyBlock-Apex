/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.compat.sodium

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer

class SodiumTerrainNudge : Runnable {
	override fun run() {
		SodiumWorldRenderer.instanceNullable()?.scheduleTerrainUpdate()
	}
}
