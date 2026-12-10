package gg.rsmod.plugins.content.skills.summoning

import com.displee.cache.index.Index
import com.displee.cache.index.archive.Archive
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.IfSetHideMessage
import gg.rsmod.game.message.impl.IfSetPositionMessage
import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.model.FollowerDetailsWidgets
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FollowerDetailsStatsTests {
    private val player = mockk<Player>(relaxed = true)
    private val messages = mutableListOf<Message>()
    private val familiar = mockk<Npc>()
    private val panel = SummoningUi.PANEL

    init {
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.world.gameContext.cycleTime } returns 600
        every { player.write(*anyVararg<Message>()) } answers { messages.addAll(firstArg<Array<Message>>()) }
        every { familiar.id } returns SummoningPouchData.WAR_TORTOISE.npc
        every { familiar.getMaximumLifepoints() } returns 3480
        every { familiar.getCurrentLifepoints() } returns 1740
    }

    private fun mount(widget: Int = FollowerDetailsWidgets.METRICS) {
        val index = mockk<Index>()
        val archive = mockk<Archive>()
        every { player.world.filestore.index(3) } returns index
        every { index.archive(panel) } returns archive
        every { archive.fileIds() } returns intArrayOf(widget)
        FollowerDetailsStats.mounted(player)
    }

    @Test
    fun `familiar shows current health and fill combat level points and remaining seconds`() {
        mount()
        player.timers[FAMILIAR_LIFETIME_TIMER] = 161
        FollowerDetailsStats.refresh(player, familiar, force = false)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "HP: 1740 / 3480") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "Combat lvl: 86") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.SPECIAL_POINTS, "60") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.TIME, "1:37") in messages)
        assertTrue(IfSetPositionMessage((panel shl 16) or FollowerDetailsWidgets.HP_FILL, -72, 0) in messages)

        messages.clear()
        every { familiar.getCurrentLifepoints() } returns 0
        player.timers[FAMILIAR_LIFETIME_TIMER] = 160
        FollowerDetailsStats.refresh(player, familiar, force = false)
        assertEquals(
            listOf(
                IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "HP: 0 / 3480"),
                IfSetPositionMessage((panel shl 16) or FollowerDetailsWidgets.HP_FILL, -144, 0),
                IfSetTextMessage(panel, FollowerDetailsWidgets.TIME, "1:36"),
            ),
            messages,
        )
    }

    @Test
    fun `metrics are cleared on familiar removal and resent on a new mount`() {
        mount()
        FollowerDetailsStats.refresh(player, familiar, force = false)
        messages.clear()
        FollowerDetailsStats.refresh(player, familiar, force = false)
        assertTrue(messages.isEmpty())

        FollowerDetailsStats.refresh(player, null, force = false)
        assertEquals<Message>(IfSetHideMessage((panel shl 16) or FollowerDetailsWidgets.METRICS, true), messages.single())

        messages.clear()
        FollowerDetailsStats.refresh(player, familiar, force = true)
        assertTrue(IfSetHideMessage((panel shl 16) or FollowerDetailsWidgets.METRICS, false) in messages)
        assertEquals(4, messages.filterIsInstance<IfSetTextMessage>().size)
    }

    @Test
    fun `pre migration cache receives no packets for the new widgets`() {
        mount(widget = 75)
        FollowerDetailsStats.refresh(player, familiar, force = true)
        assertTrue(messages.isEmpty())
    }

    /** FOLLOWER-DETAILS-TAB/01 (owner 10-12 'ja'): the blue bar fills with the special-move points out of 60. */
    @Test
    fun `special bar fill follows the special points`() {
        assertEquals(-144, FollowerDetailsStats.specialFillX(0))
        assertEquals(-72, FollowerDetailsStats.specialFillX(30))
        assertEquals(0, FollowerDetailsStats.specialFillX(60))
        assertEquals(0, FollowerDetailsStats.specialFillX(99))
    }
}
