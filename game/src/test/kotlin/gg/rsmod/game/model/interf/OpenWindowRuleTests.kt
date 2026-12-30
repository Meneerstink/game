package gg.rsmod.game.model.interf

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.interf.listener.InterfaceListener
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** SPELER-20261229-9: a button on the game frame does not open a second window over the first. */
class OpenWindowRuleTests {
    private val interfaces = InterfaceSet(mockk<InterfaceListener>(relaxed = true))
    private val player = mockk<Player>(relaxed = true).also { every { it.interfaces } returns interfaces }

    private fun open(id: Int) {
        OpenWindowRule.beforeOpen(player, id)
        interfaces.openModal(746, 12, id)
    }

    @Test
    fun `with a window open the frame refuses another one and leaves the first alone`() {
        for (panel in OpenWindowRule.FRAME) {
            interfaces.closeModal()
            assertEquals(false, OpenWindowRule.click(player, panel) { open(762) }, "$panel opens the first window")
            assertTrue(OpenWindowRule.click(player, panel) { open(1241) }, "$panel refuses the second")
            assertEquals(762, interfaces.getModal())
        }
    }

    @Test
    fun `the same window again, the window's own buttons, equipment stats and the lists switch as before`() {
        open(762)
        assertEquals(false, OpenWindowRule.click(player, 746) { open(762) })
        for (panel in OpenWindowRule.SWITCHES + 762) {
            interfaces.closeModal()
            open(762)
            assertEquals(false, OpenWindowRule.click(player, panel) { open(667) })
            assertEquals(667, interfaces.getModal())
        }
    }

    @Test
    fun `a click that fails or is over leaves nothing behind for an npc or an object`() {
        open(762)
        assertFailsWith<IllegalStateException> { OpenWindowRule.click(player, 746) { error("broken button") } }
        open(620)
        assertEquals(620, interfaces.getModal())
    }
}
