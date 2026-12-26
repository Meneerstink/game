package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.skills.thieving.TrapChests.Chest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT-2612: the trapped chests against the OSRS Wiki (Thieving#Chests, 26-12-2026). */
class TrapChestsTests {
    @Test
    fun `levels and experience are those of the wiki`() {
        assertEquals(listOf(13, 28, 43, 47, 59, 72), Chest.values().map { it.level })
        assertEquals(listOf(7.8, 25.0, 125.0, 150.0, 250.0, 500.0), Chest.values().map { it.xp })
        assertEquals(6, Chest.values().map { it.obj }.toSet().size)
    }

    @Test
    fun `opening without searching hurts - 22 of the blood rune chest and 14 of the nature rune chest at 99 hitpoints`() {
        assertEquals(22, Chest.BLOOD_RUNES.trap(99))
        assertEquals(14, Chest.NATURE_RUNES.trap(99))
        assertTrue(Chest.values().all { it.trap(1) >= 1 })
    }

    @Test
    fun `the loot asks for a slot unless the stack is there already`() {
        assertEquals(1, TrapChests.slotsNeeded(Chest.COINS_10) { false })
        assertEquals(0, TrapChests.slotsNeeded(Chest.COINS_10) { it == Items.COINS_995 })
        assertEquals(3, TrapChests.slotsNeeded(Chest.ARDOUGNE_CASTLE) { true })
    }

    @Test
    fun `the diary tasks wait for a chest that exists`() {
        val events = Chest.values().map { "chest:${it.event}" }
        listOf("Steal from the chest in Hemenster.", "Steal from a chest in Ardougne Castle.").forEach { text ->
            val trigger = Diaries.TASKS.single { it.text == text }.trigger as Diaries.Trigger.Ev
            assertTrue(trigger.key in events, text)
        }
    }
}
