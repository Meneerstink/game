package gg.rsmod.plugins.content.areas.asgarnia

import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** OSRS Wiki "Wine of Zamorak": damage table, and the monks of Asgarnia's Chaos Temple. */
class ZamorakWineTests {
    private fun monk(tile: Tile, npcId: Int = Npcs.MONK_OF_ZAMORAK, dead: Boolean = false): Npc {
        val npc = mockk<Npc>(relaxed = true)
        every { npc.id } returns npcId
        every { npc.tile } returns tile
        every { npc.isAlive() } returns !dead
        every { npc.invisible } returns false
        return npc
    }

    @Test fun `the wine burns harder with more Hitpoints`() {
        assertEquals(listOf(1, 1, 2, 2, 3, 3, 4, 4, 5, 5), listOf(1, 19, 20, 39, 40, 59, 60, 79, 80, 99).map(ZamorakWine::damage))
    }

    @Test fun `only the wine of the two temples counts`() {
        assertTrue(ZamorakWine.isSpawn(Items.WINE_OF_ZAMORAK, ZamorakWine.ASGARNIA))
        assertTrue(ZamorakWine.isSpawn(Items.WINE_OF_ZAMORAK, ZamorakWine.WILDERNESS))
        assertFalse(ZamorakWine.isSpawn(Items.WINE_OF_ZAMORAK, Tile(3200, 3200, 0)))
        assertFalse(ZamorakWine.isSpawn(Items.JUG_OF_WINE, ZamorakWine.WILDERNESS))
    }

    @Test fun `a living monk of the temple guards it`() {
        val near = monk(Tile(2933, 3516, 0))
        val others = listOf(monk(Tile(2933, 3516, 0), dead = true), monk(Tile(2933, 3516, 1)), monk(Tile(2990, 3516, 0)), monk(Tile(2933, 3516, 0), Npcs.RABBIT))
        assertEquals(listOf(near), ZamorakWine.guards(others + near))
        assertEquals(emptyList(), ZamorakWine.guards(others))
    }

    @Test fun `by hand is refused while a monk lives and Telekinetic Grab only angers him`() {
        val monk = monk(Tile(2933, 3516, 0))
        val monks = PawnList(arrayOfNulls<Npc>(4).also { it[1] = monk })
        val world = mockk<World>(relaxed = true)
        every { world.npcs } returns monks
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        var angry = 0
        assertFalse(ZamorakWine.mayTake(player, ZamorakWine.ASGARNIA, telekinetic = false) { angry++ })
        assertTrue(ZamorakWine.mayTake(player, ZamorakWine.ASGARNIA, telekinetic = true) { angry++ })
        assertEquals(2, angry)
        assertTrue(ZamorakWine.mayTake(player, ZamorakWine.WILDERNESS, telekinetic = false) { angry++ })
        assertEquals(2, angry)
    }
}
