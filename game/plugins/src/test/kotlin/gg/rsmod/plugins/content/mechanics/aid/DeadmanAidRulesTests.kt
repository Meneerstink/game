package gg.rsmod.plugins.content.mechanics.aid

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.content.mechanics.pvp.BankSecurity
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DMM-OSRS-GELIJK 19: Teleother/Tele Group only in multicombat, Energy Transfer not on a player recently in combat. */
class DeadmanAidRulesTests {
    private val world = mockk<World>(relaxed = true)
    private var cycle = 1_000
    private val multi = Tile(3135, 3630)
    private val single = Tile(3093, 3493)

    @BeforeTest fun setup() {
        every { world.currentCycle } answers { cycle }
        mockkStatic("gg.rsmod.plugins.api.ext.TileExtKt")
        every { multi.isMulti(world) } returns true
        every { single.isMulti(world) } returns false
    }

    @AfterTest fun cleanup() = unmockkAll()

    private fun player(at: Tile) = mockk<Player>(relaxed = true).also {
        every { it.world } returns world
        every { it.tile } returns at
        every { it.attr } returns AttributeMap()
        every { it.timers } returns TimerMap()
    }

    private fun told(player: Player, text: String, times: Int = 1) =
        verify(exactly = times) { player.write(match<Message> { it is MessageGameMessage && it.message == text }) }

    @Test
    fun `teleother needs caster and target in a multicombat area`() {
        val caster = player(single)
        assertFalse(DeadmanAidRules.teleotherAllowed(caster, player(multi)))
        told(caster, DeadmanAidRules.SINGLE_WAY)

        val caster2 = player(multi)
        assertFalse(DeadmanAidRules.teleotherAllowed(caster2, player(single)))
        told(caster2, DeadmanAidRules.TARGET_SINGLE_WAY)

        val caster3 = player(multi)
        assertTrue(DeadmanAidRules.teleotherAllowed(caster3, player(multi)))
        verify(exactly = 0) { caster3.write(any<Message>()) }
    }

    @Test
    fun `tele group is refused in a single-way area`() {
        val single = player(single)
        assertFalse(DeadmanAidRules.teleGroupAllowed(single))
        told(single, DeadmanAidRules.SINGLE_WAY)
        assertTrue(DeadmanAidRules.teleGroupAllowed(player(multi)))
    }

    @Test
    fun `energy transfer is refused for 20 ticks after the target's last attack`() {
        val caster = player(multi)
        val target = player(multi)
        assertTrue(DeadmanAidRules.energyTransferAllowed(caster, target), "never in combat")

        BankSecurity.markCombat(target)
        cycle += DeadmanAidRules.RECENT_COMBAT_TICKS - 1
        assertFalse(DeadmanAidRules.energyTransferAllowed(caster, target), "19 ticks after combat")
        told(caster, DeadmanAidRules.ENERGY_TRANSFER_COMBAT)

        cycle += 1
        assertTrue(DeadmanAidRules.energyTransferAllowed(caster, target), "20 ticks after combat")
        told(caster, DeadmanAidRules.ENERGY_TRANSFER_COMBAT)
    }
}
