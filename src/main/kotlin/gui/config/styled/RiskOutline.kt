package dev.ashtonite365.apex.gui.config.styled

import dev.ashtonite365.apex.features.menus.style.Style
import dev.ashtonite365.apex.features.menus.style.StylePalette
import dev.ashtonite365.apex.gui.config.RiskLevel

object RiskOutline {
	const val RED_PLAIN = 0xFFD03A3A.toInt()
	const val PURPLE_PLAIN = 0xFFA040E0.toInt()

	const val RED_GLASS = 0xB4FF6B6B.toInt()
	const val PURPLE_GLASS = 0xB4C08CFF.toInt()

	const val RED_FORGE = 0xFFC0392B.toInt()
	const val PURPLE_FORGE = 0xFF8E44AD.toInt()

	fun colour(risk: RiskLevel, p: StylePalette): Int? {
		val purple = when (risk) { RiskLevel.RISKY -> true; RiskLevel.GREY_AREA -> false; else -> return null }
		return when {
			p.vanilla -> if (purple) PURPLE_PLAIN else RED_PLAIN
			p.style == Style.SKYGLASS -> if (purple) PURPLE_GLASS else RED_GLASS
			else -> if (purple) PURPLE_FORGE else RED_FORGE
		}
	}

	fun radius(p: StylePalette): Int = p.cardRadius
}
