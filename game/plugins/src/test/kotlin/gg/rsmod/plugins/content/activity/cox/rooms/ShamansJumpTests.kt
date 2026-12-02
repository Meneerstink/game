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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * COX-TESTGATEN 07 deel sprong (nachtrun 02-12). Wiki Lizardman shaman: the jump attack lands on the player's tile area and hurts those
 * under it; tsps rsprox: cast 7152, landing 6946 6 ticks later beside the target (the 3x3 centred on where he stood), 20-25 to whoever is
 * within a tile of that spot. A blocked landing means no jump (the shaman uses another attack).
 */
class ShamansJumpTests {
    private val world = mockk<World>(relaxed = true).also {
        every { it.gameContext.npcStatCount } returns 5
        every { it.npcUpdateBlocks } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.npcUpdateBlocks
        every { it.definitions } returns gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions
        every { it.players.entries } returns arrayOfNulls<Player>(0)
        every { it.random(any<IntRange>()) } answers { firstArg<IntRange>().last } // the relaxed mock would answer 0
    }
    private val raid = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), world, "test")

    private fun setup(): Triple<ShamansRoom, Npc, Pair<Player, Player>> {
        val room = spyk(ShamansRoom(raid, 0, CoxLaidRoom(gg.rsmod.plugins.content.activity.cox.CoxRoom.LIZARDMEN_SHAMAN, 0, 0, CoxDirection.NORTH, 0)))
        val shaman = Npc(1, Tile(3210, 3210), world)
        every { room.alive(shaman) } returns true
        room.fighters[shaman] = CoxRoom.Fighter(4, 8)
        val target = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3200, 3200) }
        val corner = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3201, 3201) }
        val far = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3203, 3200) }
        every { room.raiders() } returns listOf(target, corner, far)
        every { room.damage(any(), any(), any(), any()) } returns Unit
        return Triple(room, shaman, target to far)
    }

    private fun jump(room: ShamansRoom, npc: Npc, p: Player): Boolean =
        ShamansRoom::class.java.getDeclaredMethod("jump", Npc::class.java, Player::class.java).apply { isAccessible = true }.invoke(room, npc, p) as Boolean

    private fun cycle(room: CoxRoom, n: Int) {
        val m = CoxRoom::class.java.declaredMethods.first { it.name.startsWith("cycle") }.apply { isAccessible = true }
        repeat(n) { m.invoke(room) }
    }

    @Test fun `the jump lands beside the target after 6 ticks and hurts all raiders in the 3x3`() {
        val (room, shaman, players) = setup()
        val (target, far) = players
        val corner = room.raiders().single { it.tile == Tile(3201, 3201) }
        val upstairs = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3200, 3200, 1) }
        every { room.raiders() } returns listOf(target, corner, far, upstairs)
        every { room.onTick() } returns Unit
        assertTrue(jump(room, shaman, target))
        cycle(room, ShamansRoom.JUMP_TICKS)
        verify(exactly = 0) { room.damage(shaman, target, any(), any()) }
        cycle(room, 1)
        assertEquals(Tile(3199, 3199), shaman.tile, "he lands on the south-west corner of the 3x3 around the target")
        verify(exactly = 1) { room.damage(shaman, target, match { it in 20..25 }, any()) }
        verify(exactly = 1) { room.damage(shaman, corner, match { it in 20..25 }, any()) }
        verify(exactly = 0) { room.damage(shaman, far, any(), any()) }
        verify(exactly = 0) { room.damage(shaman, upstairs, any(), any()) }
    }

    /** tsps timing (hands up 7159 after 6 ticks, burst 2 later); Wiki Spawn (lizardman shaman): they approach a player, 5-10 in a 5x5. */
    @Test fun `three spawns walk to the target and burst 8 ticks later for 5-10 in a 5x5`() {
        val (room, shaman, players) = setup()
        val (target, edge) = players // (3203,3200) = two tiles from the spawns' tile (3201,3201): the edge of the 5x5
        val far = mockk<Player>(relaxed = true).also { every { it.tile } returns Tile(3204, 3201) }
        val raiders = room.raiders()
        every { room.raiders() } returns raiders + far
        every { room.onTick() } returns Unit
        val made = mutableListOf<Npc>()
        every { room.spawn(any(), any(), any(), any(), any()) } answers {
            mockk<Npc>(relaxed = true).also { n ->
                every { n.tile } returns secondArg<Tile>(); every { n.isSpawned() } returns true; every { room.alive(n) } returns true; made += n
            }
        }
        every { room.remove(any()) } returns Unit
        // Spawn offsets (-2..2): one tile east of the target (the stub's default 'last' would put them all two tiles diagonally away).
        every { world.random(-2..2) } returns 1
        ShamansRoom::class.java.getDeclaredMethod("spawns", Player::class.java).apply { isAccessible = true }.invoke(room, target)
        assertEquals(3, made.size, "three spawns")
        made.forEach { n -> assertTrue(kotlin.math.abs(n.tile.x - 3200) <= 2 && kotlin.math.abs(n.tile.z - 3200) <= 2, "spawn ${n.tile} within 2 tiles of the target") }
        cycle(room, 8)
        verify(exactly = 0) { room.remove(any()) }
        cycle(room, 1)
        made.forEach { n -> verify(exactly = 1) { room.remove(n) } }
        made.forEach { n -> verify(exactly = 5) { n.walkTo(Tile(3200, 3200), any(), any()) } }
        // The three raiders within two tiles (on it, diagonal, at the edge) take 5-10 from each of the three bursts; three tiles off nothing.
        raiders.forEach { r -> verify(exactly = 3) { room.damage(null, r, match { it in 5..10 }, any()) } }
        check(edge in raiders)
        verify(exactly = 0) { room.damage(any(), far, any(), any()) }
        verify(exactly = 0) { room.damage(null, any(), match { it > 10 }, any()) }
        check(target.tile == Tile(3200, 3200))
        check(shaman.tile == Tile(3210, 3210))
    }

    @Test fun `a blocked landing means no jump`() {
        val (room, shaman, players) = setup()
        every { world.collision.isBlocked(any(), any(), any()) } returns true
        assertFalse(jump(room, shaman, players.first))
        cycle(room, ShamansRoom.JUMP_TICKS + 1)
        assertEquals(Tile(3210, 3210), shaman.tile)
    }
}
