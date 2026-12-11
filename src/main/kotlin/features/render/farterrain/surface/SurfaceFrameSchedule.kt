/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.render.farterrain.surface

class SurfaceFrameSchedule {

	var passOpen = false
		private set

	var prepared = false
		private set

	fun beforeMainPass(): Boolean {
		passOpen = false
		if (prepared) return false
		prepared = true
		return true
	}

	fun passOpened() { passOpen = true }

	fun endMain(): Boolean {
		passOpen = false
		if (prepared) return false
		prepared = true
		return true
	}

	fun frameDone() { prepared = false; passOpen = false }

	fun canWrite(): Boolean = !passOpen
}
