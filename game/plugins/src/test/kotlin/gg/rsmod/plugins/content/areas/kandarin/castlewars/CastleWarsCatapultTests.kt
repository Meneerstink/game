package gg.rsmod.plugins.content.areas.kandarin.castlewars

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsCatapult.Catapult
import gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsCatapult.Square
import gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsCatapult.State
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SNELPLAN 31-12 (list 268): OSRS Wiki "Catapult (Castle Wars)" and the squares of interface 54 of this cache. */
class CastleWarsCatapultTests {
    private val spawned = mutableListOf<GameObject>()
    private val world = mockk<World>(relaxed = true).also { every { it.spawn(any<GameObject>()) } answers { spawned += firstArg<GameObject>() } }
    private val saradomin = DynamicObject(Catapult.SARADOMIN.working, 10, 1, CastleWarsCatapult.tileOf(Catapult.SARADOMIN))

    private fun player(team: CastleWarsTeam, carries: Int = -1) =
        mockk<Player>(relaxed = true).also {
            every { it.attr } returns AttributeMap().also { a -> a[CW_TEAM] = team; a[CW_PLAYING] = true }
            every { it.world } returns world
            every { it.tile } returns Tile(2413, 3090)
            every { it.inventory.contains(any<Int>()) } answers { firstArg<Int>() == carries }
            every { it.inventory.remove(any<Int>(), any(), any(), any()).hasSucceeded() } answers { true }
        }

    @AfterTest fun clear() {
        CastleWarsRound.playing.values.forEach { it.clear() }
        CastleWarsRound.reset()
    }

    @Test fun `the 56 squares lie on the arena as the window draws them, without the castles`() {
        assertEquals(56, CastleWarsCatapult.SQUARES.size)
        assertEquals(Square(3, 1), CastleWarsCatapult.SQUARES[25])
        assertEquals(Square(1, 3), CastleWarsCatapult.SQUARES[49])
        assertEquals(Square(6, 8), CastleWarsCatapult.SQUARES[135])
        assertEquals(Square(1, 8), CastleWarsCatapult.squareAt(Tile(2368, 3072)))
        assertNull(CastleWarsCatapult.squareAt(Tile(2370, 3134)), "Zamorak's castle")
        assertNull(CastleWarsCatapult.squareAt(Tile(2430, 3073)), "Saradomin's castle")
    }

    @Test fun `only the enemy destroys a catapult and a toolkit repairs it`() {
        assertFalse(CastleWarsCatapult.blowUp(player(CastleWarsTeam.SARADOMIN), Catapult.SARADOMIN, saradomin))
        assertTrue(CastleWarsCatapult.blowUp(player(CastleWarsTeam.ZAMORAK), Catapult.SARADOMIN, saradomin))
        assertEquals(Catapult.SARADOMIN.damaged, spawned.last().id)
        assertEquals(saradomin.tile, spawned.last().tile)
        assertTrue(CastleWarsCatapult.isDestroyed(CastleWarsTeam.SARADOMIN) && !CastleWarsCatapult.isDestroyed(CastleWarsTeam.ZAMORAK))
        assertFalse(CastleWarsCatapult.repair(player(CastleWarsTeam.SARADOMIN), Catapult.SARADOMIN, spawned.last()), "no toolkit")
        assertTrue(CastleWarsCatapult.repair(player(CastleWarsTeam.SARADOMIN, Items.TOOLKIT_4051), Catapult.SARADOMIN, spawned.last()))
        assertEquals(Catapult.SARADOMIN.working, spawned.last().id)
        assertEquals(State.WORKING, CastleWarsCatapult.state(Catapult.SARADOMIN))
    }

    @Test fun `a burning catapult is put out with water and a new game starts with whole ones`() {
        assertTrue(CastleWarsCatapult.setAlight(player(CastleWarsTeam.ZAMORAK), Catapult.SARADOMIN, saradomin))
        assertEquals(State.BURNING, CastleWarsCatapult.state(Catapult.SARADOMIN))
        assertTrue(CastleWarsCatapult.putOut(player(CastleWarsTeam.SARADOMIN), Catapult.SARADOMIN, spawned.last()))
        assertEquals(State.WORKING, CastleWarsCatapult.state(Catapult.SARADOMIN))
        assertTrue(CastleWarsCatapult.setAlight(player(CastleWarsTeam.ZAMORAK), Catapult.SARADOMIN, saradomin))
        CastleWarsRound.reset()
        assertEquals(Catapult.SARADOMIN.working, spawned.last().id)
        assertEquals(State.WORKING, CastleWarsCatapult.state(Catapult.SARADOMIN))
    }

    @Test fun `a rock does 5 to 15 of the 99 hitpoints, to both teams within two tiles`() {
        fun at(tile: Tile, team: CastleWarsTeam, hits: MutableList<Hit>) =
            mockk<Player>(relaxed = true).also {
                every { it.tile } returns tile
                every { it.addHit(capture(hits)) } returns Unit
                CastleWarsRound.playing[team]!!.add(it)
            }
        val near = mutableListOf<Hit>()
        val far = mutableListOf<Hit>()
        CastleWarsRound.matchRunning = true
        at(Tile(2398, 3110), CastleWarsTeam.ZAMORAK, near)
        at(Tile(2396, 3106), CastleWarsTeam.SARADOMIN, near)
        at(Tile(2399, 3108), CastleWarsTeam.ZAMORAK, far)
        for (roll in listOf(5, 15)) {
            every { world.random(any<IntRange>()) } answers { assertEquals(5..15, firstArg<IntRange>()); roll }
            near.clear()
            CastleWarsCatapult.land(world, Tile(2396, 3108))
            assertEquals(listOf(roll, roll), near.map { hit -> hit.hitmarks.sumOf { it.damage } })
        }
        assertTrue(far.isEmpty(), "three tiles away")
    }

    @Test fun `it fires at a chosen square only, with a rock, by its own team`() {
        val gunner = player(CastleWarsTeam.SARADOMIN)
        assertFalse(CastleWarsCatapult.fire(gunner), "nothing chosen")
        CastleWarsCatapult.aim(gunner, 49)
        assertTrue(CastleWarsCatapult.fire(gunner))
        CastleWarsCatapult.blowUp(player(CastleWarsTeam.ZAMORAK), Catapult.SARADOMIN, saradomin)
        assertFalse(CastleWarsCatapult.fire(gunner), "damaged")
    }
}
