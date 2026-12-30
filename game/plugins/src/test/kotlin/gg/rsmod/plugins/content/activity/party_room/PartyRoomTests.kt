package gg.rsmod.plugins.content.activity.party_room

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Audit 30-12: the chest and the lever of the Falador Party Room; nothing anybody gives may vanish. */
class PartyRoomTests {
    private val definitions = SummoningTestCache.definitions
    private val file: File = Files.createTempDirectory("party").resolve("party_room.json").toFile()

    private fun offered(vararg items: Pair<Int, Int>) =
        ItemContainer(definitions, PartyRoom.DEPOSIT_SIZE, ContainerStackType.NORMAL).apply { items.forEach { add(it.first, it.second) } }

    private fun count(items: ItemContainer) = items.rawItems.filterNotNull().groupBy { it.id }.mapValues { (_, v) -> v.sumOf { it.amount } }

    @Test
    fun `what is accepted lies in the chest and is still there after a restart`() {
        val chest = PartyRoom.Chest(definitions, file)
        val offered = offered(WHIP to 2, COINS to 5_000)
        assertTrue(chest.accept(offered))
        assertTrue(offered.isEmpty)
        assertEquals(mapOf(WHIP to 2, COINS to 5_000), count(chest.stored))
        assertEquals(mapOf(WHIP to 2, COINS to 5_000), count(PartyRoom.Chest(definitions, file).stored))
    }

    @Test
    fun `every item hangs in one balloon and what nobody bursts goes back`() {
        val chest = PartyRoom.Chest(definitions, file)
        chest.accept(offered(WHIP to 3, COINS to 100))
        chest.release()
        assertTrue(chest.stored.isEmpty)
        val tiles = (0 until 10).map { Tile(3040 + it, 3375, 0) }
        chest.fill(tiles)
        assertEquals(4, chest.balloons.values.count { it != null })
        // A crash in the middle of the party: nothing is gone.
        assertEquals(mapOf(WHIP to 3, COINS to 100), count(PartyRoom.Chest(definitions, file).stored))
        val whip = tiles.first { chest.balloons[it]?.id == WHIP }
        assertEquals(WHIP, chest.pop(whip)?.id)
        assertNull(chest.pop(whip), "a balloon gives its item once")
        chest.end()
        assertEquals(mapOf(WHIP to 2, COINS to 100), count(chest.stored))
        assertEquals(mapOf(WHIP to 2, COINS to 100), count(PartyRoom.Chest(definitions, file).stored))
    }

    @Test
    fun `more items than balloons stay in the chest, and a full chest leaves the rest with the player`() {
        val chest = PartyRoom.Chest(definitions, file)
        repeat(27) { assertTrue(chest.accept(offered(WHIP to 8))) }
        val rest = offered(WHIP to 1)
        assertFalse(chest.accept(rest))
        assertEquals(mapOf(WHIP to 1), count(rest))
        chest.release()
        chest.fill((0 until 100).map { Tile(3000 + it, 3375, 0) })
        assertEquals(mapOf(WHIP to 116), count(chest.stored))
        // Others filled the chest during the party: the balloons wait for the next one.
        repeat(13) { chest.accept(offered(WHIP to 8)) }
        chest.end()
        assertEquals(27 * 8 + 100, count(chest.stored).getValue(WHIP) + count(chest.dropping).getValue(WHIP))
    }

    private companion object {
        const val WHIP = 4151
        const val COINS = 995
    }
}
