package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.COMPLETED_MAGE_ARENA
import gg.rsmod.game.model.attr.prayedAtStatue
import gg.rsmod.game.model.attr.receivedStaff
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * MA-NIET-GETEST 09 (kaart MA rij E23, nachtrun 02-12): the quest-tab journal of Mage Arena I follows the real state (OSRS Wiki Mage
 * Arena I: Kolodion's five forms, then pray at a statue for the cape, then the guardian's staff). MA2's status (not started /
 * in progress / completed + QuestTabDetails) is covered by MageArenaIITests.
 */
class MageArenaJournalTests {
    private val attrs = AttributeMap()
    private val player = mockk<Player>(relaxed = true).also { every { it.attr } returns attrs }

    @Test fun `before the duel the journal shows the start and the forms defeated so far`() {
        attrs[MageArena.FORM] = 3
        val lines = MageArenaJournal.first(player)
        assertEquals("Mage Arena I", lines.first())
        assertTrue("Forms defeated: 3 / 5." in lines)
        assertFalse(lines.any { it.startsWith("Kolodion has been defeated") })
    }

    @Test fun `form counter never shows more than five`() {
        attrs[MageArena.FORM] = 9
        assertTrue("Forms defeated: 5 / 5." in MageArenaJournal.first(player))
    }

    @Test fun `after the duel the journal lists only the steps still to do`() {
        attrs[COMPLETED_MAGE_ARENA] = true
        val fresh = MageArenaJournal.first(player)
        assertTrue("Kolodion has been defeated." in fresh)
        assertTrue(fresh.any { it.startsWith("Step into the sparkling pool") })
        assertTrue(fresh.any { it.startsWith("Bring the cape to the chamber guardian") })
        attrs[prayedAtStatue] = true; attrs[receivedStaff] = true
        val done = MageArenaJournal.first(player)
        assertFalse(done.any { it.startsWith("Step into the sparkling pool") })
        assertFalse(done.any { it.startsWith("Bring the cape to the chamber guardian") })
        assertEquals(GodSpellTraining.SPELLS.size, done.size - done.indexOf("Additional god staves cost 80,000 coins each. More god capes are available from the statues.") - 1)
    }
}
