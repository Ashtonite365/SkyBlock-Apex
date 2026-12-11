/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.render.connected

import java.util.concurrent.atomic.LongAdder
import net.minecraft.client.renderer.block.dispatch.BlockStateModel

object FarPlain {
	private val depth: ThreadLocal<IntArray> = ThreadLocal.withInitial { IntArray(1) }

	val plainBlocks = LongAdder()

	@JvmStatic
	fun active(): Boolean = depth.get()[0] > 0

	inline fun <T> meshing(body: () -> T): T {
		enter()
		try {
			return body()
		} finally {
			exit()
		}
	}

	@JvmStatic fun enter() { depth.get()[0]++ }
	@JvmStatic fun exit() { depth.get()[0]-- }

	@JvmStatic
	fun model(model: BlockStateModel): BlockStateModel {
		var m = model
		repeat(8) {
			val c = m as? ConnectedModel ?: return m
			plainBlocks.increment()
			m = c.original
		}
		return m
	}
}
