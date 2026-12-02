package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.content.activity.cox.*
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * COX-TESTGATEN 06 (nachtrun 02-12). Wiki Muttadile / Meat tree: below half health they go to the meat tree and eat, at most three
 * times; tsps: a meal = 3 bites, 15% of max each; no tree = no meal.
 */
class MuttadilesEatTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
        every { it.random(2) } returns 0 // the 1-in-3 roll to go eating always succeeds
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")
    private val cls = MuttadilesRoom::class.java

    private fun mutt(hp: Int): Npc {
        var cur = hp
        return mockk<Npc>(relaxed = true).also { n ->
            every { n.getMaximumLifepoints() } returns 100
            every { n.getCurrentLifepoints() } answers { cur }
            every { n.setCurrentLifepoints(any()) } answers { cur = firstArg() }
            every { n.tile } returns Tile(3200, 3200)
            every { n.getSize() } returns 2
        }
    }

    private fun room(treeAlive: Boolean): MuttadilesRoom {
        val room = spyk(MuttadilesRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.MUTTADILES, 0, 0, CoxDirection.NORTH, 0)))
        val tree = mockk<Npc>(relaxed = true)
        cls.getDeclaredField("tree").apply { isAccessible = true }.set(room, tree)
        cls.getDeclaredField("treeTile").apply { isAccessible = true }.set(room, Tile(3201, 3200))
        every { room.alive(any()) } returns true
        every { room.alive(tree) } returns treeAlive
        return room
    }

    private fun call(room: MuttadilesRoom, name: String, n: Npc) = cls.getDeclaredMethod(name, Npc::class.java).apply { isAccessible = true }.invoke(room, n)
    private fun eatingNow(room: MuttadilesRoom, n: Npc) = (cls.getDeclaredField("eating").apply { isAccessible = true }.get(room) as Map<*, *>).containsKey(n)

    @Test fun `below half health a muttadile eats three bites of 15 percent`() {
        val room = room(treeAlive = true)
        val m = mutt(40)
        call(room, "considerEating", m)
        assertTrue(eatingNow(room, m))
        repeat(3) { call(room, "eat", m) }
        assertEquals(85, m.getCurrentLifepoints(), "40 + 3 x 15")
        assertFalse(eatingNow(room, m), "the meal is over after three bites")
    }

    @Test fun `no meal above half health, without a tree, or after three meals`() {
        val room = room(treeAlive = true)
        val healthy = mutt(60)
        call(room, "considerEating", healthy)
        assertFalse(eatingNow(room, healthy))
        val hungry = mutt(10)
        repeat(3) { call(room, "considerEating", hungry); repeat(3) { call(room, "eat", hungry) }; hungry.setCurrentLifepoints(10) }
        call(room, "considerEating", hungry)
        assertFalse(eatingNow(room, hungry), "at most three meals")
        val noTree = room(treeAlive = false)
        val m = mutt(10)
        call(noTree, "considerEating", m)
        assertFalse(eatingNow(noTree, m))
    }
}
