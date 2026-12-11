// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.events.hoppity

import com.mojang.authlib.minecraft.MinecraftProfileTexture
import com.mojang.authlib.properties.Property
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.ProcessChatEvent
import dev.ashtonite365.apex.events.SkyblockServerUpdateEvent
import dev.ashtonite365.apex.events.TickEvent
import dev.ashtonite365.apex.events.WorldRenderLastEvent
import dev.ashtonite365.apex.features.world.BlockPathPlanner
import dev.ashtonite365.apex.gui.config.RiskLevel
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.SkyBlockSession
import dev.ashtonite365.apex.util.bareText
import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.DataHolder
import dev.ashtonite365.apex.util.data.ManagedConfig
import dev.ashtonite365.apex.util.mc.readTexturesProperty
import dev.ashtonite365.apex.util.render.WaypointType
import dev.ashtonite365.apex.util.render.WorldDraw.Companion.drawInWorld
import io.github.notenoughupdates.moulconfig.ChromaColour
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.entity.SkullBlockEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

object EggScan {
	@Config
	object TConfig : ManagedConfig("hoppity-egg-scan", Category.EVENTS) {
		val enabled by riskyToggle("enabled", RiskLevel.RISKY)
		val colour by colour("colour") { ChromaColour.fromStaticRGB(255, 170, 0, 160) }
		val throughWalls by toggle("through-walls") { true }
		val beaconBeams by toggle("beacon-beams") { true }
		val maxDistance by integer("max-distance", 16, 512) { 160 }
		val hideFound by toggle("hide-found") { true }
		val hideWithin by integer("hide-within", 0, 16) { 3 }
		val showPath by toggle("line-to-nearest") { false }
		val lineColour by colour("line-colour") { ChromaColour.fromStaticRGB(255, 200, 60, 255) }
	}

	@Serializable
	data class Learned(val kinds: MutableMap<String, String> = mutableMapOf())

	@Config
	object Store : DataHolder<Learned>(serializer(), "hoppity-egg-textures", { Learned() })

	data class Egg(val pos: BlockPos, val kind: String)

	private val FOUND = Regex("^HOPPITY'S HUNT You found an? (?:Chocolate )?(Breakfast|Brunch|Lunch|Déjeuner|Dinner|Supper) Egg\\b.*")

	private val ALREADY = Regex("^You have already collected this (?:Chocolate )?(Breakfast|Brunch|Lunch|Déjeuner|Dinner|Supper) Egg!.*")

	const val FOUND_REACH = 6.0

	fun foundKind(line: String): String? = (FOUND.find(line.trim()) ?: ALREADY.find(line.trim()))?.groupValues?.get(1)

	val KNOWN_HEADS = mapOf(
		"a49333d85b8a315d0336eb2df37d8a714ca24c51b8c6074f1b5b927deb516c24" to "Breakfast/Brunch",
		"7ae6d2d31d8167bcaf95293b68a4acd872d66e751db5a34f2cbc6766a0356d0a" to "Lunch/Déjeuner",
		"e5e36165819fd2850f98552edcd763ff986313119283c126ace0c4cc495e76a8" to "Dinner/Supper",
	)

	const val MAX_MARKS = 20
	private val APPEARED = Regex("^HOPPITY'S HUNT .*?(?:Chocolate )?(Breakfast|Brunch|Lunch|Déjeuner|Dinner|Supper) Egg\\b.*appeared.*")

	fun appearedKind(line: String): String? = APPEARED.find(line.trim())?.groupValues?.get(1)

	fun exactKind(pair: String, active: Set<String>): String {
		val both = pair.split('/'); if (both.size != 2) return pair
		val on = both.filter { it in active }
		return if (on.size == 1) on[0] else pair
	}

	fun classify(hash: String?, learned: Map<String, String>): String? = hash?.let { KNOWN_HEADS[it] ?: learned[it] }

	fun label(kind: String): String = when (kind) {
		"Breakfast", "Brunch" -> "Breakfast/Brunch"
		"Lunch", "Déjeuner" -> "Lunch/Déjeuner"
		"Dinner", "Supper" -> "Dinner/Supper"
		else -> kind
	}

	fun skinHash(texturesValue: String): String? =
		readTexturesProperty(Property("textures", texturesValue))?.byKind?.get(MinecraftProfileTexture.Type.SKIN)
			?.link?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

	fun visible(eggs: List<Egg>, found: Set<BlockPos>, player: Vec3, hideFound: Boolean, hideWithin: Int, maxDistance: Int): List<Egg> =
		eggs.filter { e ->
			val d = Vec3.atCenterOf(e.pos).distanceTo(player)
			!(hideFound && e.pos in found) && d > hideWithin && d <= maxDistance
		}

	fun route(start: Vec3, eggs: List<Egg>): List<Egg> {
		val left = eggs.toMutableList(); val out = mutableListOf<Egg>(); var at = start
		while (left.isNotEmpty()) {
			val next = left.minBy { Vec3.atCenterOf(it.pos).distanceToSqr(at) }
			left.remove(next); out += next; at = Vec3.atCenterOf(next.pos)
		}
		return out
	}

	fun nearestHead(heads: List<Pair<BlockPos, String?>>, player: Vec3): Pair<BlockPos, String?>? =
		heads.minByOrNull { Vec3.atCenterOf(it.first).distanceToSqr(player) }
			?.takeIf { Vec3.atCenterOf(it.first).distanceTo(player) <= FOUND_REACH }

	private val planner = BlockPathPlanner(
		nodeCap = 20_000, maxDist = 96, replanDistSq = 9.0, minTicksBetween = 0,
		cellsPerTick = Int.MAX_VALUE, straightFallback = true, keepLastFound = false,
		margin = 8, maxSpan = 193, maxVolume = 2_000_000, goalRadius = 3.0, goalUp = 4, goalSight = true,
	)
	private var eggs = listOf<Egg>()
	private var shown = listOf<Egg>()
	private val found = mutableSetOf<BlockPos>()
	private var tick = 0

	private fun active() = TConfig.enabled && SkyBlockSession.inSkyBlock

	data class Head(val pos: BlockPos, val raw: String?, val invisible: Boolean, val smallOrMarker: Boolean)

	val textures = EggTextureCache(::skinHash)

	private val skulls = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<SkullBlockEntity, Boolean>())

	private fun rawTexture(stack: net.minecraft.world.item.ItemStack): String? {
		if (stack.item != Items.PLAYER_HEAD) return null
		return stack.get(net.minecraft.core.component.DataComponents.PROFILE)?.partialProfile()?.properties()?.get("textures")
			?.firstOrNull()?.value()?.takeIf { it.isNotBlank() }
	}

	private fun rawTexture(be: SkullBlockEntity): String? = be.ownerProfile?.partialProfile()?.properties()?.get("textures")?.firstOrNull()?.value()

	private fun scanHeads(): List<Head> {
		val level = Client.level ?: return emptyList()
		val player = Client.player ?: return emptyList()
		val maxSq = TConfig.maxDistance.toDouble().let { it * it }
		val out = ArrayList<Head>()
		stands = 0
		for (s in level.entitiesForRendering()) {
			if (s !is ArmorStand || s.distanceToSqr(player) > maxSq) continue
			stands++
			var stack = s.getItemBySlot(EquipmentSlot.HEAD)
			if (stack.item != Items.PLAYER_HEAD) stack = s.getItemBySlot(EquipmentSlot.MAINHAND)
			if (stack.item != Items.PLAYER_HEAD) stack = s.getItemBySlot(EquipmentSlot.OFFHAND)
			if (stack.item != Items.PLAYER_HEAD) continue
			out += Head(BlockPos.containing(s.x, s.y + s.eyeHeight, s.z), rawTexture(stack), s.isInvisible, s.isSmall || s.isMarker)
		}
		val r = (TConfig.maxDistance / 16).coerceIn(1, 8)
		val cx = player.blockPosition().x shr 4; val cz = player.blockPosition().z shr 4
		val at = player.position()
		val it = skulls.iterator()
		while (it.hasNext()) {
			val be = it.next()
			if (be.isRemoved || be.level !== level) { it.remove(); continue }
			val p = be.blockPos
			if (kotlin.math.abs((p.x shr 4) - cx) > r || kotlin.math.abs((p.z shr 4) - cz) > r) continue
			if (p.distToCenterSqr(at) > maxSq) continue
			out += Head(p, rawTexture(be), true, true)
		}
		return out
	}

	@Subscribe
	fun onInit(event: dev.ashtonite365.apex.events.ClientInitEvent) {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_LOAD.register { _, chunk ->
			for (be in chunk.blockEntities.values) if (be is SkullBlockEntity) skulls += be
		}
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_UNLOAD.register { _, chunk ->
			for (be in chunk.blockEntities.values) if (be is SkullBlockEntity) skulls -= be
		}
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register { be, _ -> if (be is SkullBlockEntity) skulls += be }
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register { be, _ -> if (be is SkullBlockEntity) skulls -= be }
	}

	private var stands = 0
	private val activeKinds = mutableSetOf<String>()
	private val log = org.slf4j.LoggerFactory.getLogger("Apex/ApexEggScan")
	private var lastLog: String? = null
	private fun heads(): List<Pair<BlockPos, String?>> = scanHeads().map { it.pos to textures.hashOf(it.raw) }

	private fun scan(player: net.minecraft.world.entity.player.Player) {
		val kinds = if (Store.isLoaded) Store.data.kinds else emptyMap()
		val heads = scanHeads()
		val at = player.position()
		val picked = ArrayList<Egg>()
		val seen = HashSet<BlockPos>()
		for (h in heads) {
			val kind = textures.kindOf(h.raw, kinds) ?: continue
			if (seen.add(h.pos)) picked += Egg(h.pos, exactKind(kind, activeKinds))
		}
		picked.sortBy { e -> at.distanceToSqr(Vec3.atCenterOf(e.pos)) }
		eggs = if (picked.size > MAX_MARKS) picked.subList(0, MAX_MARKS).toList() else picked
		if (dev.ashtonite365.apex.Apex.DEBUG) {
			val line = "stands=$stands heads=${heads.size} eggs=${eggs.size} learned=${kinds.size} decoded=${textures.size}"
			if (line != lastLog) { lastLog = line; log.info("[ApexEggScan] {}", line) }
		}
	}

	@Subscribe
	fun onTick(event: TickEvent) {
		if (!active()) { eggs = emptyList(); shown = emptyList(); planner.clear(); return }
		val player = Client.player ?: return
		if (tick++ % 10 == 0) {
			if (dev.ashtonite365.apex.features.debug.ApexWorkTimer.armed) {
				val t0 = System.nanoTime()
				scan(player)
				dev.ashtonite365.apex.features.debug.ApexWorkTimer.add("EggScan:scan", System.nanoTime() - t0)
			} else scan(player)
		}
		shown = visible(eggs, found, player.position(), TConfig.hideFound, TConfig.hideWithin, TConfig.maxDistance)
		val level = Client.level
		val first = route(player.position(), shown).firstOrNull()
		if (!TConfig.showPath || first == null || level == null) planner.clear()
		else planner.update(player.blockPosition(), first.pos, BlockPathPlanner.MinecraftSource(level), level.minY, level.maxY)
	}

	@Subscribe
	fun onChat(event: ProcessChatEvent) {
		if (!active()) return
		val text = event.text.bareText
		appearedKind(text)?.let { activeKinds += it; return }
		val kind = foundKind(text) ?: return
		activeKinds -= kind
		val player = Client.player ?: return
		val (pos, hash) = nearestHead(heads(), player.position()) ?: return
		found += pos
		if (hash != null && Store.isLoaded && hash !in KNOWN_HEADS && Store.data.kinds[hash] != label(kind)) { Store.data.kinds[hash] = label(kind); Store.markDirty(); textures.learnedChanged() }
	}

	@Subscribe
	fun onIsland(event: SkyblockServerUpdateEvent) { found.clear(); planner.clear(); textures.clear() }

	private fun halfStrength(argb: Int): Int = (argb ushr 1) and 0x7F7F7F7F

	@Subscribe
	fun onRender(event: WorldRenderLastEvent) {
		if (!active() || shown.isEmpty()) return
		val player = Client.player ?: return
		drawInWorld(event, WaypointType.TEMPORARY) {
			depthTest = !TConfig.throughWalls
			val c = TConfig.colour.getEffectiveColourRGB()
			for (e in shown) {
				val p = e.pos
				if (TConfig.beaconBeams) box(AABB(p.x + 0.3, p.y.toDouble(), p.z + 0.3, p.x + 0.7, p.y + 256.0, p.z + 0.7), c)
				else box(AABB(p), c)
				val d = Vec3.atCenterOf(p).distanceTo(player.position())
				text(Vec3.atCenterOf(p).add(0.0, 1.0, 0.0), Component.literal("§6${e.kind} Egg"), Component.literal("§7${d.toInt()}m"))
			}
			if (TConfig.showPath) {
				val order = route(player.position(), shown)
				val lc = TConfig.lineColour.getEffectiveColourRGB()
				planner.result?.takeIf { it.points.size >= 2 }?.let { line(it.points, if (it.found) lc else halfStrength(lc), 3f) }

				if (order.size >= 2) line(order.map { Vec3.atCenterOf(it.pos) }, halfStrength(lc), 2f)
			}
		}
	}
}
