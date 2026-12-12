package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PyramidPlunderTests {
    private val tile = Tile(1927, 4468)

    @Test
    fun `every room passes its trap between two free tiles near the entry`() {
        PlunderRules.rooms.forEachIndexed { room, data ->
            val entry = PlunderRules.spearEntryTiles[room]
            val safe = PlunderRules.safeSpearTiles[room]
            val trap = PlunderRules.spearTiles[room]
            assertFalse(entry in trap || safe in trap, "room ${room + 1}")
            assertEquals(3, entry.getDistance(safe), "room ${room + 1}")
            assertTrue(data.entry.getDistance(entry) < data.entry.getDistance(safe), "room ${room + 1}: $entry is the entry side")
            assertTrue(data.entry.getDistance(entry) <= PyramidPlunder.SPEAR_REACH, "room ${room + 1}")
        }
    }

    @Test
    fun `double clicking the same urn awards once`() {
        val run = PlunderRun(500)
        var rewards = 0
        val action = PlunderRun.Action(tile, 13) {
            if (run.claim(16518, 13)) rewards++
        }
        assertTrue(run.begin(action, 10))
        assertFalse(run.begin(action, 10))
        run.complete(13, tile)
        assertFalse(run.claim(16518, 14))
        assertEquals(1, rewards)
    }

    @Test
    fun `closing a run on logout invalidates its pending reward`() {
        val run = PlunderRun(500)
        var completed = false
        assertTrue(run.begin(PlunderRun.Action(tile, 13) { completed = true }, 10))
        run.close()
        run.complete(13, tile)
        assertFalse(run.claim(16518, 13))
        assertFalse(completed)
    }

    @Test
    fun `a full inventory drops one private artefact at the player`() {
        val player = mockk<Player>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns tile
        every { player.uid } returns PlayerUID("plunder-test")
        every { player.attr } returns AttributeMap()
        every { player.inventory.add(Items.IVORY_COMB, 1).hasSucceeded() } returns false

        PyramidPlunder.award(player, Items.IVORY_COMB)

        verify(exactly = 1) {
            world.spawn(match<GroundItem> { it.item == Items.IVORY_COMB && it.amount == 1 && it.tile == tile && !it.isPublic() })
        }
    }

    @Test
    fun `two players can search the same urn independently`() {
        val first = PlunderRun(500)
        val second = PlunderRun(500)
        assertTrue(first.claim(16518, 15))
        assertTrue(second.claim(16518, 15))
        assertFalse(first.claim(16518, 16))
        assertFalse(second.claim(16518, 16))
    }

    @Test
    fun `a search that matures at the deadline gives no reward`() {
        val run = PlunderRun(500)
        var completed = false
        assertTrue(run.begin(PlunderRun.Action(tile, 500) { completed = true }, 497))
        run.complete(500, tile)
        assertFalse(run.claim(16518, 500))
        assertFalse(completed)
    }

    @Test
    fun `room loot rolls produce all nine Templeton artefacts`() {
        val loot = PlunderRules.rooms.indices.flatMap { room ->
            val urns = (0..49).flatMap { category ->
                (0..2).map { outcome -> PlunderRules.urnArtefact(room) { bound -> if (bound == 50) category else outcome } }
            }
            val chest = (0..3).map { outcome -> PlunderRules.containerArtefact(room, true) { outcome } }
            val sarcophagus = (0..3).map { outcome -> PlunderRules.containerArtefact(room, false) { outcome } }
            urns + chest + sarcophagus
        }.toSet()
        assertEquals(setOf(9026, 9028, 9030, 9032, 9034, 9036, 9038, 9040, 9042), loot)
    }
}
