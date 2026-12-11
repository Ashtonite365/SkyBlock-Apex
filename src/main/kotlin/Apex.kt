// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex

import com.google.gson.Gson
import com.mojang.brigadier.CommandDispatcher
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.api.Version
import net.minecraft.commands.CommandBuildContext
import net.minecraft.resources.Identifier
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import dev.ashtonite365.apex.commands.registerApexCommand
import dev.ashtonite365.apex.events.ClientInitEvent
import dev.ashtonite365.apex.events.ClientStartedEvent
import dev.ashtonite365.apex.events.CommandEvent
import dev.ashtonite365.apex.events.ItemTooltipEvent
import dev.ashtonite365.apex.events.ScreenRenderPostEvent
import dev.ashtonite365.apex.events.TickEvent
import dev.ashtonite365.apex.events.registration.registerApexEvents
import dev.ashtonite365.apex.features.debug.FrameProfiler
import dev.ashtonite365.apex.features.debug.FrameProfilerHooks
import dev.ashtonite365.apex.features.menus.ApexInventoryButton
import dev.ashtonite365.apex.features.menus.DropdownLayer
import dev.ashtonite365.apex.features.menus.VanillaStyleDropdown
import dev.ashtonite365.apex.features.menus.style.ScreenTransitions
import dev.ashtonite365.apex.features.misc.DownloadedHypixelPack
import dev.ashtonite365.apex.gui.config.storage.ApexConfigLoader
import dev.ashtonite365.apex.gui.hud.editor.HudEditors
import dev.ashtonite365.apex.impl.v1.ApexAPIImpl
import dev.ashtonite365.apex.init.BootClock
import dev.ashtonite365.apex.modules.ModuleManager
import dev.ashtonite365.apex.repo.HypixelStaticData
import dev.ashtonite365.apex.repo.RepoManager
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.SkyBlockSession
import dev.ashtonite365.apex.util.data.LegacyDataMigration
import dev.ashtonite365.apex.util.mc.StartupStage
import dev.ashtonite365.apex.util.render.ApexRenderSystem
import dev.ashtonite365.apex.util.render.SidePanel
import dev.ashtonite365.apex.util.trail.TrailInstall

object Apex {
	const val MOD_ID = "apex"

	@JvmField
	val DEBUG: Boolean = java.lang.Boolean.getBoolean("apex.debug")

	val DATA_DIR: Path = Path.of(".apex").also { dir ->
		LegacyDataMigration.runOnce(log = { LogManager.getLogger("Apex").info(it) })
		Files.createDirectories(dir)
	}

	val logger: Logger = LogManager.getLogger("Apex")

	val modContainer: ModContainer by lazy { FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow() }
	val version: Version by lazy { modContainer.metadata.version }

	private const val STOCK_INDENT = "    "

	@OptIn(ExperimentalSerializationApi::class)
	val json: Json = Json {
		isLenient = true
		allowComments = true
		allowTrailingComma = true
		ignoreUnknownKeys = true
		encodeDefaults = true
		prettyPrint = DEBUG
		prettyPrintIndent = if (DEBUG) "\t" else STOCK_INDENT
	}

	@OptIn(ExperimentalSerializationApi::class)
	val twoSpaceJson: Json by lazy { Json(json) { prettyPrint = true; prettyPrintIndent = "  " } }

	@OptIn(ExperimentalSerializationApi::class)
	val tightJson: Json by lazy { Json(json) { prettyPrint = false; prettyPrintIndent = STOCK_INDENT; explicitNulls = false } }

	val gson: Gson by lazy { Gson() }

	val globalJob: Job = Job()

	val coroutineScope = CoroutineScope(SupervisorJob(globalJob) + CoroutineName("Apex") +
		CoroutineExceptionHandler { ctx, error ->
			logger.warn("Exception in a coroutine ${ctx[CoroutineName]?.name ?: "(unnamed)"}: ${error.message}", error)
		})

	@JvmStatic
	fun startCommon() {
		logger.info("SkyBlock Apex ${runCatching { version.friendlyString }.getOrDefault("?")} initialising")
	}

	@JvmStatic
	fun startClient() {
		val clock = BootClock()
		for ((label, action) in startupPlan()) clock.time(label) {
			try {
				action()
			} catch (failure: Throwable) {
				logger.error("Start-up step \"$label\" failed", failure)
			}
		}
		clock.publish(logger)
	}

	private fun startupPlan(): List<Pair<String, () -> Unit>> = listOf(
		"error trail" to { TrailInstall.install(Path.of("logs", "apex-trail")) },
		"init level" to { StartupStage.advanceTo(StartupStage.MC_INIT) },
		"feature subscriptions" to { ModuleManager.boot() },
		"config" to { ApexConfigLoader.loadConfig() },
		"modules" to { ModuleManager.afterConfigLoad() },
		"tick bridge" to ::bridgeTicks,
		"repo" to { RepoManager.initialize() },
		"skyblock data" to { SkyBlockSession.init() },
		"static data loop" to { HypixelStaticData.spawnDataCollectionLoop() },
		"client commands" to { ClientCommandRegistrationCallback.EVENT.register(::commandsArriving) },
		"hud editors" to { HudEditors.install() },
		"started bridge" to { ClientLifecycleEvents.CLIENT_STARTED.register { ClientStartedEvent.publish(ClientStartedEvent()) } },
		"stopping hook" to {
			ClientLifecycleEvents.CLIENT_STOPPING.register {
				logger.info("Shutting down coroutines")
				globalJob.cancel()
			}
		},
		"generated event registrations" to { registerApexEvents() },
		"api extensions" to { ApexAPIImpl.loadExtensions() },
		"tooltip bridge" to {
			ItemTooltipCallback.EVENT.register { stack, ctx, kind, lines ->
				if (ItemTooltipEvent.hasHandlers)
					FrameProfiler.time(FrameProfiler.Phase.TOOLTIP) { ItemTooltipEvent.publish(ItemTooltipEvent(stack, ctx, kind, lines)) }
			}
		},
		"screen render hook" to ::wireScreens,
		"client init event" to { ClientInitEvent.publish(ClientInitEvent()) },
		"downloaded hypixel pack" to { DownloadedHypixelPack.start() },
		"render system" to { ApexRenderSystem.install() },
	)

	private fun commandsArriving(dispatcher: CommandDispatcher<FabricClientCommandSource>, ctx: CommandBuildContext) {
		registerApexCommand(dispatcher, ctx)
		CommandEvent.publish(CommandEvent(dispatcher, ctx, Client.connection?.commands))
	}

	private fun bridgeTicks() {
		var tick = 0
		ClientTickEvents.END_CLIENT_TICK.register { TickEvent.publish(TickEvent(tick++)) }
	}

	private fun wireScreens() {
		ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
			runCatching { ApexInventoryButton.install(screen) }
			runCatching { VanillaStyleDropdown.install(screen) }
			ScreenEvents.remove(screen).register { ScreenTransitions.removed() }
			ScreenEvents.beforeExtract(screen).register { _, _, _, _, _ -> FrameProfilerHooks.screenStart() }

			val afterDraw = ScreenEvents.afterExtract(screen)
			afterDraw.addPhaseOrdering(DropdownLayer.PHASE, Event.DEFAULT_PHASE)
			afterDraw.register(DropdownLayer.PHASE, ScreenEvents.AfterExtract { shown, gfx, mx, my, delta ->
				DropdownLayer.runApexPass({
					SidePanel.beginFrame(shown)
					ScreenRenderPostEvent.publish(ScreenRenderPostEvent(shown, mx, my, delta, gfx))
					SidePanel.endFrame()
				}, { DropdownLayer.draw(shown, gfx, mx, my) })
				FrameProfilerHooks.screenEnd(gfx)
			})
		}
	}

	@JvmStatic
	fun identifier(location: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, location)

	@OptIn(ExperimentalSerializationApi::class)
	inline fun <reified T : Any> tryDecodeJsonFromStream(stream: InputStream): Result<T> =
		runCatching { json.decodeFromStream<T>(stream) }
}
