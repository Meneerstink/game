package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals

/** Owner 1-1-2027: arrows and drops must not stay in the water; only the monsters that stand where nobody can come are affected. */
class LootLandingTests {
    private fun landing(at: Tile): Tile {
        val player = BacklogBundleWorld.player().also { it.tile = Tile(3200, 3200) }
        val world = BacklogBundleWorld.world
        world.definitions.createRegion(world, at.regionId)
        return DropTableFactory.landing(world, at, player)
    }

    @Test
    fun `loot on the water lands under the player, loot on land stays where the monster fell`() {
        assertEquals(Tile(3200, 3200), landing(Tile(2900, 4458)), "spinolyp in the lair of the Dagannoth Kings")
        assertEquals(Tile(3200, 3200), landing(Tile(2393, 3411)), "duck")
        // A walkable tile, also one along a wall, keeps its loot.
        assertEquals(Tile(3222, 3222), landing(Tile(3222, 3222)), "Lumbridge")
        assertEquals(Tile(3164, 3494), landing(Tile(3164, 3494)), "the Grand Exchange")
    }
}
