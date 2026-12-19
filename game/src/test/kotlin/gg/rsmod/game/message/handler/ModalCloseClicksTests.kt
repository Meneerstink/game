package gg.rsmod.game.message.handler

import gg.rsmod.game.message.impl.IfButtonMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.plugin.PluginRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** PRAYER-IN-GUI-1812: the OSRS side-panel clicks that close the open window first (rsmod2 ifClose call sites). */
class ModalCloseClicksTests {
    @Test
    fun `prayer, orbs, combat styles, emotes, logout and item actions close the window`() {
        assertTrue(ModalCloseClicks.closes(271, 8, 61), "prayer select")
        assertTrue(ModalCloseClicks.closes(749, 1, 61), "quick-prayer orb")
        assertTrue(ModalCloseClicks.closes(750, 1, 61), "run orb")
        assertTrue(ModalCloseClicks.closes(750, 1, 64), "rest on the run orb")
        for (c in 11..15) assertTrue(ModalCloseClicks.closes(884, c, 61), "attack style/retaliate $c")
        assertTrue(ModalCloseClicks.closes(182, 13, 61), "logout")
        assertTrue(ModalCloseClicks.closes(1287, 2, 61), "bottom-row logout")
        assertTrue(ModalCloseClicks.closes(464, 2, 61), "emote")
        for (op in listOf(61, 64, 4, 18, 10)) assertTrue(ModalCloseClicks.closes(679, 0, op), "inventory op $op")
        assertTrue(ModalCloseClicks.closes(387, 17, 61), "unequip weapon")
    }

    @Test
    fun `examine, tabs, quick-prayer setup and the special bar keep the window`() {
        assertFalse(ModalCloseClicks.closes(679, 0, 25), "examine")
        assertFalse(ModalCloseClicks.closes(271, 42, 61), "quick-prayer setup")
        assertFalse(ModalCloseClicks.closes(271, 43, 61), "quick-prayer confirm")
        assertFalse(ModalCloseClicks.closes(884, 4, 61), "special attack bar")
        assertFalse(ModalCloseClicks.closes(387, 39, 61), "equipment stats button opens its own window")
        assertFalse(ModalCloseClicks.closes(762, 1, 61), "bank buttons")
        assertFalse(ModalCloseClicks.closes(548, 1, 61), "gameframe")
    }

    @Test
    fun `a prayer click through the button packet closes the open window, a bank click does not`() {
        for ((hash, expected) in listOf((271 shl 16 or 8) to 1, (762 shl 16 or 1) to 0)) {
            val client = mockk<Client>(relaxed = true)
            val world = mockk<World>(relaxed = true)
            val plugins = mockk<PluginRepository>(relaxed = true)
            every { world.plugins } returns plugins
            every { client.world } returns world
            every { client.attr } returns AttributeMap()
            every { client.lock } returns LockState.NONE
            every { client.interfaces.isVisible(any()) } returns true
            every { plugins.executeButton(client, any(), any()) } returns true
            IfButton1Handler().handle(client, world, IfButtonMessage(hash, 0, 0, -1, 61))
            verify(exactly = expected) { client.closeInterfaceModal() }
        }
    }
}
