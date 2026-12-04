package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.activity.cox.*
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * COX-TESTGATEN 09 (deel, nachtrun 02-12). OSRS Wiki Great Olm: the head takes a third from Magic, the left claw a third from Magic and
 * Ranged, the right claw a third from Ranged; a clenched left claw can't be hurt; the head can't die before the final stand.
 */
class OlmRoomTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")
    private val room = OlmRoom(raid, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.FLOOR_END_DOWNSTAIRS, 0, 0, CoxDirection.NORTH, 0))
    private val head = Npc(1, Tile(3200, 3200), world).also { it.setCurrentLifepoints(1000) }
    private val left = Npc(2, Tile(3200, 3210), world).also { it.setCurrentLifepoints(1000) }
    private val right = Npc(3, Tile(3200, 3190), world).also { it.setCurrentLifepoints(1000) }
    private val p = mockk<Player>(relaxed = true)

    init {
        f("head").set(room, head); f("leftClaw").set(room, left); f("rightClaw").set(room, right)
    }

    private fun f(name: String) = OlmRoom::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun dealt(npc: Npc, style: CombatClass, dmg: Int = 60): Int {
        val hit = Hit.Builder().addHit(dmg, 0).build()
        hit.source = p; hit.sourceCombatClass = style
        room.incoming(npc, hit)
        return hit.hitmarks.sumOf { it.damage }
    }

    @Test fun `olm parts take a third from their weak styles`() {
        assertEquals(19, dealt(head, CombatClass.MAGIC))
        assertEquals(60, dealt(head, CombatClass.RANGED))
        assertEquals(60, dealt(head, CombatClass.MELEE))
        assertEquals(19, dealt(left, CombatClass.MAGIC))
        assertEquals(19, dealt(left, CombatClass.RANGED))
        assertEquals(60, dealt(left, CombatClass.MELEE))
        assertEquals(19, dealt(right, CombatClass.RANGED))
        assertEquals(60, dealt(right, CombatClass.MAGIC))
    }

    @Test fun `a clenched left claw takes nothing`() {
        f("clenched").setBoolean(room, true)
        assertEquals(0, dealt(left, CombatClass.MELEE))
        verify { p.message("The Great Olm is currently protecting its left claw! You cannot see a way to attack it successfully.") }
    }

    /** HERCONTROLE-COX 16: a fallen claw (last phase) is out of the fight; a further hit used to kill it for good. */
    @Test fun `a fallen claw takes nothing until it regrows`() {
        @Suppress("UNCHECKED_CAST")
        val down = f("downAt").get(room) as HashMap<Npc, Int>
        right.setCurrentLifepoints(1)
        down[right] = 34
        assertEquals(0, dealt(right, CombatClass.MELEE))
        assertEquals(0, dealt(right, CombatClass.MAGIC))
        assertEquals(60, dealt(left, CombatClass.MELEE))
        down.remove(right)
        right.setCurrentLifepoints(1000)
        assertEquals(60, dealt(right, CombatClass.MELEE))
    }

    /** COX-TESTGATEN/26, OSRS Wiki Chambers of Xeric (points): no points for a regrown claw or the head before the final phase. */
    @Test fun `regrown claw and pre-final head pay no points`() {
        assertEquals(false, room.paysPoints(head))
        assertEquals(true, room.paysPoints(left))
        assertEquals(true, room.paysPoints(right))
        @Suppress("UNCHECKED_CAST")
        val regrown = f("regrown").get(room) as HashSet<Npc>
        regrown += right
        assertEquals(false, room.paysPoints(right))
        assertEquals(true, room.paysPoints(left))
    }

    @Test fun `the head stays at 1 hitpoint before the final stand`() {
        head.setCurrentLifepoints(30)
        assertEquals(29, dealt(head, CombatClass.MELEE, 50))
    }
}
