package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.death.GraveLocations
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GodWarsPrivateChambersTests {
    @Test
    fun `every private chamber has a sealed walkable room and sends graves outside`() {
        for (chamber in GodWarsPrivateChambers.chambers) {
            val god = chamber.god
            val player = BacklogBundleWorld.player()
            val world = player.world
            player.uid = PlayerUID(1)
            player.tile = god.chamberExit
            player.inventory.add(Items.COINS_995, 150_001)
            GodWars.setKillCount(player, god, 42)

            assertFalse(GodWarsPrivateChambers.died(player), god.name)
            GodWarsPrivateChambers.enter(player, chamber)
            val map = assertNotNull(world.instanceAllocator.getMap(player.tile), god.name)
            try {
                assertTrue(GodWarsPrivateChambers.died(player), "a death in here respawns at the respawn point: ${god.name}")
                assertEquals(god.chamberEntry, map.sourceTile(player.tile))
                assertEquals(2, GodWars.getKillCount(player, god))
                assertEquals(1, player.inventory.getItemCount(Items.COINS_995))
                assertEquals(god.chamberExit, GraveLocations.graveTile(player))
                val inside = Landing.pocket(world.collision, player.tile, limit = 4096)
                assertTrue(inside.size >= Landing.OPEN_GROUND, god.name)
                assertTrue(chamber.destination(map, chamber.spawn) in inside, god.name)
                assertFalse(chamber.destination(map, god.chamberExit) in inside, god.name)
                assertTrue(world.npcs.any { it.id == chamber.general && it.tile in inside }, god.name)

                val loot = GroundItem(Items.COINS_995, 1, player.tile, player)
                world.spawn(loot)
                assertEquals(18_000, loot.despawnAt(world))
                world.instanceAllocator.release(world, map)
                assertFalse(loot.isSpawned(world))
                assertNull(world.instanceAllocator.getMap(player.tile))
                assertFalse(world.npcs.any { it.id == chamber.general && it.tile in inside })
            } finally {
                world.instanceAllocator.release(world, map)
            }
        }
    }

    @Test
    fun `a stale confirmation cannot rent a second room`() {
        val chamber = GodWarsPrivateChambers.chambers.first()
        val god = chamber.god
        val player = BacklogBundleWorld.player()
        player.uid = PlayerUID(3)
        player.tile = god.chamberExit
        player.inventory.add(Items.COINS_995, 300_000)
        GodWars.setKillCount(player, god, 80)

        GodWarsPrivateChambers.enter(player, chamber)
        val room = assertNotNull(player.world.instanceAllocator.getMap(player.tile))
        try {
            GodWarsPrivateChambers.enter(player, chamber)
            assertTrue(player.world.instanceAllocator.getMap(player.tile) === room)
            assertEquals(40, GodWars.getKillCount(player, god))
            assertEquals(150_000, player.inventory.getItemCount(Items.COINS_995))
        } finally {
            player.world.instanceAllocator.release(player.world, room)
        }
    }

    @Test
    fun `entry with short essence or rent leaves both balances alone`() {
        val chamber = GodWarsPrivateChambers.chambers.first()
        val god = chamber.god
        val player = BacklogBundleWorld.player()
        player.uid = PlayerUID(2)
        player.tile = god.chamberExit
        player.inventory.add(Items.COINS_995, 150_000)
        GodWars.setKillCount(player, god, 39)

        GodWarsPrivateChambers.enter(player, chamber)
        assertEquals(god.chamberExit, player.tile)
        assertEquals(39, GodWars.getKillCount(player, god))
        assertEquals(150_000, player.inventory.getItemCount(Items.COINS_995))

        player.inventory.remove(Items.COINS_995, 1)
        GodWars.setKillCount(player, god, 40)
        GodWarsPrivateChambers.enter(player, chamber)
        assertEquals(god.chamberExit, player.tile)
        assertEquals(40, GodWars.getKillCount(player, god))
        assertEquals(149_999, player.inventory.getItemCount(Items.COINS_995))
    }
}
