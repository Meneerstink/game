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
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * COX-MUTT-ZICHTLIJN (nachtrun 04-12, owner report 03-12): the small muttadile shot through the vines at a raider standing in the
 * entrance. OSRS Wiki 'Line of sight': an NPC needs line of sight for ranged and magic attacks, as CoxRoom.fight already demanded.
 * Out of melee reach without sight the muttadile walks towards the raider and does not attack.
 */
class MuttadilesSightTests {
    private var sight = true
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
        every { it.collision.raycast(any(), any(), projectile = true) } answers { sight }
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")
    private val cls = MuttadilesRoom::class.java
    private val raider = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3200, 3205) }
    private val mutt = mockk<Npc>(relaxed = true).also {
        every { it.tile } returns Tile(3200, 3200)
        every { it.getSize() } returns 2
    }

    private fun room(): MuttadilesRoom {
        val room = spyk(MuttadilesRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.MUTTADILES, 0, 0, CoxDirection.NORTH, 0)))
        every { room.nearest(mutt) } returns raider
        every { room.meleeReach(mutt, any()) } returns false
        every { room.distance(any(), mutt) } returns 4
        every { room.scaled(any()) } returns null // stop right after the attack decision
        return room
    }

    private fun fight(room: MuttadilesRoom) = cls.getDeclaredMethod("fightOne", Npc::class.java).apply { isAccessible = true }.invoke(room, mutt)
    private fun attackTimed(room: MuttadilesRoom) = (cls.getDeclaredField("next").apply { isAccessible = true }.get(room) as Map<*, *>).containsKey(mutt)

    @Test fun `without line of sight the muttadile walks towards the raider and does not shoot`() {
        sight = false
        val room = room()
        fight(room)
        assertFalse(attackTimed(room), "no ranged/magic attack through the vines")
        verify { mutt.walkTo(Tile(3200, 3205)) }
    }

    @Test fun `a hit from far away wakes the sleeping small muttadile`() {
        val room = room()
        cls.getDeclaredField("small").apply { isAccessible = true }.set(room, mutt)
        val woken = cls.getDeclaredField("woken").apply { isAccessible = true }
        assertFalse(woken.getBoolean(room))
        val hit = gg.rsmod.game.model.Hit.Builder().addHit(5, 0).build().also { it.source = raider }
        room.incoming(mutt, hit)
        org.junit.jupiter.api.Assertions.assertTrue(woken.getBoolean(room))
    }

    @Test fun `with line of sight in range it stops and attacks`() {
        sight = true
        val room = room()
        fight(room)
        assertTrue(attackTimed(room), "in range with sight the attack is timed")
        verify(exactly = 0) { mutt.walkTo(any<Tile>()) }
    }

    @Test fun `only raiders in sight are eligible for submerged magic`() {
        val hidden = mockk<Player>(relaxed = true)
        val hiddenTile = Tile(3201, 3205)
        every { hidden.tile } returns hiddenTile
        every { world.collision.raycast(mutt.tile, raider.tile, projectile = true) } returns true
        every { world.collision.raycast(mutt.tile, hiddenTile, projectile = true) } returns false
        every { world.random(1..3) } returns 2 // neither eligible roll will actually launch a projectile
        val room = room()
        every { room.raiders() } returns listOf(hidden, raider)
        every { room.scaled(mutt) } returns CoxScaled(100, IntArray(5), 25)

        cls.getDeclaredMethod("erratic", Npc::class.java).apply { isAccessible = true }.invoke(room, mutt)

        verify(exactly = 1) { world.random(1..3) }
    }
}
