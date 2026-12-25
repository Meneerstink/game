package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SPELER-20261225-15: items on the floor of a player-owned house vanished when building mode was switched or something was built. */
class PohGroundItemsTests {
    private fun inHouse(uid: Int): Player {
        val player = BacklogBundleWorld.player()
        player.uid = PlayerUID(uid)
        assertTrue(PlayerHouse.enter(player))
        return player
    }

    private fun leave(player: Player) {
        player.world.instanceAllocator.getMap(player.tile)?.let { player.world.instanceAllocator.release(player.world, it) }
    }

    private fun find(player: Player, id: Int): GroundItem? {
        val area = assertNotNull(PlayerHouse.houseArea(player.tile))
        return player.world.getGroundItem { it.item == id && area.contains(it.tile) }
    }

    @Test
    fun `a rebuild keeps every item on the floor at its spot with its owner, amount, charges and time`() {
        val player = inHouse(9101)
        val world = player.world
        try {
            val whip = GroundItem(Item(Items.ABYSSAL_WHIP).putAttr(ItemAttribute.CHARGES, 77), player.tile.transform(1, 0), player)
            whip.publicCycles = 500
            whip.despawnCycles = 900
            world.spawn(whip)
            whip.currentCycle = 60
            val coins = GroundItem(Items.COINS_995, 12_345, player.tile, player)
            world.spawn(coins)
            val visitors = GroundItem(Items.SHARK, 1, player.tile.transform(0, 1))
            world.spawn(visitors)
            val spots = listOf(whip, coins, visitors).associate { it.item to PlayerHouse.offsetInHouse(it.tile) }
            val oldTile = whip.tile

            repeat(2) { round ->
                player.attr[PlayerHouse.BUILD_MODE_ATTR] = round == 0
                assertTrue(PlayerHouse.rebuild(player))
                val moved = assertNotNull(find(player, Items.ABYSSAL_WHIP), "whip after rebuild ${round + 1}")
                if (round == 0) assertNotEquals(oldTile, moved.tile, "the house lies somewhere else now")
                assertTrue(moved.isSpawned(world))
                assertTrue(moved.isOwnedBy(player))
                assertEquals(77, moved.asItem().getAttr(ItemAttribute.CHARGES))
                assertEquals(60, moved.currentCycle, "the time that passed is kept")
                assertEquals(500, moved.publicAt(world))
                assertEquals(900, moved.despawnAt(world))
                assertEquals(12_345, assertNotNull(find(player, Items.COINS_995)).amount)
                assertTrue(assertNotNull(find(player, Items.SHARK)).isPublic())
                spots.forEach { (id, spot) -> assertEquals(spot, PlayerHouse.offsetInHouse(assertNotNull(find(player, id)).tile), "spot of $id") }
            }
            // The second rebuild may land on the first house's spot again, so the copies are counted, not looked for by tile.
            var whips = 0
            world.getGroundItem { if (it.item == Items.ABYSSAL_WHIP) whips++; false }
            assertEquals(1, whips, "nothing stays behind: no second copy")
        } finally {
            leave(player)
        }
    }

    @Test
    fun `an item in a room that is taken away lands where the player can reach it`() {
        val player = inHouse(9102)
        val world = player.world
        try {
            PohRooms.addRoom(player, PohRooms.Built(PohRooms.RoomType.PARLOUR, x = 1, z = 1, plane = 1, rot = 0))
            assertTrue(PlayerHouse.rebuild(player))
            val area = assertNotNull(PlayerHouse.houseArea(player.tile))
            val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, 1, 1, 1)
            val upstairs = (0 until 64).map { corner.transform(it % 8, it / 8) }.first { !world.collision.isClipped(it) }
            world.spawn(GroundItem(Items.ABYSSAL_WHIP, 1, upstairs, player))

            player.attr.remove(PohRooms.ROOMS_ATTR)
            assertTrue(PlayerHouse.rebuild(player))
            val item = assertNotNull(find(player, Items.ABYSSAL_WHIP))
            assertTrue(!world.collision.isClipped(item.tile) || item.tile == player.tile, "${item.tile} can be reached")
        } finally {
            leave(player)
        }
    }

    @Test
    fun `leaving the house for good still clears its floor`() {
        val player = inHouse(9103)
        val world = player.world
        val item = GroundItem(Items.ABYSSAL_WHIP, 1, player.tile, player)
        world.spawn(item)
        leave(player)
        assertTrue(!item.isSpawned(world))
        assertNull(world.getGroundItem { it === item })
    }
}
