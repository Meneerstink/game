package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.content.activity.cox.CoxDirection
import gg.rsmod.plugins.content.activity.cox.CoxLaidRoom
import gg.rsmod.plugins.content.activity.cox.CoxLayout
import gg.rsmod.plugins.content.activity.cox.CoxRaid
import gg.rsmod.plugins.content.activity.cox.CoxRoom as RoomKind
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

class CoxHitpointRegenerationTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
    }
    private val map = mockk<InstancedMap>().also {
        every { it.area } returns Area(3199, 3199, 3201, 3201)
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), map, world, "test")
    private var deaths = 0
    private val room = object : CoxRoom(raid, 0, CoxLaidRoom(RoomKind.GUARDIANS, 0, 0, CoxDirection.NORTH, 0)) {
        override fun onNpcDeath(npc: Npc) { deaths++ }
    }

    private fun npc(osrsId: Int, hp: Int): Npc {
        val npc = Npc(1, Tile(3200, 3200), world)
        npc.index = room.npcs.size + 1
        room.configure(npc, osrsId)
        npc.combatDef = npc.combatDef.copy(lifepoints = 100)
        npc.setCurrentLifepoints(hp)
        room.npcs += npc
        return npc
    }

    @Test
    fun `each encounter form heals one hitpoint per OSRS interval`() {
        val intervals = mapOf(
            7569 to 8, 7563 to 15, 7562 to 15, 7566 to 10, 7568 to 9, 7543 to 15,
            7573 to 20, 7606 to 25, 7576 to 1, 7530 to 10, 7533 to 45, 7538 to 16,
            7548 to 100, 7528 to 100,
        )
        val monsters = intervals.keys.associateWith { npc(it, 5) }
        val noRegen = listOf(7534, 7539, 7554, 7553, 7555).map { npc(it, 50) }
        val atMax = npc(7569, 100)
        val dead = npc(7569, 0)
        val removed = npc(7569, 5).also { it.index = -1 }
        repeat(101) { tick ->
            room.cycle()
            for ((id, interval) in intervals) {
                assertEquals(minOf(100, 5 + tick / interval), monsters.getValue(id).getCurrentLifepoints(), "$id at tick $tick")
            }
        }
        noRegen.forEach { assertEquals(50, it.getCurrentLifepoints()) }
        assertEquals(100, atMax.getCurrentLifepoints())
        assertEquals(0, dead.getCurrentLifepoints())
        assertEquals(5, removed.getCurrentLifepoints())
        assertEquals(2, deaths)
        assertEquals(0, raid.points.size)
    }

    @Test
    fun `portal healing does not award points again for the same hitpoints`() {
        val portal = npc(7533, 100)
        val player = mockk<Player>().also {
            every { it.username } returns "raider"
            every { it.tile } returns portal.tile
        }
        fun damage(amount: Int) {
            val hit = Hit.Builder().addHit(amount, 0).build().also { it.source = player }
            portal.hitModifier!!.invoke(hit)
            portal.setCurrentLifepoints(portal.getCurrentLifepoints() - amount)
        }

        damage(10)
        repeat(46) { room.cycle() }
        assertEquals(91, portal.getCurrentLifepoints())
        assertEquals(50, raid.totalPoints())
        damage(1)
        assertEquals(50, raid.totalPoints())
        damage(2)
        assertEquals(60, raid.totalPoints())
    }

    @Test
    fun `late spawns get a full interval and completed encounters stop regeneration`() {
        repeat(5) { room.cycle() }
        val guardian = npc(7569, 5)
        repeat(5) { room.cycle() }
        room.configure(guardian, 7570, keepHp = true)
        repeat(3) { room.cycle() }
        assertEquals(5, guardian.getCurrentLifepoints())
        room.cycle()
        assertEquals(6, guardian.getCurrentLifepoints())
        room.clearExit()
        repeat(16) { room.cycle() }
        assertEquals(6, guardian.getCurrentLifepoints())
    }
}
