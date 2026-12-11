// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.inventory.storageoverlay

import me.shedaniel.math.Rectangle

const val HYPIXEL_TITLE = 0xFF404040.toInt()

const val HYPIXEL_OPEN_TITLE = 0xFF00AA00.toInt()

object StorageHypixelLook {

	fun chest(x: Int, y: Int, w: Int, outline: Rectangle): IntArray =
		intArrayOf(x - 2, y - 1, w + 4, outline.y + outline.height + 1 - (y - 1))
}
