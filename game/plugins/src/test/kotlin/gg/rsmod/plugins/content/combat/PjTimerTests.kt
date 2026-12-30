package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * N97 (owner VRAGEN 54 = B, 2026-10-21): 17 ticks (10.2 s) between players. SPELER-20261229-32: 8 ticks (4.8 s, OSRS Wiki "PJ timer") as soon as
 * a monster is on either side, so after a fight with one monster the next can be attacked as soon as in OSRS.
 */
class PjTimerTests {
    @Test
    fun `the PJ window is 17 ticks between players and 8 with a monster`() {
        val player = mockk<Player>()
        val npc = mockk<Npc>()
        assertEquals(17, Combat.pjTicks(player, player))
        assertEquals(8, Combat.pjTicks(npc, player))
        assertEquals(8, Combat.pjTicks(player, npc))
        assertEquals(8, Combat.pjTicks(npc, npc))
    }

    private val attrs = HashMap<Pawn, AttributeMap>()

    private fun <T : Pawn> fighting(pawn: T, target: Pawn?): T {
        val map = attrs.getOrPut(pawn) { AttributeMap() }
        every { pawn.attr } returns map
        map.remove(COMBAT_TARGET_FOCUS_ATTR)
        target?.let { map[COMBAT_TARGET_FOCUS_ATTR] = WeakReference(it) }
        return pawn
    }

    private fun player() = fighting(mockk<Player>(relaxed = true), null)

    private fun monster(owner: Player? = null) = fighting(mockk<Npc>(relaxed = true), null).also { every { it.owner } returns owner }

    @Test
    fun `in a safe zone a player may turn to the next monster at once and it may hit back`() {
        val player = player()
        val first = monster()
        val next = monster()
        fighting(player, next)
        assertTrue(safeZoneFrees(player, next, first, safe = true))
        assertFalse(safeZoneFrees(player, next, first, safe = false), "outside the safe zone the window stays")
    }

    @Test
    fun `in a safe zone a second monster does not join in by itself`() {
        val player = player()
        val first = monster()
        val second = monster()
        fighting(player, first)
        assertFalse(safeZoneFrees(player, second, first, safe = true))
        fighting(player, null)
        assertFalse(safeZoneFrees(player, second, first, safe = true))
    }

    @Test
    fun `the safe zone never opens a player to another player`() {
        val player = player()
        val pker = player()
        fighting(player, pker)
        assertFalse(safeZoneFrees(player, pker, monster(), safe = true))
    }

    @Test
    fun `in a safe zone a monster is free once nobody fights it any more`() {
        val monster = monster()
        val first = player()
        val other = player()
        assertTrue(safeZoneFrees(monster, other, first, safe = true))
        assertFalse(safeZoneFrees(monster, other, first, safe = false))
        fighting(first, monster)
        assertFalse(safeZoneFrees(monster, other, first, safe = true), "the first player still fights it")
        fighting(first, null)
        fighting(monster, first)
        assertFalse(safeZoneFrees(monster, other, first, safe = true), "it still fights the first player")
        fighting(monster, null)
        val pet = monster(owner = first)
        fighting(first, monster)
        assertFalse(safeZoneFrees(monster, other, pet, safe = true), "his pet hit it last, he still fights it")
    }
}
