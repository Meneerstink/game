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

/**
 * COX-TESTGATEN 09 rest (nachtrun 02-12). OSRS Wiki Great Olm: crystal burst - a crystal grows under each player and, if they are still on
 * it, hits 10-40 and pushes them aside; acid pools hurt (3-6) and poison whoever stands in one; lightning bolts sweep the floor and hit
 * 15-25, switch off protection prayers; falling crystals follow a target and hit 15-20 if it stays on the tile.
 */
class OlmSpecialsTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
        every { it.random(any<IntRange>()) } answers { firstArg<IntRange>().last }
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(relaxed = true), world, "test")
    private val cls = OlmRoom::class.java

    private fun room(vararg raiders: Player): OlmRoom {
        val room = spyk(OlmRoom(raid, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.FLOOR_END_DOWNSTAIRS, 0, 0, CoxDirection.NORTH, 0)), recordPrivateCalls = true)
        every { room["olmRaiders"]() } returns raiders.toList()
        every { room["inChamber"](any<Tile>()) } returns true
        every { room.damage(any(), any(), any(), any()) } returns Unit
        every { room.placeLoc(any(), any(), any(), any()) } returns null
        every { room.removeLoc(any()) } returns Unit
        val head = Npc(1, Tile(3200, 3220), world).also { it.setCurrentLifepoints(800) }
        cls.getDeclaredField("head").apply { isAccessible = true }.set(room, head)
        every { room.alive(any()) } returns true
        return room
    }

    private fun player(x: Int, z: Int) = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(x, z, 0); every { it.isOnline } returns true; every { it.attr } returns gg.rsmod.game.model.attr.AttributeMap() }
    private fun call(room: OlmRoom, name: String) = cls.getDeclaredMethod(name).apply { isAccessible = true }.invoke(room)
    private fun cycle(room: CoxRoom, n: Int) {
        val m = CoxRoom::class.java.declaredMethods.first { it.name.startsWith("cycle") }.apply { isAccessible = true }
        repeat(n) { m.invoke(room) }
    }

    @Test fun `crystal burst hits 10-40 whoever is still on the crystal 3 ticks later and nobody who stepped off`() {
        val stays = player(3200, 3200)
        val room = room(stays)
        call(room, "crystalBurst")
        repeat(2) { call(room, "tickClusters") }
        verify(exactly = 0) { room.damage(any(), stays, any(), any()) }
        call(room, "tickClusters")
        verify(exactly = 1) { room.damage(any(), stays, match { it in 10..40 }, any()) }
    }

    @Test fun `standing in an acid pool hurts 3-6 (poison = extension, not verified here)`() {
        val inPool = player(3201, 3201)
        val beside = player(3203, 3201)
        val room = room(inPool, beside)
        cls.getDeclaredMethod("addPool", Tile::class.java).apply { isAccessible = true }.invoke(room, Tile(3201, 3201, 0))
        call(room, "tickPools")
        verify(exactly = 1) { room.damage(any(), inPool, match { it in 3..6 }, any()) }
        verify(exactly = 0) { room.damage(any(), beside, any(), any()) }
    }

    @Test fun `falling crystals hit the target 15-20 while it stands still`() {
        val target = player(3205, 3205)
        val room = room(target)
        every { room["everyone"](any<Int>()) } returns listOf(target)
        every { room.onTick() } returns Unit
        call(room, "fallingCrystals")
        cycle(room, 6)
        verify(atLeast = 1) { room.damage(any(), target, match { it in 15..20 }, any()) }
    }
}
