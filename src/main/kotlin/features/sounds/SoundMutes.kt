// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.features.sounds

import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.events.SoundReceiveEvent
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.SkyBlockIsland
import dev.ashtonite365.apex.util.SkyBlockSession
import dev.ashtonite365.apex.util.data.Config
import dev.ashtonite365.apex.util.data.ManagedConfig
import dev.ashtonite365.apex.util.mc.view
import dev.ashtonite365.apex.util.repoItemId

object SoundMutes {
	@Config
	object TConfig : ManagedConfig("sounds", Category.MISC) {
		val muteVacuumSound by toggle("mute-vacuum-sound") { false }
	}

	data class Ctx(val island: SkyBlockIsland?, val heldItemId: String?)

	data class Entry(val option: String, val label: String, val sounds: Set<String>, val enabled: () -> Boolean,
			val extra: (Ctx) -> Boolean = { true }) {
		fun mutes(soundId: String, ctx: Ctx): Boolean = enabled() && soundId in sounds && extra(ctx)
	}

	fun isVacuum(id: String?): Boolean = id != null && id.contains("VACUUM")

	val VACUUM = Entry("sounds.mute-vacuum-sound", "Mute vacuum sound", setOf("minecraft:entity.wither.shoot"),
		{ TConfig.muteVacuumSound }) { it.island == SkyBlockIsland.GARDEN && isVacuum(it.heldItemId) }

	val entries: MutableList<Entry> = mutableListOf(VACUUM)
	fun register(e: Entry) { entries += e }

	val MOVED = listOf(
		"composter.no-more-noises", "dungeon-tweaks.mute-secret-sounds", "fishing-helper.mute-banshee",
		"galatea.mute-phantoms", "foraging-extras.mute-fusion-machine", "foraging-extras.mute-tree-breaking",
		"diana.mute-bugged-spade", "rift-dreadfarm.mute-berberis", "misc-extras.muted-sounds",
	)

	@Subscribe
	fun onSound(event: SoundReceiveEvent) {
		if (entries.none { it.enabled() }) return
		val id = event.sound.value().location().toString()
		val ctx = Ctx(SkyBlockSession.skyblockIsland, Client.player?.mainHandItem?.view()?.repoItemId?.skyblockId)
		if (entries.any { it.mutes(id, ctx) }) event.cancel()
	}
}
