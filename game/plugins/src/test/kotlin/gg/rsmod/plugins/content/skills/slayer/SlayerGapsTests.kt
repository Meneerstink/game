package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.slayerData
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** AUDIT-SLAYER-AFMAKEN: wall beasts, terror dogs, mutated zygomites and warped creatures (OSRS Wiki, 25-12-2026). */
class SlayerGapsTests {
    private fun task(master: SlayerMaster, a: SlayerAssignment) = slayerData.getAssignmentsForMaster(master).singleOrNull { it.assignment == a }

    @Test fun `the masters hand out the missing tasks with the Wiki numbers`() {
        val wall = assertNotNull(task(SlayerMaster.MAZCHNA, SlayerAssignment.WALL_BEASTS))
        assertEquals(10..20, wall.amount)
        assertEquals(7.0, wall.weight)
        val dogs = assertNotNull(task(SlayerMaster.VANNAKA, SlayerAssignment.TERROR_DOGS))
        assertEquals(20..45, dogs.amount)
        assertEquals(6.0, dogs.weight)
        val warped = listOf(SlayerMaster.CHAELDAR to 70..130, SlayerMaster.SUMONA to 120..185, SlayerMaster.DURADEL to 130..200, SlayerMaster.KONAR to 110..170)
        warped.forEach { (master, amount) -> assertEquals(amount, assertNotNull(task(master, SlayerAssignment.WARPED_CREATURES), master.name).amount) }
        assertEquals(8..15, assertNotNull(task(SlayerMaster.CHAELDAR, SlayerAssignment.MUTATED_ZYGOMITES)).amount)
        assertEquals(20..30, assertNotNull(task(SlayerMaster.DURADEL, SlayerAssignment.MUTATED_ZYGOMITES)).amount)
    }

    @Test fun `Warped Reality is for sale in the window and on the server for the same price`() {
        val window = SlayerRewardsInterfaceImportTool.UNLOCKS.single { it.name == "Warped Reality" }
        val server = SlayerRewards.unlocks.single { it.name == "Warped Reality" }
        assertEquals(60, window.points)
        assertEquals(window.points, server.cost)
        assertTrue(server.canDisable)
    }

    @Test fun `a hole in the wall becomes a wall beast that stays in the wall`() {
        val player = BacklogBundleWorld.player()
        val world = player.world
        val tile = WallBeasts.HOLES.first()
        val hole = Npc(Npcs.HOLE_IN_THE_WALL, Tile(tile), world)
        assertTrue(world.spawn(hole))
        val beast = assertNotNull(WallBeasts.swap(hole))
        try {
            assertEquals(Npcs.WALL_BEAST, beast.id)
            assertFalse(hole.isSpawned())
            assertFalse(beast.respawns)
            beast.walkTo(tile.transform(0, -2), detectCollision = false)
            assertTrue(beast.tile.sameAs(tile))
        } finally {
            world.remove(beast)
        }
    }

    @Test fun `only a spiny, spiked or Slayer helmet keeps the wall beast off`() {
        val player = BacklogBundleWorld.player()
        fun wear(id: Int?) {
            player.equipment[EquipmentType.HEAD.id] = id?.let { gg.rsmod.game.model.item.Item(it) }
        }
        wear(null)
        assertFalse(WallBeasts.protected(player))
        wear(Items.IRON_FULL_HELM)
        assertFalse(WallBeasts.protected(player))
        listOf(Items.SPINY_HELMET, Items.SPIKED_HELMET, Items.SLAYER_HELMET).forEach {
            wear(it)
            assertTrue(WallBeasts.protected(player), "item $it")
        }
        wear(null)
    }

    @Test fun `every hole has its own tile in front`() {
        assertEquals(7, WallBeasts.HOLES.map { WallBeasts.trigger(it) }.toSet().size)
        assertEquals(Tile(3161, 9546), WallBeasts.trigger(Tile(3161, 9547)))
    }
}
