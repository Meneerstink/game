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

    private fun mount(vararg widgets: Int = intArrayOf(FollowerDetailsWidgets.METRICS)) {
        val index = mockk<Index>()
        val archive = mockk<Archive>()
        every { player.world.filestore.index(3) } returns index
        every { index.archive(panel) } returns archive
        every { archive.fileIds() } returns widgets
        FollowerDetailsStats.mounted(player)
    }

    /** FOLLOWER-DETAILS-TAB/08 design F: without a follower the values stay in place and say N/A, both bars empty. */
    @Test
    fun `v3 without a follower shows N A`() {
        mount(FollowerDetailsWidgets.METRICS, FollowerDetailsWidgets.LAST)
        FollowerDetailsStats.refresh(player, null, force = true)
        assertTrue(IfSetHideMessage((panel shl 16) or FollowerDetailsWidgets.METRICS, false) in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "HP: N/A") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "Combat lvl: N/A") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.TIME, "N/A") in messages)
        assertTrue(IfSetPositionMessage((panel shl 16) or FollowerDetailsWidgets.HP_FILL, -144, 0) in messages)
        assertTrue(IfSetPositionMessage((panel shl 16) or FollowerDetailsWidgets.SPECIAL_FILL, -144, 0) in messages)
        assertTrue(messages.none { it is IfSetTextMessage && it.child == FollowerDetailsWidgets.SPECIAL_POINTS })
    }

    /** FOLLOWER-DETAILS-TAB/08 design F: a pet shows its own data - full HP, its npc combat level, no countdown. */
    @Test
    fun `v3 pet shows its real hp and combat level`() {
        mount(FollowerDetailsWidgets.METRICS, FollowerDetailsWidgets.LAST)
        val pet = mockk<Npc>()
        every { pet.id } returns 1
        every { pet.getMaximumLifepoints() } returns 50
        every { pet.getCurrentLifepoints() } returns 50
        every { pet.def.combatLevel } returns 12
        FollowerDetailsStats.refresh(player, null, force = true, pet = pet)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "HP: 50 / 50") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "Combat lvl: 12") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.TIME, FollowerDetailsStats.PET_TIME) in messages)
        assertTrue(IfSetPositionMessage((panel shl 16) or FollowerDetailsWidgets.HP_FILL, 0, 0) in messages)
    }

    /** FOLLOWER-DETAILS-TAB/09 sweep 11-12: the 667 pets have combat level 0 in their npc definition - shown as N/A like the OSRS pets. */
    @Test
    fun `v3 pet with combat level 0 shows N A`() {
        mount(FollowerDetailsWidgets.METRICS, FollowerDetailsWidgets.LAST)
        val pet = mockk<Npc>()
        every { pet.id } returns 1
        every { pet.getMaximumLifepoints() } returns 100
        every { pet.getCurrentLifepoints() } returns 100
        every { pet.def.combatLevel } returns 0
        FollowerDetailsStats.refresh(player, null, force = true, pet = pet)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "Combat lvl: ${FollowerDetailsStats.NOT_AVAILABLE}") in messages)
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
        mount(75)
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

    private val v4 = intArrayOf(FollowerDetailsWidgets.METRICS, FollowerDetailsWidgets.LAST, FollowerDetailsWidgets.V4)
    private val hpFill = (panel shl 16) or FollowerDetailsWidgets.HP_FILL
    private val combatFill = (panel shl 16) or FollowerDetailsWidgets.COMBAT_FILL

    /** FOLLOWER-DETAILS-TAB-2612 (owner 26-12: 'zeker de hp balk die moet bewegen'): the bar follows every hit and every heal. */
    @Test
    fun `v4 hp bar drops with damage and rises with healing`() {
        mount(*v4)
        every { familiar.getMaximumLifepoints() } returns 348
        every { familiar.getCurrentLifepoints() } returns 348
        FollowerDetailsStats.refresh(player, familiar, force = false)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "348") in messages)
        assertTrue(IfSetPositionMessage(hpFill, 0, 0) in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "86") in messages)
        assertTrue(IfSetPositionMessage(combatFill, 0, 33) in messages)

        for ((hp, y) in listOf(174 to 26, 1 to 51, 0 to 52, 261 to 13, 348 to 0)) {
            messages.clear()
            every { familiar.getCurrentLifepoints() } returns hp
            FollowerDetailsStats.refresh(player, familiar, force = false)
            assertEquals(listOf(IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "$hp"), IfSetPositionMessage(hpFill, 0, y)), messages)
        }
        messages.clear()
        FollowerDetailsStats.refresh(player, familiar, force = false)
        assertTrue(messages.isEmpty(), "nothing changed, nothing sent")
    }

    @Test
    fun `v4 shows the time as the original tab writes it`() {
        mount(*v4)
        player.timers[FAMILIAR_LIFETIME_TIMER] = 161
        FollowerDetailsStats.refresh(player, familiar, force = false)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.TIME, "1.37") in messages)
    }

    @Test
    fun `v4 without a follower and with a pet without combat level says N A`() {
        mount(*v4)
        FollowerDetailsStats.refresh(player, null, force = true)
        for (id in listOf(FollowerDetailsWidgets.HP, FollowerDetailsWidgets.COMBAT_LEVEL, FollowerDetailsWidgets.TIME)) {
            assertTrue(IfSetTextMessage(panel, id, "N/A") in messages, "$id")
        }
        assertTrue(IfSetPositionMessage(hpFill, 0, 52) in messages)
        assertTrue(IfSetPositionMessage(combatFill, 0, 52) in messages)

        messages.clear()
        val pet = mockk<Npc>()
        every { pet.id } returns 1
        every { pet.getMaximumLifepoints() } returns 100
        every { pet.getCurrentLifepoints() } returns 100
        every { pet.def.combatLevel } returns 0
        FollowerDetailsStats.refresh(player, null, force = false, pet = pet)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.HP, "100") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "N/A") in messages)
        assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.TIME, "N/A") in messages)
    }

    private val v5 = v4 + FollowerDetailsWidgets.V5

    private fun hidden(id: Int, hidden: Boolean) = IfSetHideMessage((panel shl 16) or id, hidden)

    private fun at(id: Int, y: Int) = IfSetPositionMessage((panel shl 16) or id, 0, y)

    /** SPELER-20270102-16: the blue bar of a familiar is his points; gold when he has enough of them and the player a scroll. */
    @Test
    fun `v5 a familiar shows his points and when his special can be used`() {
        mount(*v5)
        io.mockk.mockkObject(SummoningSpecialMoves)
        try {
            every { SummoningSpecialMoves.canUse(player) } returns true
            FollowerDetailsStats.refresh(player, familiar, force = false)
            assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "60") in messages)
            assertTrue(at(FollowerDetailsWidgets.SPECIAL_FILL, 0) in messages)
            assertTrue(at(FollowerDetailsWidgets.HP_FILL, 22) in messages, "half of 44")
            for (id in listOf(FollowerDetailsWidgets.ORB_READY, FollowerDetailsWidgets.READY_FILL)) assertTrue(hidden(id, false) in messages)
            for (id in listOf(FollowerDetailsWidgets.ORB_SPECIAL, FollowerDetailsWidgets.SPECIAL_FILL, FollowerDetailsWidgets.TICK)) assertTrue(hidden(id, true) in messages)

            messages.clear()
            every { SummoningSpecialMoves.canUse(player) } returns false
            player.attr[FAMILIAR_SPECIAL_POINTS_ATTR] = 15
            FollowerDetailsStats.refresh(player, familiar, force = false)
            assertEquals(
                setOf(
                    IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "15"),
                    at(FollowerDetailsWidgets.SPECIAL_FILL, 33), at(FollowerDetailsWidgets.READY_FILL, 33),
                    hidden(FollowerDetailsWidgets.ORB_SPECIAL, false), hidden(FollowerDetailsWidgets.SPECIAL_FILL, false),
                    hidden(FollowerDetailsWidgets.ORB_READY, true), hidden(FollowerDetailsWidgets.READY_FILL, true),
                ),
                messages.toSet(),
            )
            messages.clear()
            FollowerDetailsStats.refresh(player, familiar, force = false)
            assertTrue(messages.isEmpty(), "nothing changed, nothing sent")
        } finally {
            io.mockk.unmockkObject(SummoningSpecialMoves)
        }
    }

    /** SPELER-20270102-16: the blue bar of a battle pet counts down to his special and ends in a green tick. */
    @Test
    fun `v5 a battle pet shows the time to his special and then the tick`() {
        mount(*v5)
        val dir = java.io.File("../../data/cfg/pets")
        Pets.load(java.io.File(dir, "pets.tsv"), java.io.File(dir, "pet_tiers.tsv"), java.io.File(dir, "pets_667.tsv"))
        val ahrim = BarrowsPets.Brother.AHRIM.variant!!.npc
        val pet = mockk<Npc>()
        every { pet.id } returns ahrim
        every { pet.getMaximumLifepoints() } returns 290
        every { pet.getCurrentLifepoints() } returns 290
        io.mockk.mockkObject(BarrowsPets)
        try {
            every { BarrowsPets.specialSeconds(player) } returns 68
            every { BarrowsPets.specialPoints(player) } returns 37
            FollowerDetailsStats.refresh(player, null, force = false, pet = pet)
            assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "1:08") in messages)
            assertTrue(at(FollowerDetailsWidgets.SPECIAL_FILL, 17) in messages)
            assertTrue(hidden(FollowerDetailsWidgets.TICK, true) in messages && hidden(FollowerDetailsWidgets.ORB_READY, true) in messages)

            messages.clear()
            every { BarrowsPets.specialSeconds(player) } returns 0
            FollowerDetailsStats.refresh(player, null, force = false, pet = pet)
            assertTrue(IfSetTextMessage(panel, FollowerDetailsWidgets.COMBAT_LEVEL, "") in messages)
            assertTrue(at(FollowerDetailsWidgets.READY_FILL, 0) in messages)
            assertTrue(hidden(FollowerDetailsWidgets.TICK, false) in messages && hidden(FollowerDetailsWidgets.ORB_READY, false) in messages)
        } finally {
            io.mockk.unmockkObject(BarrowsPets)
        }
    }

    @Test
    fun `v5 without a follower the bars are empty`() {
        mount(*v5)
        FollowerDetailsStats.refresh(player, null, force = true)
        for (id in listOf(FollowerDetailsWidgets.HP, FollowerDetailsWidgets.COMBAT_LEVEL)) assertTrue(IfSetTextMessage(panel, id, "N/A") in messages)
        for (id in listOf(FollowerDetailsWidgets.HP_FILL, FollowerDetailsWidgets.SPECIAL_FILL)) assertTrue(at(id, 44) in messages)
    }

    @Test
    fun `v4 combat bar is full at the strongest familiar`() {
        assertEquals(230, SummoningCombatLevels.levels.values.max())
        assertEquals(0, FollowerDetailsStats.combatFillY(230))
        assertEquals(0, FollowerDetailsStats.combatFillY(400))
        assertEquals(46, FollowerDetailsStats.combatFillY(26))
        assertEquals(52, FollowerDetailsStats.combatFillY(null))
    }
}
