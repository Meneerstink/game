package gg.rsmod.plugins.content.mechanics.trading

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.aid.DeadmanAidRules
import gg.rsmod.plugins.content.mechanics.pvp.BankSecurity
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DMM-OSRS-GELIJK 39: no trading within 20 ticks of combat, for either side; the trade option asks before anything else. */
class DeadmanTradeRulesTests {
    private val world = mockk<World>(relaxed = true)
    private var cycle = 500

    private fun player() = mockk<Player>(relaxed = true).also {
        every { it.world } returns world
        every { it.attr } returns AttributeMap()
        every { world.currentCycle } answers { cycle }
    }

    @Test
    fun `either side in combat within 20 ticks refuses the trade`() {
        val a = player()
        val b = player()
        assertNull(DeadmanTradeRules.refusal(a, b), "nobody fought")

        BankSecurity.markCombat(b)
        assertEquals(DeadmanTradeRules.PARTNER, DeadmanTradeRules.refusal(a, b))
        assertEquals(DeadmanTradeRules.SELF, DeadmanTradeRules.refusal(b, a))

        cycle += DeadmanAidRules.RECENT_COMBAT_TICKS
        assertNull(DeadmanTradeRules.refusal(a, b), "20 ticks later")
    }

    @Test
    fun `the Trade with option checks the combat rule before sending or accepting a request`() {
        val text = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/trading/trading.plugin.kts").readText()
        val option = text.substring(text.indexOf("on_player_option(option = \"Trade with\")"))
        assertTrue(option.indexOf("DeadmanTradeRules.refusal(player, partner)") in 0 until option.indexOf("initiate(player, partner)"))
    }
}
