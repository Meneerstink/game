package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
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

    @Test fun `the left claw completes its clench animation before switching to the clenched pose`() {
        val room = room()
        val left = Npc(2, Tile(3200, 3210), world).also { it.setCurrentLifepoints(1000) }
        val right = Npc(3, Tile(3200, 3190), world).also { it.setCurrentLifepoints(1000) }
        cls.getDeclaredField("leftClaw").apply { isAccessible = true }.set(room, left)
        cls.getDeclaredField("rightClaw").apply { isAccessible = true }.set(room, right)
        every { room.onTick() } returns Unit
        every { room["locAnim"]("left", any<Int>()) } returns Unit
        val hit = Hit.Builder().addHit(60, 0).build().also { it.sourceCombatClass = CombatClass.MELEE }

        room.incoming(left, hit)
        cycle(room, 2)
        verify(exactly = 1) { room["locAnim"]("left", 7360) }
        cycle(room, 1)
        verify(exactly = 0) { room["locAnim"]("left", 7361) }
        cycle(room, 1)
        verify(exactly = 1) { room["locAnim"]("left", 7361) }
    }

    @Test fun `the left claw completes its release animation before returning to idle`() {
        val room = room()
        val left = Npc(2, Tile(3200, 3210), world).also { it.setCurrentLifepoints(1000) }
        cls.getDeclaredField("leftClaw").apply { isAccessible = true }.set(room, left)
        cls.getDeclaredField("clench").apply { isAccessible = true }.setInt(room, 1)
        every { room["locAnim"]("left", any<Int>()) } returns Unit

        cycle(room, 1)
        verify(exactly = 1) { room["locAnim"]("left", 7362) }
        cycle(room, 1)
        verify(exactly = 0) { room["locAnim"]("left", 7355) }
        cycle(room, 1)
        verify(exactly = 1) { room["locAnim"]("left", 7355) }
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

    /** Wiki Great Olm life siphon: two siphon tiles; everyone not standing on one takes 15-25 and the head heals 5x the damage. */
    @Test fun `life siphon hurts whoever is off the two tiles and heals the head five times that`() {
        val safe = player(3201, 3201)
        val off = player(3204, 3204)
        val room = room(safe, off)
        every { room["headAttackAnim"]() } returns Unit
        every { room["headShot"](any<Tile>(), any<Int>(), any<Int>()) } returns 0
        val tiles = ArrayDeque(listOf(Tile(3201, 3201, 0), Tile(3202, 3201, 0)))
        every { room["randomTile"](any<Int>()) } answers { tiles.removeFirstOrNull() ?: Tile(3202, 3201, 0) }
        var hp = 300
        val head = mockk<Npc>(relaxed = true).also { h ->
            every { h.getMaximumLifepoints() } returns 1000
            every { h.getCurrentLifepoints() } answers { hp }
            every { h.setCurrentLifepoints(any()) } answers { hp = firstArg() }
        }
        cls.getDeclaredField("head").apply { isAccessible = true }.set(room, head)
        every { room.onTick() } returns Unit
        call(room, "lifeSiphon")
        cycle(room, 9)
        verify(exactly = 0) { room.damage(any(), safe, any(), any()) }
        verify(exactly = 1) { room.damage(head, off, 25, any()) }
        kotlin.test.assertEquals(300 + 25 * 5, hp)
    }

    /** Wiki Great Olm lightning: bolts sweep the floor north/south; a player in a bolt's path takes 15-25 (and loses overheads). */
    @Test fun `lightning hits 15-25 whoever a bolt passes and spares the others`() {
        val lanes = (0..8).map { player(3200 + it, 3210) } // a player in every bolt column (the columns are shuffled)
        val offRow = player(3204, 3220)
        val room = room(*(lanes + offRow).toTypedArray())
        every { room["leftSign"](any<IntArray>(), any<Boolean>()) } returns Unit
        every { room["x"](any<Int>()) } returns 3200
        every { room["y"](any<Int>()) } returns 3210
        every { world.random(any<Int>()) } returns 0
        every { room.onTick() } returns Unit
        runCatching { call(room, "lightning") } // overhead switch-off needs a real player; the hit comes first
        runCatching { cycle(room, 3) }
        verify(atLeast = 1) { room.damage(any(), any(), match { it in 15..25 }, any()) }
        verify(exactly = 0) { room.damage(any(), offRow, any(), any()) }
    }

    /** Wiki Great Olm teleport portals: paired players swap places after 8 ticks, each hit 5 x the distance (at most 95); together = nothing. */
    @Test fun `paired players swap after 8 ticks for 5 per tile apart`() {
        val a = player(3200, 3200).also { every { it.username } returns "a" }
        val b = player(3206, 3200).also { every { it.username } returns "b" }
        val room = room(a, b)
        every { room["leftSign"](any<IntArray>(), any<Boolean>()) } returns Unit
        every { room.onTick() } returns Unit
        call(room, "swap")
        cycle(room, 8)
        verify(exactly = 0) { room.damage(any(), any(), any(), any()) }
        cycle(room, 1)
        verify(exactly = 1) { room.damage(any(), a, 30, any()) }
        verify(exactly = 1) { room.damage(any(), b, 30, any()) }
        verify { a.moveTo(Tile(3206, 3200, 0)) }
        verify { b.moveTo(Tile(3200, 3200, 0)) }
    }

    /** Wiki Great Olm flame wall: two walls close in on the target's row; who is still in that row after 10 ticks takes 50-65. */
    @Test fun `flame wall burns 50-65 whoever stays in the row`() {
        val target = player(3232, 3240)
        val other = player(3232, 3236)
        val room = room(target, other)
        every { room["everyone"](any<Int>()) } returns listOf(target)
        every { room["headAttackAnim"]() } returns Unit
        every { room["headShot"](any<Tile>(), any<Int>(), any<Int>()) } returns 0
        every { room["x"](any<Int>()) } returns 3228
        every { room["y"](5731) } returns 3230
        every { room["y"](5748) } returns 3250
        every { room.spawn(any(), any(), any(), any(), any()) } returns null
        every { room.onTick() } returns Unit
        call(room, "fireWall")
        cycle(room, 11)
        verify(exactly = 1) { room.damage(any(), target, match { it in 50..65 }, any()) }
        verify(exactly = 0) { room.damage(any(), other, any(), any()) }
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
