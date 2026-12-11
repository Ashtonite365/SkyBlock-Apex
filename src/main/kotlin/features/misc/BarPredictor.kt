// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.misc

import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.TickEvent
import dev.ashtonite365.apex.events.UseItemEvent
import dev.ashtonite365.apex.features.combat.AbilityCooldowns
import dev.ashtonite365.apex.repo.mobs.MobIndex
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.SkyBlockSession
import dev.ashtonite365.apex.util.bareText
import dev.ashtonite365.apex.util.mc.TabListReader
import dev.ashtonite365.apex.util.mc.view
import dev.ashtonite365.apex.util.mc.loreAccordingToNbt
import dev.ashtonite365.apex.util.repoItemId
import dev.ashtonite365.apex.util.skyblock.AbilityUtils
import dev.ashtonite365.apex.util.skyblock.DungeonUtil
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.time.LocalDate
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.LivingEntity

object BarPredictor {
	val mana = ResourcePredictor(cutAboveMax = true)

	val manaCosts = AbilityCostCache().also { c -> runCatching { costsFile().takeIf { Files.exists(it) }?.let { c.loadLines(Files.readAllLines(it)) } } }
	private fun costsFile() = FabricLoader.getInstance().configDir.resolve("apex/mana-costs.tsv")
	private fun saveCosts() = runCatching {

		val f = costsFile(); val bytes = manaCosts.toLines().joinToString("") { "$it\n" }.toByteArray()
		writer.submit { Files.createDirectories(f.parent); Files.write(f, bytes) }
	}

	private val writer = dev.ashtonite365.apex.util.perf.BackgroundAppender("Apex-BarPredict-Writer")

	val hitDamage = AbilityCostCache()
	private var pendingHitKey: String? = null
	private var pendingCostKey: Pair<String, Int?>? = null
	val health = ResourcePredictor()
	private var healthRegen = BarFormulas.BASE_HEALTH_REGEN
	private var healthRegenFromTab = false
	private var trueDefense: Int? = null
	private var deployable = 1.0
	private var lastHurtTime = 0
	private const val HIT_REACH = 4.0

	private val EXCLUDED_MODES = setOf("kuudra", "rift", "garden", "dungeon")

	private fun enabled() = StatBars.TConfig.enabled && StatBars.TConfig.predictBars && SkyBlockSession.inSkyBlock

	fun onActionBar(hp: Int?, maxHp: Int?, mp: Int?, maxMp: Int?) {
		val now = System.currentTimeMillis()
		val lines = mutableListOf<String>()
		mana.runBehind = StatBars.TConfig.runOneStepBehind; health.runBehind = StatBars.TConfig.runOneStepBehind
		if (hp != null) {
			health.advance(now, healthRate())
			val r = health.onServer(hp, maxHp, now)
			lines += BarPredictLog.reading(now, "health", r) + " max=${health.max ?: "-"} tabHR=${if (healthRegenFromTab) healthRegen else "-"} perStep=${"%.2f".format(java.util.Locale.ROOT, healthRate())}"
			if (r.accepted) {
				val drop = health.takeObservedDrop()
				pendingHitKey?.let { key -> if (drop != null) hitDamage.learnAny(key, drop) }
				pendingHitKey = null
			}
		}
		if (mp != null) {
			mana.advance(now, manaRate())
			val r = mana.onServer(mp, maxMp, now)
			lines += BarPredictLog.reading(now, "mana", r) + " max=${mana.max ?: "-"} perStep=${"%.2f".format(java.util.Locale.ROOT, manaRate())} orb=$deployable"
			if (r.accepted) {
				val drop = mana.takeObservedDrop()
				pendingCostKey?.let { (key, lore) -> if (drop != null && manaCosts.learn(key, lore, drop)) saveCosts() }
				pendingCostKey = null
			}
		}
		log(lines)
	}

	private fun manaRate() = mana.perStep(mana.max?.let { BarFormulas.manaRegenPerSecond(it, ManaModifiers.Regen(deployableMultiplier = deployable)) } ?: 0.0)
	private fun healthRate() = health.perStep(health.max?.let { BarFormulas.healthRegenPerSecond(it, healthRegen) } ?: 0.0)

	fun shown(s: StatBars.Stats): StatBars.Stats {
		if (!enabled()) return s
		val now = System.currentTimeMillis()
		mana.advance(now, manaRate()); health.advance(now, healthRate())
		val out = s.copy()
		mana.predicted?.let { out.mana = it.toInt() }
		health.predicted?.let { out.health = it.toInt() }
		return out
	}

	@Subscribe
	fun onUse(event: UseItemEvent) {
		if (!enabled() || event.hand != InteractionHand.MAIN_HAND) return
		val now = System.currentTimeMillis()
		val rate = manaRate()
		val from = mana.serverNow(now, rate) ?: return
		val item = event.item.view()
		val sneaking = event.playerEntity.isShiftKeyDown
		val loreLines = item.loreAccordingToNbt.map { it.bareText }
		val loreCost = ManaCost.loreCostFor(ManaCost.loreCosts(loreLines), left = false, sneaking = sneaking)
		val ability = AbilityCooldowns.pickAbility(AbilityUtils.abilitiesIn(item), sneaking)
		if (loreCost == null && ability == null) return
		val trigger = if (sneaking) ManaCost.Trigger.SNEAK_RIGHT else ManaCost.Trigger.RIGHT
		val key = ManaCost.key(item.repoItemId?.skyblockId ?: event.item.hoverName.string, trigger)

		val uw = ManaModifiers.ultimateWiseLevel(loreLines)
		val armor = listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
			.map { event.playerEntity.getItemBySlot(it).view().repoItemId?.skyblockId }
		val wise = ManaModifiers.wiseDragonSet(armor)
		val expected = if (loreCost != null) null else ManaModifiers.expectedCost(ability?.manaCost, uw, wise)
		val resolved = ManaCost.resolve(loreCost, manaCosts.known(key), expected)
		val cost = resolved?.first; val src = resolved?.second?.label ?: "-"
		val pendingBase = if (mana.pendingFrom != null) mana.predicted ?: from else from
		val after = ManaCost.afterUse(pendingBase, cost)
		log(listOf(BarPredictLog.event(now, "mana", "cast key=\"$key\" src=$src loreCost=${loreCost ?: "-"} lore=${ability?.manaCost} uw=$uw wiseDragon=$wise expected=$expected cost=$cost from=${"%.1f".format(java.util.Locale.ROOT, from)} pending=${mana.pendingFrom != null} ${if (after == null) "not-applied" else "applied"}")))
		if (after == null || cost == null) return
		pendingCostKey = key to (loreCost ?: ability?.manaCost)
		mana.applyLocal(cost.toDouble(), now, rate)
	}

	@Subscribe
	fun onTick(event: TickEvent) {
		repoMobTable.warmIfStale()
		if (!enabled()) { lastHurtTime = 0; return }
		val player = Client.player ?: return
		val now = System.currentTimeMillis()
		if (event.tickCount % 20 == 0) {
			val tab = TabListReader.currentSnapshot.body.map { it.bareText }

			val (hr, td) = tabParse[tab]
			healthRegenFromTab = hr != null
			healthRegen = hr ?: BarFormulas.BASE_HEALTH_REGEN
			trueDefense = td

			deployable = ManaModifiers.deployableMultiplier(dev.ashtonite365.apex.util.mc.NamedStands.within(player, event.tickCount, 18.0).map { it.text })
		}
		val hurt = player.hurtTime
		if (hurt > 0 && lastHurtTime == 0) onHurt(player, now)
		lastHurtTime = hurt
	}

	private fun tagOver(mob: LivingEntity, tags: List<ArmorStand>): String? =
		tags.filter { it.distanceToSqr(mob.x, it.y, mob.z) < 1.0 && it.y >= mob.y && it.y - mob.y < 4.0 }
			.minByOrNull { it.distanceToSqr(mob) }?.customName?.bareText?.takeIf { HitPrediction.mobName(it) != null }

	private val tabParse = dev.ashtonite365.apex.util.perf.SameInputCache<List<String>, Pair<Double?, Int?>> { tab ->
		BarFormulas.parseHealthRegen(tab) to BarFormulas.parseTrueDefense(tab)
	}

	internal val repoMobTable = RepoMobTable(source = { MobIndex.mobs }) { mobs ->
		mobs.values.map { e ->
			val f = e.stats.toMap()
			AttackerPick.RepoMob(e.plainName, e.render ?: e.fallbackEntity, e.location, HitPrediction.parseDamage(f["Damage"]),
				f.keys.firstOrNull { it.contains("True Damage", true) }?.let { HitPrediction.parseDamage(f[it]) })
		}
	}
	private val repoMobs: List<AttackerPick.RepoMob> get() = repoMobTable.get()

	private fun onHurt(player: net.minecraft.world.entity.player.Player, now: Long) {
		val level = player.level()
		val box = player.boundingBox.inflate(HIT_REACH)
		val mobs = level.getEntitiesOfClass(LivingEntity::class.java, box) { it is Enemy && it.isAlive }
		val tags = level.getEntitiesOfClass(ArmorStand::class.java, box.inflate(0.0, 4.0, 0.0)) { it.hasCustomName() }
		val island = SkyBlockSession.skyblockIsland?.serverMode
		val cands = mobs.map { m ->
			val look = m.getViewVector(1f); val to = player.eyePosition.subtract(m.eyePosition).normalize()
			AttackerPick.Candidate(
				id = m.id, distance = m.distanceTo(player).toDouble(), facing = look.dot(to) > 0.7, swinging = m.isSwinging,
				firedAtPlayer = false, lastHurtBy = player.lastHurtByMob === m,
				tagName = if (m.isInvisible) null else tagOver(m, tags),
				entityType = net.minecraft.world.entity.EntityType.getKey(m.type).path.split('_').joinToString("") { it.replaceFirstChar(Char::uppercase) },
				baby = m.isBaby, island = island)
		}
		val projectileOwner = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile::class.java, player.boundingBox.inflate(2.0)) { true }
			.mapNotNull { it.owner?.id }.toSet()
		val pick = AttackerPick.pick(cands.map { if (it.id in projectileOwner) it.copy(firedAtPlayer = true) else it }, repoMobs)
		val ctx = HitPrediction.Context(
			nearbyMobs = mobs.size,
			nametag = pick?.name,
			inDungeon = DungeonUtil.isInDungeonIsland,
			excludedArea = island?.lowercase() in EXCLUDED_MODES,
			environmental = player.isOnFire || player.isInLava || player.fallDistance > 3.0 || player.airSupply <= 0,
			defense = StatBars.stats.defence,
			trueDefense = trueDefense,
		)
		val (dmg, why) = HitPrediction.predict(ctx) { name ->
			val e = MobIndex.lookup(name, MobIndex.mobs) ?: return@predict null
			val facts = e.stats.toMap()
			val trueKey = facts.keys.firstOrNull { it.contains("True Damage", true) }
			HitPrediction.MobFacts(HitPrediction.parseDamage(facts["Damage"]), trueKey?.let { HitPrediction.parseDamage(facts[it]) })
		}
		val name = pick?.name?.let { HitPrediction.mobName(it) ?: it } ?: "-"
		val reason = pick?.reason ?: "no candidate"
		if (dmg != null) {
			val key = "$name|${ctx.defense}|${ctx.trueDefense}"
			val loss = hitDamage.known(key)?.toDouble() ?: dmg
			health.applyLocal(loss, now, healthRate())
			pendingHitKey = key
			log(listOf(BarPredictLog.event(now, "health", "hit mob=\"$name\" pick=\"$reason\" mobs=${mobs.size} def=${ctx.defense} td=${ctx.trueDefense} predicted=${"%.1f".format(java.util.Locale.ROOT, loss)}")))
		} else log(listOf(BarPredictLog.event(now, "health", "hit refused mob=\"$name\" pick=\"$reason\" mobs=${mobs.size} why=${why?.why}")))
	}

	private fun log(lines: List<String>) {
		if (!StatBars.TConfig.predictLog || lines.isEmpty()) return
		runCatching {

			val dir = FabricLoader.getInstance().configDir.resolve("apex/logs")
			val file = dir.resolve(BarPredictLog.fileName(LocalDate.now()))
			val bytes = lines.joinToString("") { "$it\n" }.toByteArray()
			writer.submit {
				Files.createDirectories(dir)
				Files.write(file, bytes, StandardOpenOption.CREATE, StandardOpenOption.APPEND)
			}
		}
	}
}
