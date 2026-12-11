package dev.ashtonite365.apex.test.features.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import dev.ashtonite365.apex.features.chat.ChatNotifications
import dev.ashtonite365.apex.features.chat.ChatNotifications.Dye
import dev.ashtonite365.apex.features.chat.ChatNotifications.Egg
import dev.ashtonite365.apex.features.chat.ChatNotifications.Miniboss
import dev.ashtonite365.apex.features.chat.ChatNotifications.Rabbit
import dev.ashtonite365.apex.features.dungeon.DungeonScore

class ChatNotificationsTest {
	@Test fun eggs() {
		assertEquals(Egg("Chocolate Breakfast"), ChatNotifications.classify("HOPPITY'S HUNT You found a Chocolate Breakfast Egg in the Village!"))
		assertEquals(Egg("Chocolate Déjeuner"), ChatNotifications.classify("HOPPITY'S HUNT You found a Chocolate Déjeuner Egg within the wither cage!"))
		assertEquals(Egg("Chocolate Supper"), ChatNotifications.classify("HOPPITY'S HUNT You found a Chocolate Supper Egg near the lumber piles!"))
		assertEquals(Egg("Chocolate Dinner"), ChatNotifications.classify("HOPPITY'S HUNT You found a Chocolate Dinner Egg !"))
	}

	@Test fun rabbits() {

		assertEquals(null, ChatNotifications.classify("HOPPITY'S HUNT You found Able (COMMON)!"))
		assertEquals(Rabbit(false, "Able (COMMON)"), ChatNotifications.classify("NEW RABBIT! +1 Chocolate and +0.002x Chocolate per second!"))
		assertEquals(null, ChatNotifications.classify("HOPPITY'S HUNT You found Houdini (LEGENDARY)!"))
		assertEquals(Rabbit(true, "Houdini (LEGENDARY)"), ChatNotifications.classify("DUPLICATE RABBIT! +1,000 Chocolate"))
	}

	@Test fun minibossAndDye() {
		assertEquals(Miniboss("Revenant Sycophant"), ChatNotifications.classify("SLAYER MINI-BOSS Revenant Sycophant has spawned!"))
		assertEquals(Dye("Pure Black Dye"), ChatNotifications.classify("WOW! Steve found a Pure Black Dye #12!"))
		assertEquals(Dye("Flame Dye"), ChatNotifications.classify("CRAZY RARE DROP! Flame Dye (+300% ✯ Magic Find)"))
		assertNull(ChatNotifications.classify("Steve: I found an egg lol"))
	}

	@Test fun customRules() {
		val rules = ChatNotifications.parseRules("Golden Fish => &6Golden! ;; ([ => bad ;; => empty ;; plain")
		assertEquals(1, rules.size)
		assertEquals("§6Golden!", ChatNotifications.customHit("You spot a Golden Fish surface", rules)?.title)
		assertNull(ChatNotifications.customHit("nothing", rules))
	}

	@Test fun scoreHelpers() {
		assertTrue(DungeonScore.isPrinceLine("A Prince falls. +1 Bonus Score"))
		assertTrue(DungeonScore.cryptsReminderDue(250, 251, 3))
		assertFalse(DungeonScore.cryptsReminderDue(250, 251, 5))
		assertFalse(DungeonScore.cryptsReminderDue(0, 300, 0))
		assertEquals("270 score!", DungeonScore.partyText("{score} score!", 270))
		assertEquals("300 score reached!", DungeonScore.partyText("", 300))
	}
	@Test fun shareGoesToAllChat() {
		assertEquals("/ac Found a Chocolate Supper Egg at 1 2 3", ChatNotifications.shareCommand("Found a Chocolate Supper Egg at 1 2 3"))
	}
}
