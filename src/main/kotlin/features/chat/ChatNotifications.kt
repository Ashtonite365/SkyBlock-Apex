/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.chat

import kotlin.time.Duration.Companion.seconds
import net.minecraft.network.chat.Component
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.ProcessChatEvent
import dev.ashtonite365.apex.util.Alerts
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.TimeMark
import dev.ashtonite365.apex.events.TickEvent
import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.ManagedConfig
import dev.ashtonite365.apex.util.runsOnClick

object ChatNotifications {
	@Config
	object TConfig : ManagedConfig("chat-notifications", Category.CHAT) {

		val eggFound by toggle("egg-found") { true }

		val eggSharePrompt by toggle("egg-share-prompt") { false }

		val newRabbit by toggle("new-rabbit") { true }
		val duplicateRabbit by toggle("duplicate-rabbit") { false }

		val slayerMiniboss by toggle("slayer-miniboss") { true }

		val rareDye by toggle("rare-dye") { true }

		val timeTowerEnded by toggle("time-tower-ended") { false }

		val sound by toggle("sound") { true }

		val customRules by string("custom-rules") { "" }
	}

	sealed interface Hit { val title: String }
	data class Egg(val meal: String) : Hit { override val title get() = "§6$meal Egg found!" }
	data class Rabbit(val duplicate: Boolean, val name: String) : Hit {
		override val title get() = if (duplicate) "§7Duplicate: $name" else "§dNew rabbit: $name"
	}
	data class Miniboss(val name: String) : Hit { override val title get() = "§cMini-boss: $name" }
	data class Dye(val name: String) : Hit { override val title get() = "§d§l$name!" }
	data object TimeTowerEnded : Hit { override val title get() = "§eTime Tower ended" }
	data class Custom(override val title: String) : Hit

	private val EGG = Regex("^HOPPITY'S HUNT You found an? (?:Chocolate )?([\\p{L}]+(?: [\\p{L}]+)?) Egg\\b.*")

	private val RABBIT_NAME = Regex("^HOPPITY'S HUNT You found (.+?) \\(([A-Z ]+)\\)!$")

	private val RABBIT = Regex("^(NEW|DUPLICATE) RABBIT!.*")
	private val MINIBOSS = Regex("^SLAYER MINI-BOSS (.+?) has spawned!$")
	private val DYE = Regex("^(?:WOW! .*? found an? |(?:RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS) DROP! \\(?)(.+? Dye)\\b.*")
	private val TIME_TOWER = Regex("^.*Time Tower .*(?:ended|deactivated|expired).*", RegexOption.IGNORE_CASE)

	fun classify(line: String): Hit? {
		val t = line.trim()
		RABBIT_NAME.matchEntire(t)?.let { lastRabbit = "${it.groupValues[1]} (${it.groupValues[2]})"; return null }
		EGG.matchEntire(t)?.let { return Egg("Chocolate " + it.groupValues[1]) }
		RABBIT.matchEntire(t)?.let { return Rabbit(it.groupValues[1] == "DUPLICATE", lastRabbit ?: "Rabbit").also { lastRabbit = null } }
		MINIBOSS.matchEntire(t)?.let { return Miniboss(it.groupValues[1]) }
		DYE.matchEntire(t)?.let { return Dye(it.groupValues[1]) }
		if (TIME_TOWER.matches(t)) return TimeTowerEnded
		return null
	}

	private var lastRabbit: String? = null

	fun shareCommand(msg: String) = "/ac $msg"

	data class Rule(val pattern: Regex, val title: String)

	fun parseRules(text: String): List<Rule> = text.split(";;").mapNotNull { part ->
		val arrow = part.indexOf("=>")
		if (arrow < 0) return@mapNotNull null
		val pattern = part.substring(0, arrow).trim()
		val title = part.substring(arrow + 2).trim().replace('&', '§')
		if (pattern.isEmpty() || title.isEmpty()) return@mapNotNull null
		runCatching { Rule(Regex(pattern), title) }.getOrNull()
	}

	fun customHit(line: String, rules: List<Rule>): Custom? =
		rules.firstOrNull { it.pattern.containsMatchIn(line) }?.let { Custom(it.title) }

	fun enabled(hit: Hit): Boolean = when (hit) {
		is Egg -> TConfig.eggFound
		is Rabbit -> if (hit.duplicate) TConfig.duplicateRabbit else TConfig.newRabbit
		is Miniboss -> TConfig.slayerMiniboss
		is Dye -> TConfig.rareDye
		TimeTowerEnded -> TConfig.timeTowerEnded
		is Custom -> true
	}

	private var rulesText: String? = null
	private var rules: List<Rule> = emptyList()

	@Subscribe
	fun onChat(event: ProcessChatEvent) {
		val line = event.bareText
		val hit = classify(line) ?: run {
			val text = TConfig.customRules
			if (text != rulesText) { rulesText = text; rules = parseRules(text) }
			customHit(line, rules)
		} ?: return
		if (!enabled(hit)) return

		if (Client.screen != null) { pending += hit to TimeMark.now(); return }
		fire(hit)
	}

	private val pending = ArrayDeque<Pair<Hit, TimeMark>>()

	@Subscribe
	fun onTick(event: TickEvent) {
		if (pending.isEmpty() || Client.screen != null) return
		val (hit, at) = pending.removeFirst()
		if (at.passedTime() < 30.seconds) fire(hit)
	}

	private fun fire(hit: Hit) {
		Alerts.show(Component.literal(hit.title), if (hit is Dye) 4.seconds else 2.seconds, sound = TConfig.sound)
		if (hit is Egg && TConfig.eggSharePrompt) {
			val p = Client.player ?: return
			val msg = "Found a ${hit.meal} Egg at ${p.blockX} ${p.blockY} ${p.blockZ}"
			Client.showChat(Component.literal("§e[SkyBlock Apex] §a[Click to share in all chat: $msg]").runsOnClick(shareCommand(msg)))
		}
	}
}
