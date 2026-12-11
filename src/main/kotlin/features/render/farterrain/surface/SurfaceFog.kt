/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.render.farterrain.surface

import net.minecraft.client.renderer.fog.FogData
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity

object SurfaceFog {

	const val DEFAULT_ATMOSPHERIC_END = 1024f

	@Volatile var fadeStart = 0f
	@Volatile var fadeEnd = 0f

	@Volatile var envScale = 1f
		private set

	@Volatile var gameFogEnd = Float.POSITIVE_INFINITY
		private set

	fun adjust(fog: FogData, atmospheric: Boolean, entity: Entity?) {
		gameFogEnd = fogCullEnd(fog.environmentalEnd)
		val end = fadeEnd
		if (end <= 0f) { envScale = 1f; return }
		val blinded = entity is LivingEntity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))
		fog.renderDistanceStart = pushOut(fog.renderDistanceStart, fadeStart)
		fog.renderDistanceEnd = pushOut(fog.renderDistanceEnd, end)
		envScale = envScaleFor(atmospheric && !blinded, end)
	}

	fun fogCullEnd(environmentalEnd: Float): Float =
		if (environmentalEnd.isNaN() || environmentalEnd <= 0f) Float.POSITIVE_INFINITY else environmentalEnd

	fun pushOut(vanilla: Float, far: Float): Float = maxOf(vanilla, far)

	fun envScaleFor(atmospheric: Boolean, fadeEnd: Float): Float =
		if (!atmospheric) 1f else maxOf(1f, fadeEnd / DEFAULT_ATMOSPHERIC_END)
}
