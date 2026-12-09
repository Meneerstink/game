package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER
import gg.rsmod.game.model.timer.TimerMap
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DMM-OSRS-GELIJK 25: wilderness boss lairs, the Revenant Caves and the GWD generals' chambers are closed during PvP protection. */
class ProtectionGatesTests {
    private fun player(protected: Boolean): Player {
        val p = mockk<Player>(relaxed = true)
        val timers = TimerMap()
        if (protected) timers[NEW_PLAYER_PROTECTION_TIMER] = BeginnerProtection.PROTECTION_CYCLES
        every { p.timers } returns timers
        every { p.attr } returns AttributeMap()
        return p
    }

    @Test
    fun `a protected player is refused with the line, an unprotected one is not`() {
        val prot = player(true)
        assertTrue(ProtectionGates.refuse(prot))
        verify { prot.write(match<Message> { it is MessageGameMessage && it.message == ProtectionGates.REFUSAL }) }
        assertFalse(ProtectionGates.refuse(player(false)))
    }

    @Test
    fun `every entrance asks the gate before it lets the player in`() {
        val base = "src/main/kotlin/gg/rsmod/plugins/content/"
        fun before(file: String, start: String, gate: String, action: String) {
            val text = File(base + file).readText()
            val body = text.substring(text.indexOf(start))
            val g = body.indexOf(gate)
            assertTrue(g in 0 until body.indexOf(action), "$file: the protection gate must come before '$action'")
        }
        val gate = "ProtectionGates.refuse(player)"
        before("areas/wilderness/bosses/WildernessLairs.kt", "fun enter(player: Player, task", gate, "enterAction()")
        before("areas/wilderness/bosses/RevenantCaveFee.kt", "fun enter(player: Player, enterAction", gate, "enterAction()")
        before("areas/godwars/godwars_dungeon.plugin.kts", "on_obj_option(obj = god.doorId, option = \"open\")", gate, "KILLCOUNT_REQUIRED")
    }
}
