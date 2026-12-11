// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.test.features.menus.theme1122

import dev.ashtonite365.apex.features.inventory.storageoverlay.StorageHypixelLook
import dev.ashtonite365.apex.features.inventory.storageoverlay.StorageOverlay
import dev.ashtonite365.apex.features.menus.support.CardText
import dev.ashtonite365.apex.features.menus.support.MenuTooltip
import dev.ashtonite365.apex.features.menus.support.SlotText
import dev.ashtonite365.apex.features.menus.skills.LevelState
import dev.ashtonite365.apex.features.menus.skills.SkillLore
import dev.ashtonite365.apex.features.menus.skills.SkillPageParser
import dev.ashtonite365.apex.features.menus.style.*
import dev.ashtonite365.apex.test.ApexTestBootstrap
import dev.ashtonite365.apex.test.testutil.RepoFile
import dev.ashtonite365.apex.util.getLegacyFormatString
import me.shedaniel.math.Rectangle
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class ThemeSwitchAndMigrationTest {
	private val tmp: File = Files.createTempDirectory("apex-theme1122").toFile()
	private val calls = mutableListOf<String>()

	@BeforeEach fun setUp() {
		MenuStyle.file = File(tmp, "menu-style.json"); MenuStyle.resetForTests()
		MenuStyle.refreshScreen = { calls += "refresh" }; MenuStyle.showVanillaInPlace = { calls += "inplace" }
		MenuStyle.rebuildApexScreen = { was, now -> calls += "rebuild ${was.id}->${now.id}" }
	}
	@AfterEach fun tearDown() { MenuStyle.file = null; MenuStyle.resetForTests(); tmp.deleteRecursively() }

	@Test fun skyglassToHypixelRebuildsImmediately() {
		MenuStyle.choose(StyleChoice.SKYGLASS); calls.clear()
		MenuStyle.choose(StyleChoice.HYPIXEL)
		assertEquals(listOf("inplace", "rebuild skyglass->hypixel"), calls, "the open chest drops its Apex view AND the open Apex screen rebuilds")
		calls.clear(); MenuStyle.choose(StyleChoice.SKYGLASS)
		assertEquals(listOf("refresh", "rebuild hypixel->skyglass"), calls)
		calls.clear(); MenuStyle.choose(StyleChoice.FORGE)
		assertEquals(listOf("rebuild skyglass->forge"), calls, "Skyglass -> Forge rebuilds the Apex screen")
		calls.clear(); MenuStyle.toggleForgeMode()
		assertEquals(listOf("rebuild forge->forge"), calls, "Forge light/dark rebuilds too")
		calls.clear(); MenuStyle.choose(StyleChoice.FORGE)
		assertEquals(emptyList<String>(), calls, "no change, no rebuild")
	}

	@Test fun setCustomMenusAndWrapAllRebuild() {
		MenuStyle.setCustomMenus(false); assertTrue("rebuild skyglass->hypixel" in calls)
		calls.clear(); MenuStyle.setWrapAll(true)
		assertTrue("rebuild hypixel->skyglass" in calls, "Style every chest menu back on re-themes the open screen: $calls")
	}

	@Test fun oldHypixelThemeIsGone() {
		assertEquals(listOf("skyglass", "forge"), Style.entries.map { it.id }, "no Hypixel Style left")
		assertEquals(listOf("Skyglass", "Forge", "Hypixel"), StyleChoice.entries.map { it.label })
		assertFalse(StyleChoice.entries.any { it.label == "Vanilla" }, "Vanilla renamed")
		assertEquals(1, StyleChoice.entries.count { it.id == "hypixel" })
		val src = RepoFile("src/main/kotlin/features/menus/style/MenuStyle.kt").readText()
		assertFalse(Regex("HYPIXEL\\(\"hypixel\", \"Hypixel\"\\)").containsMatchIn(src), "old Style.HYPIXEL entry removed")
		assertFalse(RepoFile("src/main/kotlin/features/menus/style/StylePalette.kt").readText().contains("Style.HYPIXEL"))
	}

	@Test fun newHypixelIsTheFormerVanillaLook() {
		val s = StyleChoice.apply(StyleState(), StyleChoice.HYPIXEL)
		assertEquals(StyleState(customMenus = false), s, "exactly the old Vanilla state: custom menus off, Skyglass remembered")
		assertEquals(StyleChoice.HYPIXEL, StyleChoice.of(StyleState(customMenus = false)))
		assertEquals(StyleChoice.HYPIXEL, StyleChoice.of(StyleState(style = Style.FORGE, customMenus = false)))
		assertNull(InventoryTexture.pathFor(s), "vanilla inventory as before")
		assertSame(StylePalette.VANILLA, StylePalette.forApex(s))
		assertSame(StylePalette.SKYGLASS, StylePalette.forApex(StyleState()), "Skyglass unchanged")
		assertSame(StylePalette.SKYGLASS, StylePalette.of(StyleState()))
	}

	@Test fun migrationOfVanillaAndOldHypixel() {

		val oldVanilla = """{"style":"skyglass","forge-mode":"dark","custom-menus":false}"""
		val oldVanillaForge = """{"style":"forge","forge-mode":"light","custom-menus":false}"""
		val oldHypixel = """{"style":"hypixel","forge-mode":"dark","custom-menus":true,"animate":false}"""
		val handVanilla = """{"style":"vanilla"}"""
		val newTheme = """{"theme":"vanilla","style":"forge"}"""
		for (t in listOf(oldVanilla, oldVanillaForge, oldHypixel, handVanilla, newTheme))
			assertEquals(StyleChoice.HYPIXEL, StyleChoice.of(StyleCodec.decode(t)), t)
		assertEquals(Style.FORGE, StyleCodec.decode(oldVanillaForge).style, "the remembered style survives")
		assertEquals(ForgeMode.LIGHT, StyleCodec.decode(oldVanillaForge).forgeMode)
		assertEquals(Style.SKYGLASS, StyleCodec.decode(oldHypixel).style, "old Hypixel remembers Skyglass")
		assertFalse(StyleCodec.decode(oldHypixel).animate, "other settings kept")

		assertEquals(StyleState(), StyleCodec.decode("""{"style":"mystery","theme":"nope"}"""))
		assertEquals(StyleState(), StyleCodec.decode("not json"))
		assertEquals(StyleState(), StyleCodec.decode(null))

		val saved = StyleCodec.encode(StyleCodec.decode(oldHypixel))
		assertTrue(saved.contains("\"theme\": \"hypixel\""), saved)
		assertTrue(saved.contains("\"custom-menus\": false"), saved)
		assertTrue(saved.contains("\"style\": \"skyglass\""), "no removed style id written: $saved")
		for (c in StyleChoice.entries) { val st = StyleChoice.apply(StyleState(), c); assertEquals(st, StyleCodec.decode(StyleCodec.encode(st)), "$c round trip") }

		MenuStyle.file!!.writeText(oldHypixel); MenuStyle.resetForTests()
		assertEquals(StyleChoice.HYPIXEL, StyleChoice.of(MenuStyle.state))
	}

	@Test fun lateReattachAndSessionsAreGuarded() {
		val reg = RepoFile("src/main/kotlin/features/menus/MenuRegistry.kt").readText()
		assertTrue(Regex("MenuStyle\\.state\\.customMenus\\) return@AfterTick").findAll(reg).count() >= 2, "both late AfterTick re-attaches stop under Hypixel")
		val host = RepoFile("src/main/kotlin/features/menus/MenuHost.kt").readText()
		assertTrue(host.contains("MenuSessions.register(this)") && host.contains("fun retireAll"))
		val ms = RepoFile("src/main/kotlin/features/menus/style/MenuStyle.kt").readText()
		assertTrue(ms.contains("MenuSessions.retireAll(sc)"), "switching to Hypixel retires the live sessions (their buttons stop being clickable)")
		val scr = RepoFile("src/main/kotlin/gui/config/styled/StyledSettingsScreen.kt").readText()
		assertTrue(Regex("^\\s*dev\\.ashtonite365\\.apex\\.features\\.menus\\.style\\.ThemeAware \\{", RegexOption.MULTILINE).containsMatchIn(scr), "/apex rebuilds on a theme change")
		assertTrue(Regex("override fun onThemeChanged[\\s\\S]{0,600}rebuildWidgets\\(\\)").containsMatchIn(scr))
	}
}

class HypixelThemeMenuTest {
	@Test fun togglesGlintOnlyWhenOn() {
		val on = HypixelGrid.toggleIcon("§aMute", listOf("x"), true); val off = HypixelGrid.toggleIcon("§aMute", listOf("x"), false)
		assertTrue(on.glint); assertFalse(off.glint)
		assertEquals("lime_dye", on.item); assertEquals("gray_dye", off.item)
		assertEquals("§aEnabled", on.lore.last()); assertEquals("§cDisabled", off.lore.last())
	}

	@Test fun navigationAndBackArrow() {
		val nav = HypixelNav<String>()
		assertTrue(nav.atRoot); assertFalse(nav.back())
		nav.setPage(1); nav.open("Dungeons"); assertEquals(0, nav.page); assertEquals("Dungeons", nav.level)
		nav.open("Map"); assertEquals(2, nav.depth); assertEquals("Dungeons", nav.parent)
		assertTrue(nav.back()); assertEquals("Dungeons", nav.level)
		assertTrue(nav.back()); assertTrue(nav.atRoot); assertEquals(1, nav.page, "back returns to the same page")
		nav.open("x"); nav.reset(); assertTrue(nav.atRoot)
		val icons = listOf(HypixelGrid.Icon("paper", "§aA", emptyList(), null))
		val inSection = HypixelGrid.layout(icons, 0, true, "Map", "Dungeons")
		assertEquals("arrow", inSection[HypixelGrid.BACK]!!.item); assertEquals("§aGo Back", inSection[HypixelGrid.BACK]!!.name)
		assertEquals(listOf("To Dungeons"), inSection[HypixelGrid.BACK]!!.lore)
		assertNotEquals("arrow", HypixelGrid.layout(icons, 0, false, "Root")[HypixelGrid.BACK]?.item, "no back arrow at the root")
	}

	@Test fun areasSplitByDividers() {
		val a = HypixelGrid.Icon("paper", "a", emptyList(), null)
		val packed = HypixelGrid.pack(listOf(listOf(a, a, a), emptyList(), listOf(a)))
		assertEquals(8, packed.size)
		assertTrue(packed.subList(3, 7).all { HypixelGrid.isPane(it) && it.item == HypixelGrid.DIVIDER }, "rest of row = divider panes")
		assertSame(a, packed[7], "next group starts on its own row")
		assertEquals(listOf(1, 0, 0, 2), HypixelGrid.pack(listOf(listOf(1), listOf(2)), 0, cols = 3))
	}

	@Test fun settingsScreenHasNoTabsUnderHypixel() {
		val scr = RepoFile("src/main/kotlin/gui/config/styled/StyledSettingsScreen.kt").readText()
		assertTrue(scr.contains("hypixelMode"), "chest mode exists")
		assertTrue(scr.contains("HypixelNav"), "one level per chest")
		assertTrue(scr.contains("toggleIcon("), "toggles use the glint icon")
	}
}

class MenuTooltipColourTest {
	init { ApexTestBootstrap.bootstrapMinecraft() }

	@Test fun stylesPreservedInSnapshotText() {
		val name = Component.literal("Social Level 5").withStyle(ChatFormatting.GREEN)
		val lore = listOf(Component.literal("Rewards:").withStyle(ChatFormatting.GRAY), Component.literal("+25,000 Coins").withStyle(ChatFormatting.GOLD),
			Component.literal("UNLOCKED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
		val s = SlotText(3, name.string, lore.map { it.string }, name.getLegacyFormatString(trimmed = true), lore.map { it.getLegacyFormatString(trimmed = true) })
		assertTrue(s.rawName.startsWith("§a"), s.rawName)
		assertTrue(s.rawLore[0].startsWith("§7") && s.rawLore[1].startsWith("§6") && s.rawLore[2].contains("§a"), s.rawLore.toString())
		assertEquals("Social Level 5", s.cleanName, "parsers still read plain text")

		assertEquals("x", SlotText(1, "x").rawName)
	}

	@Test fun socialLevelKeepsHypixelColours() {
		fun lvl(n: Int, unlocked: Boolean) = SlotText(10 + n, "Social Level $n", listOf("Rewards:", "+25,000 Coins", "", if (unlocked) "UNLOCKED" else "LOCKED"),
			"§aSocial Level $n", listOf("§7Rewards:", "§6+25,000 Coins", "", if (unlocked) "§a§lUNLOCKED" else "§c§lLOCKED"))
		val m = SkillPageParser.parseTrack("Social", "Social Skill", (1..4).map { lvl(it, it <= 2) })!!
		val l1 = m.levels.first()
		assertEquals(LevelState.UNLOCKED, l1.state)
		assertEquals("§aSocial Level 1", l1.name, "green level title")
		assertEquals(listOf("§7Rewards:", "§6+25,000 Coins", "", "§a§lUNLOCKED"), l1.lore, "Hypixel's own codes kept")
		assertEquals("§c§lLOCKED", m.levels.last().lore.last())
		assertEquals(listOf("+25,000 Coins"), l1.rewards, "parsing unchanged")
		assertEquals("§6+25,000 Coins", SkillLore.styledReward("+25,000 Coins", l1.lore), "card face gets the reward's own colour")
		assertEquals("Other", SkillLore.styledReward("Other", l1.lore))
	}

	@Test fun enrichmentRuns() {
		val prev = MenuTooltip.itemLines
		try {

			MenuTooltip.itemLines = { listOf(Component.literal("Hyperion").withStyle(ChatFormatting.LIGHT_PURPLE), Component.literal("Lowest BIN: 1,000,000"),
				Component.literal("AVG Lowest BIN: 990,000"), Component.literal("Estimated value: 1.2M")) }
			val out = MenuTooltip.lines(ItemStack(Items.PAPER), listOf("§dHyperion", "§eClick to view"))
			val text = out.map { it.string }
			assertTrue(text.containsAll(listOf("Lowest BIN: 1,000,000", "AVG Lowest BIN: 990,000", "Estimated value: 1.2M")), text.toString())
			assertEquals("Hyperion", text[0]); assertTrue(out[0].getLegacyFormatString().contains("§d"), "item colours kept")
			assertEquals(1, text.count { it == "Hyperion" }, "no duplicate name")
			assertTrue(out.any { it.string == "§eClick to view" }, "menu-only line kept, with its colour code (drawn yellow)")

			assertEquals(listOf("§dHyperion"), MenuTooltip.lines(null, listOf("§dHyperion")).map { it.getLegacyFormatString() }.map { it.replace("§r", "") })
		} finally { MenuTooltip.itemLines = prev }
		assertEquals(listOf("§eClick"), MenuTooltip.extras(listOf("Name", "Lore"), listOf("§aName", "", "§eClick", "§7lore")))
	}

	@Test fun menusUseTheItemTooltip() {
		for (f in listOf("src/main/kotlin/features/menus/h6/HubSupport.kt", "src/main/kotlin/features/menus/collections/TileMenuView.kt",
				"src/main/kotlin/features/menus/salvage/SalvageMenus.kt", "src/main/kotlin/features/menus/exptable/ExpTableMenu.kt",
				"src/main/kotlin/features/menus/skyblock/SkyBlockMenu.kt", "src/main/kotlin/features/menus/skills/SkillPageMenu.kt"))
			assertTrue(RepoFile(f).readText().contains("MenuTooltip.lines("), f)
	}
}

class CardTextTest {
	@Test fun beforeAndAfter() {
		val cases = linkedMapOf(
			"These symbols are related to leveling up your skills" to "Skill level-ups",
			"These symbols are related to completing dungeons" to "Dungeon completions",
			"These symbols are unlocked by leveling up your SkyBlock level" to "SkyBlock levels",
			"Ability to purchase Parkour Blocks from the Builder" to "Parkour Blocks",
			"Unlock Island: The Park" to "Island unlock",
			"Unlocks the Garden Island" to "Island unlock",
			"+25,000 Coins" to "+25k Coins",
			"+1,500 Coins" to "+1.5k Coins",
			"+2,000,000 Coins" to "+2M Coins",
		)
		for ((before, after) in cases) assertEquals(after, CardText.short(before), before)
		assertEquals("§6+25k Coins", CardText.short("§6+25,000 Coins"), "colour kept")
		assertEquals("+500 Coins", CardText.short("+500 Coins"), "small numbers unchanged")
		assertEquals("Something else", CardText.short("Something else"))
	}

	@Test fun onlyWhenItDoesNotFit() {
		val w: (String) -> Int = { it.length * 6 }
		assertEquals("+25,000 Coins", CardText.face("+25,000 Coins", 200, w), "fits: unchanged")
		assertEquals("+25k Coins", CardText.face("+25,000 Coins", 60, w))
	}
}

class HypixelStorageViewerTest {
	private val std = StorageOverlay.StorageTextureStyle.STANDARD

	@Test fun existingViewersUnchanged() {
		assertEquals("storageoverlay/upper_background", std.spritePath("upper_background", Style.SKYGLASS))
		assertEquals("storageoverlay/forge/upper_background", std.spritePath("upper_background", Style.FORGE))
		for (fm in ForgeMode.entries) {
			assertEquals("storageoverlay/forge/scroll_bar_knob", std.spritePath("scroll_bar_knob", StyleState(style = Style.FORGE, forgeMode = fm)))
			assertFalse(std.hypixelLook(StyleState(style = Style.FORGE, forgeMode = fm)))
		}
		assertEquals("storageoverlay/scroll_bar_knob", std.spritePath("scroll_bar_knob", StyleState()))
		assertFalse(std.hypixelLook(StyleState()))
	}

	@Test fun hypixelThemeUsesTheChestSet() {
		val h = StyleState(customMenus = false)
		assertTrue(std.hypixelLook(h))
		for (n in listOf("upper_background", "storage_controls", "player_inventory", "storage_row", "scroll_bar_background", "scroll_bar_knob", "page_background")) {
			assertEquals("storageoverlay/hypixel/$n", std.spritePath(n, h))
			assertTrue(RepoFile("src/main/resources/assets/apex/textures/gui/sprites/storageoverlay/hypixel/$n.png").exists(), n)
		}

		val outline = Rectangle(100, 59, 166, 3 * 18 + 4)
		val c = StorageHypixelLook.chest(100, 50, 166, outline)
		assertEquals(listOf(98, 49, 170, 59 + 58 + 1 - 49), c.toList())
		assertTrue(c[0] + c[2] <= 100 + 166 + 10 - 2, "inside the column gap")
	}
}

class RequiresDropTest {
	init { ApexTestBootstrap.bootstrapMinecraft() }
	private val drop = dev.ashtonite365.apex.features.menus.support.MenuText::dropRequires

	@Test fun caseInsensitive() {
		assertEquals("Farming Skill 60", drop("Requires Farming Skill 60"))
		assertEquals("Farming Skill 60", drop("requires Farming Skill 60"))
		assertEquals("Farming Skill 60", drop("REQUIRES Farming Skill 60"))
		assertEquals("Combat 20!", drop("ReQuIrEs Combat 20!"))
		assertEquals("Mining: HOTM 3", drop("Mining: Requires HOTM 3"), "anywhere in the line")
	}

	@Test fun stylesKeptInStrings() {
		assertEquals("§cFarming Skill 60", drop("§cRequires Farming Skill 60"), "code before Requires still colours the rest")
		assertEquals("§7§bEnchanting 20", drop("§7Requires §bEnchanting 20"))
		assertEquals("§c§l§r§c§lSkyBlock Level 100", drop("§c§lREQUIRES §r§c§lSkyBlock Level 100"), "every code kept, in place")
		assertEquals("§c§a§eX", drop("§cR§aequires §eX"), "a word split by codes still matches; only its visible chars go")
	}

	@Test fun unchangedWithoutRequires() {
		for (s in listOf("Farming Skill 60", "§aUNLOCKED", "Prerequires none", "Requires:", "Requirements: 5", "requiresX", "", "§7Required level 5"))
			assertEquals(s, drop(s), s)
		val c = Component.literal("Rewards:").withStyle(ChatFormatting.GRAY)
		assertSame(c, MenuTooltip.dropRequires(c), "same object when nothing to drop")
		assertNull(dev.ashtonite365.apex.features.menus.support.MenuText.requiresMask("Farming Skill 60"))
	}

	@Test fun componentStylesKept() {
		val line = Component.empty().append(Component.literal("Requires ").withStyle(ChatFormatting.RED))
			.append(Component.literal("Farming Skill ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)).append(Component.literal("60").withStyle(ChatFormatting.GOLD))
		val out = MenuTooltip.dropRequires(line)
		assertEquals("Farming Skill 60", out.string)
		assertEquals("§a§lFarming Skill §660", out.getLegacyFormatString(trimmed = true).replace("§r", ""))

		val one = MenuTooltip.dropRequires(Component.literal("Requires Farming Skill 60").withStyle(ChatFormatting.RED))
		assertEquals("Farming Skill 60", one.string); assertTrue(one.getLegacyFormatString(trimmed = true).startsWith("§c"), one.getLegacyFormatString(trimmed = true))
	}

	@Test fun appliedInTheMenuPathsOnly() {
		val prev = MenuTooltip.itemLines
		try {
			MenuTooltip.itemLines = { listOf(Component.literal("Farmer Prefix").withStyle(ChatFormatting.GREEN), Component.literal("Requires Farming Skill 60").withStyle(ChatFormatting.RED)) }
			val out = MenuTooltip.lines(ItemStack(Items.PAPER), listOf("§7Requires §bEnchanting 20"))
			assertEquals(listOf("Farmer Prefix", "Farming Skill 60", "", "§7§bEnchanting 20"), out.map { it.string })
		} finally { MenuTooltip.itemLines = prev }
		val s = SlotText(1, "Farmer", listOf("Requires Farming Skill 60"), "§aFarmer", listOf("§cRequires Farming Skill 60"))
		assertEquals(listOf("§cFarming Skill 60"), s.rawLore, "displayed lore")
		assertEquals(listOf("Requires Farming Skill 60"), s.lore, "parsers still see the full line")
		assertEquals(listOf("Requires Farming Skill 60"), s.cleanLore)

		val users = RepoFile("src/main/kotlin").walkTopDown().filter { it.isFile && it.readText().contains("dropRequires") }.map { it.name }.toSet()
		assertEquals(setOf("MenuText.kt", "MenuTooltip.kt", "HubSupport.kt", "SkillViewBase.kt", "TileMenuView.kt"), users)
	}
}
