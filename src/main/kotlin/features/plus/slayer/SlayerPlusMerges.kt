// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.plus.slayer

import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.serializer
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Inventory
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.AllowChatEvent
import dev.ashtonite365.apex.events.ProcessChatEvent
import dev.ashtonite365.apex.events.SlotRenderEvents
import dev.ashtonite365.apex.events.TickEvent
import dev.ashtonite365.apex.events.WorldReadyEvent
import dev.ashtonite365.apex.events.WorldRenderLastEvent
import dev.ashtonite365.apex.features.menus.bank.BankParser
import dev.ashtonite365.apex.features.plus.fishing.PlusInventoryGains
import dev.ashtonite365.apex.features.skills.SlayerOverlay
import dev.ashtonite365.apex.features.skills.SlayerOverlay.TConfig
import dev.ashtonite365.apex.repo.ItemNameLookup
import dev.ashtonite365.apex.util.Alerts
import dev.ashtonite365.apex.util.ApexFormatters
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.ScoreboardUtil
import dev.ashtonite365.apex.util.TimeMark
import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.DataHolder
import dev.ashtonite365.apex.util.mc.view
import dev.ashtonite365.apex.util.mc.loreAccordingToNbt
import dev.ashtonite365.apex.util.render.WorldDraw
import dev.ashtonite365.apex.util.plus.ProfitTracker
import dev.ashtonite365.apex.util.bareText

object SlayerPlusMerges {

	@Serializable
	data class ProfitStore(val bosses: MutableMap<String, ProfitTracker.Data> = linkedMapOf())

	object ProfitStoreSerializer : JsonTransformingSerializer<ProfitStore>(ProfitStore.serializer()) {
		override fun transformDeserialize(element: JsonElement): JsonElement {
			val obj = element as? JsonObject ?: return element
			if ("bosses" in obj) return obj
			return JsonObject(mapOf("bosses" to JsonObject(mapOf("Legacy" to obj))))
		}
	}

	@Config
	object ProfitData : DataHolder<ProfitStore>(ProfitStoreSerializer, "slayer-profit", { ProfitStore() })

	private val trackers = HashMap<String, ProfitTracker>()
	private val inventoryGains = PlusInventoryGains()
	private var lastPurse: Double? = null

	private var graceBoss: String? = null
	private var graceUntil = TimeMark.farPast()
	private val GRACE = 15.seconds

	private val countedFromInv = HashSet<String>()

	fun trackerFor(boss: String): ProfitTracker {
		val key = SlayerProfitLogic.bossKey(boss)
		return trackers.getOrPut(key) {
			ProfitTracker(
				"Slayer Profit §7($key)",
				{ ProfitData.data.bosses.getOrPut(key) { ProfitTracker.Data() } },
				onChange = { ProfitData.markDirty() },
			)
		}
	}

	fun activeBoss(): String? = SlayerOverlay.questName?.let(SlayerProfitLogic::bossKey)
		?: graceBoss?.takeIf { graceUntil.passedTime() < GRACE }

	val profit: ProfitTracker
		get() = trackerFor(activeBoss() ?: "Unknown")

	private object Run {
		var startedAt: TimeMark? = null
		var bossAt: TimeMark? = null
		var killedAt = TimeMark.farPast()
		var previousXp: Double? = null

		var pace = 0.0
		var soonShown = false

		fun endQuest() {
			startedAt = null
			bossAt = null
		}

		fun sample(xp: Double) {
			val before = previousXp
			previousXp = xp
			if (before == null || xp <= before) return
			val gained = xp - before
			pace = if (pace == 0.0) gained else 0.8 * pace + 0.2 * gained
		}
	}

	private val tracking get() = TConfig.itemProfitTracker && activeBoss() != null

	@Subscribe
	fun onChat(event: ProcessChatEvent) {
		val text = event.bareText.trim()
		if (text == "SLAYER QUEST STARTED!") {
			Run.startedAt = TimeMark.now()
			Run.soonShown = false
			Run.previousXp = null
			countedFromInv.clear()
			inventoryGains.reset()
			lastPurse = null
		} else if (text == "SLAYER QUEST COMPLETE!" || text == "NICE! SLAYER BOSS SLAIN!") {
			questFinished()
		} else if (text == "SLAYER QUEST FAILED!") {
			if (TConfig.questWarning) Alerts.show(Component.literal("§eNew Slayer Quest! §7(the old one has failed)"))
			beginGrace()
			Run.endQuest()
		}
		if (!tracking) return
		val loot = SlayerProfitLogic.parseLoot(text) ?: return
		val boss = activeBoss() ?: return

		val item = ItemNameLookup.guessItemByName(loot.second, false) ?: return
		val id = item.skyblockId
		if (id in countedFromInv) return
		trackerFor(boss).addItem(id, loot.first)
	}

	private fun beginGrace() {
		val boss = SlayerOverlay.questName?.let(SlayerProfitLogic::bossKey) ?: activeBoss()
		if (boss != null) {
			graceBoss = boss
			graceUntil = TimeMark.now()
		}
	}

	private fun questFinished() {
		Run.killedAt = TimeMark.now()
		beginGrace()
		if (tracking) trackerFor(activeBoss()!!).addEvent()
		if (TConfig.timeMessages) {
			val who = SlayerOverlay.questName ?: "the boss"
			Run.bossAt?.let { say("§eIt took §b${ApexFormatters.timespanText(it.passedTime())}§e to kill $who") }
			Run.startedAt?.let { say("§eSlayer quest took §b${ApexFormatters.timespanText(it.passedTime())}§e to complete.") }
		}
		Run.endQuest()
	}

	private fun say(text: String) = Client.showChat(Component.literal(text))

	@Subscribe
	fun onChatHide(event: AllowChatEvent) {
		if (!TConfig.hideRngMeterChat) return
		if (PlusSlayerLogic.rngMeterChat.matches(event.bareText)) event.cancel()
	}

	@Subscribe
	fun onTick(event: TickEvent) {
		if (event.tickCount % 10 == 0) {
			val line = SlayerOverlay.progress
			if (Run.bossAt == null && line == "Slay the boss!") Run.bossAt = TimeMark.now()
			val progress = line?.let { PlusSlayerLogic.parseProgress(it) }
			if (progress != null) {
				Run.sample(progress.first)
				if (TConfig.bossSpawnSoon && !Run.soonShown && progress.first / progress.second * 100 >= TConfig.bossSpawnSoonPercent) {
					Run.soonShown = true
					Alerts.show(Component.literal("§eSlayer boss soon!"))
				}
			}
		}
		if (!TConfig.itemProfitTracker) {
			inventoryGains.reset()
			lastPurse = null
			return
		}
		val boss = activeBoss()
		if (boss == null) {
			inventoryGains.reset()
			lastPurse = null
			countedFromInv.clear()
			return
		}
		val tracker = trackerFor(boss)
		for ((id, amount) in inventoryGains.poll()) {
			tracker.addItem(id, amount)
			countedFromInv.add(id)
		}
		val purse = BankParser.purseFromSidebar(ScoreboardUtil.simplifiedScoreboardLines)
		SlayerProfitLogic.coinGain(lastPurse, purse)?.let { tracker.addCoins(it) }
		if (purse != null) lastPurse = purse
	}

	fun extraHudLines(lines: MutableList<Component>) {
		if (TConfig.remainingKills) killsLeftRow()?.let(lines::add)
		if (!TConfig.itemProfitTracker) return
		val boss = activeBoss() ?: return
		val tracker = trackerFor(boss)
		tracker.mode = when {
			TConfig.itemProfitTotal -> ProfitTracker.Mode.TOTAL
			else -> ProfitTracker.Mode.SESSION
		}
		lines += tracker.lines()
	}

	private fun killsLeftRow(): Component? {
		val (xp, needed) = SlayerOverlay.progress?.let { PlusSlayerLogic.parseProgress(it) } ?: return null
		val left = PlusSlayerLogic.remainingKills(xp, needed, Run.pace) ?: return null
		return Component.literal("§7Kills left: §e~$left")
	}

	@Subscribe
	fun onSlot(event: SlotRenderEvents.Before) {
		if (!TConfig.blockNotSpawnable) return
		val slot = event.slot
		if (slot.container is Inventory || Client.screenTitle != "Slayer") return
		val lore = slot.item.view().loreAccordingToNbt.map { it.bareText.trim() }
		if (!PlusSlayerLogic.isNotSpawnable(lore)) return
		event.context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xA0202020.toInt())
	}

	@Subscribe
	fun onRender(event: WorldRenderLastEvent) {
		val me = Client.player ?: return
		val world = Client.level ?: return
		val labelItems = TConfig.itemsOnGround && Run.killedAt.passedTime() < 15.seconds
		val boxMinis = TConfig.highlightMinibosses && SlayerOverlay.questName != null
		if (!(labelItems || boxMinis)) return
		WorldDraw.drawInWorld(event) {
			if (labelItems) {
				for (drop in world.getEntitiesOfClass(ItemEntity::class.java, me.boundingBox.inflate(12.0)) { true })
					text(drop.position().add(0.0, 0.8, 0.0), drop.item.hoverName)
			}
			if (boxMinis) {
				val stands = world.getEntitiesOfClass(ArmorStand::class.java, me.boundingBox.inflate(25.0)) { it.hasCustomName() }
				for (stand in stands) {
					val label = stand.customName?.bareText ?: continue
					if (!SlayerOverlay.minibosses.any { label.contains(it) }) continue
					val body = world.getEntitiesOfClass(LivingEntity::class.java, stand.boundingBox.inflate(1.0, 3.0, 1.0)) {
						it !== me && it !is ArmorStand
					}.minByOrNull { it.distanceToSqr(stand) } ?: continue
					box(body.boundingBox, 0x50FFAA00)
				}
			}
		}
	}

	fun shouldHide(entity: Entity): Boolean {
		if (SlayerOverlay.questName == null || !TConfig.hideMobNames) return false
		val label = (entity as? ArmorStand)?.customName?.bareText ?: return false
		return PlusSlayerLogic.isIrrelevantMobTag(label)
	}

	@Subscribe
	fun onWorld(event: WorldReadyEvent) {
		Run.previousXp = null
		inventoryGains.reset()
		lastPurse = null
		countedFromInv.clear()
		graceBoss = null
	}
}
