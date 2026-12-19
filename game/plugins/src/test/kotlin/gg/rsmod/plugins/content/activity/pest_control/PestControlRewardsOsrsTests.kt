package gg.rsmod.plugins.content.activity.pest_control

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort.PestKind
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * INTERFACES-OSRS-GROOTTE/09: the OSRS reward window (243 port) shows every reward of [PestControlRewards.Reward] once, at the price the
 * server charges, and its clicks map back to (reward, option). OsrsUiWindowsPortTests checks the port side.
 */
class PestControlRewardsOsrsTests {
    @Test
    fun `every reward has one row and the row's prices are what the server charges`() {
        val slots = OsrsUiWindowsPort.PEST_SLOTS
        assertEquals(PestControlRewards.Reward.values().map { it.name }.sorted(), slots.map { it.key }.sorted())
        for (s in slots) {
            val r = PestControlRewardsOsrs.reward(s)
            val kind = if (r.isSkill) PestKind.STAT else if (r.charm) PestKind.CHARM else PestKind.ITEM
            assertEquals(kind, s.kind, s.key)
            s.costs.forEachIndexed { k, cost -> assertEquals(r.cost(k + 1), cost, "${s.key} option ${k + 1}") }
        }
    }

    @Test
    fun `clicks map to the cost buttons and item rows`() {
        val clicks = PestControlRewardsOsrs.clicks
        assertEquals(7 * 3 + 4 * 3 + 14, clicks.size)
        val attack = OsrsUiWindowsPort.PEST_BASE.getValue("ATTACK")
        assertEquals("ATTACK" to 1, clicks.getValue(attack + 2).let { it.first.key to it.second })
        assertEquals("ATTACK" to 3, clicks.getValue(attack + 4).let { it.first.key to it.second })
        val mace = OsrsUiWindowsPort.PEST_BASE.getValue("VOID_MACE")
        assertEquals("VOID_MACE" to 1, clicks.getValue(mace).let { it.first.key to it.second })
    }

    @Test
    fun `the confirm button names the choice as enum_2285`() {
        fun slot(key: String) = OsrsUiWindowsPort.PEST_SLOTS.first { it.key == key }
        assertEquals("Hitpoints XP (+1%)", PestControlRewardsOsrs.chosenName(slot("CONSTITUTION"), 2))
        assertEquals("Prayer XP (+10%)", PestControlRewardsOsrs.chosenName(slot("PRAYER"), 3))
        assertEquals("Void Knight Robes", PestControlRewardsOsrs.chosenName(slot("VOID_ROBE"), 1))
        assertEquals("Torcher Charm x14", PestControlRewardsOsrs.chosenName(slot("TORCHER_CHARM"), 2))
    }

    @Test
    fun `a red name that would wrap onto the cost line shows only the reward name (VOID-WINKEL-GLOVES-1812)`() {
        val red = "<col=ff0000>Void Knight Deflector - 150 points</col>"
        assertEquals("<col=ff0000>Void Knight Deflector</col>", PestControlRewardsOsrs.oneLine(red, "Void Knight Deflector") { false })
        assertEquals(red, PestControlRewardsOsrs.oneLine(red, "Void Knight Deflector") { true })
        assertEquals("Seed Pack", PestControlRewardsOsrs.oneLine("Seed Pack - requires level 25", "Seed Pack") { false })
        assertEquals(185, PestControlRewardsOsrs.NAME_WIDTH)
    }
}
