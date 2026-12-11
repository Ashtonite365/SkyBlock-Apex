
package dev.ashtonite365.apex.features.debug

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import dev.ashtonite365.apex.Apex
import dev.ashtonite365.apex.annotations.Subscribe
import dev.ashtonite365.apex.commands.RestArgumentType
import dev.ashtonite365.apex.commands.onArgument
import dev.ashtonite365.apex.commands.get
import dev.ashtonite365.apex.commands.onLiteral
import dev.ashtonite365.apex.commands.onRun
import dev.ashtonite365.apex.events.CommandEvent
import dev.ashtonite365.apex.util.Client
import dev.ashtonite365.apex.util.data.ManagedConfig

object FrameProfilerHooks {
	private var screenStartedAt = 0L

	@JvmStatic
	fun screenStart() {
		screenStartedAt = if (FrameProfiler.enabled) System.nanoTime() else 0L
	}

	@JvmStatic
	fun screenEnd(ctx: GuiGraphicsExtractor) {
		if (!FrameProfiler.enabled) return
		val now = System.nanoTime()
		if (screenStartedAt != 0L) FrameProfiler.add(FrameProfiler.Phase.SCREEN, now - screenStartedAt)
		FrameProfiler.endFrame(now)
		val font = Client.game.font
		var y = 2
		for (line in FrameProfiler.lines()) {
			ctx.text(font, line, 2, y, 0xFFFFFF55.toInt(), true)
			y += font.lineHeight + 1
		}
	}

	fun dump(): List<String> = (FrameProfiler.lines() + FrameTimeLogger.dumpLines()).also { lines -> lines.forEach { Apex.logger.info("[ApexPerf] $it") } }

	@Subscribe
	fun onCommands(event: CommandEvent.SubCommand) {
		event.register(ManagedConfig.Category.GENERAL, "perf", "Debug frame-cost profiler and frame time logger (off by default): /apex perf on | off | dump | reset | spike [ms] [seconds]") {
			onRun { source.sendFeedback(Component.literal("§e[Apex] Frame profiler is " + (if (FrameProfiler.enabled) "on" else "off") + ", frame time logger " + (if (FrameTimeLogger.loggerOn) "on" else "off") + ". Use /apex perf on | off | dump | reset | spike [ms] [seconds].")) }
			onLiteral("on") { onRun { FrameProfiler.reset(); FrameProfiler.enabled = true; FrameTimeLogger.setSession(true); source.sendFeedback(Component.literal("§e[Apex] Frame profiler on: readout top-left of any open screen. Frame time summaries every 10 s go to " + FrameTimeLogger.summaryFile().path + ". /apex perf dump writes the figures to latest.log.")) } }
			onLiteral("off") { onRun { FrameProfiler.enabled = false; FrameTimeLogger.setSession(false); source.sendFeedback(Component.literal("§e[Apex] Frame profiler off" + (if (FrameTimeLogger.optionOn) " (the Frame time logger option keeps logging)." else "."))) } }
			onLiteral("dump") { onRun { dump().forEach { source.sendFeedback(Component.literal("§7$it")) }; source.sendFeedback(Component.literal("§e[Apex] Also written to latest.log as [ApexPerf].")) } }
			onLiteral("reset") { onRun { FrameProfiler.reset(); FrameTimeLogger.stats.clear(); source.sendFeedback(Component.literal("§e[Apex] Profiler averages reset.")) } }
			onLiteral("spike") {
				onRun { spike(source, null) }
				onArgument("args", RestArgumentType) { args -> onRun { spike(source, this[args]) } }
			}
		}
	}

	private fun spike(source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource, raw: String?) {
		if (FrameTimeLogger.spikeArmed) { source.sendFeedback(Component.literal("§e[Apex] Spike capture is already running.")); return }
		when (val r = SpikeArgs.parse(raw)) {
			is SpikeArgs.Result.Error -> source.sendFeedback(Component.literal("§c[Apex] " + r.message))
			is SpikeArgs.Result.Ok -> {
				val f = FrameTimeLogger.armSpike(args = r.args)
				source.sendFeedback(Component.literal("§e[Apex] Spike capture armed for ${r.args.secondsText} s (threshold ${r.args.thresholdText} ms): every frame over ${r.args.thresholdText} ms goes to " + f.path))
			}
		}
	}
}
