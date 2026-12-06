package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.CONSECUTIVE_SLAYER_TASKS
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RUNELITE-PLUGINS-12/30: the server half of RuneLite's Slayer plugin. `slay|<left>|<start>|<points>|<streak>|<name>`, the start
 * amount (RuneLite "Start:") is the highest count seen for this task and is forgotten when the task ends.
 */
class SlayerHudTests {

    private fun player(): Player {
        val attr = AttributeMap()
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns attr
        every { player.getSlayerPointsCount() } returns 120
        return player
    }

    @Test
    fun `no task sends the empty task`() {
        assertEquals("slay|0|0|0|0|", SlayerHud.payload(player()))
    }

    @Test
    fun `a task sends left, start, points, streak and the task name`() {
        val p = player()
        p.attr[SLAYER_ASSIGNMENT] = "Abyssal Demons"
        p.attr[SLAYER_AMOUNT] = 140
        p.attr[CONSECUTIVE_SLAYER_TASKS] = 7
        assertEquals("slay|140|140|120|7|Abyssal Demons", SlayerHud.payload(p))
        p.attr[SLAYER_AMOUNT] = 139
        assertEquals("slay|139|140|120|7|Abyssal Demons", SlayerHud.payload(p), "start stays at the first count")
        p.attr.remove(SLAYER_AMOUNT)
        assertEquals("slay|0|0|0|0|", SlayerHud.payload(p))
        p.attr[SLAYER_AMOUNT] = 20
        assertEquals("slay|20|20|120|7|Abyssal Demons", SlayerHud.payload(p), "a new task starts a new start amount")
    }

    @Test
    fun `Slayer is in the plugin list, on by default`() {
        assertTrue("slayer" in ClientHudConfig.PLUGINS)
        assertTrue(ClientHudConfig.SETTINGS.any { it.key == "slayer.targetColor" })
    }
}
