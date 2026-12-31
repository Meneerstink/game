package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** CONSTRUCTION-3112 (owner 31-12 'construction volledig afmaken'): the dungeon, the games room and the treasure and prize chests in a real house. */
class PohConstruction3112Tests {
    private fun inHouse(
        uid: Int,
        vararg rooms: PohRooms.Built,
    ): Player {
        val player = BacklogBundleWorld.player()
        player.uid = PlayerUID(uid)
        rooms.forEach { PohRooms.addRoom(player, it) }
        assertTrue(PlayerHouse.enter(player))
        return player
    }

    private fun leave(player: Player) {
        player.world.instanceAllocator.getMap(player.tile)?.let { player.world.instanceAllocator.release(player.world, it) }
    }

    private fun spots(
        player: Player,
        room: PohRooms.Built,
    ): List<PohRooms.Spot> {
        val area = assertNotNull(PlayerHouse.houseAreaOf(player))
        val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, room.x, room.z, room.plane)
        return PohRooms.spots(player.world, PlayerHouse.styleOf(player), room, corner)
    }

    /** Builds the piece whose first loc is [loc] on the first spot of [room] that takes it, reloads the house and returns the placed loc. */
    private fun build(
        player: Player,
        room: PohRooms.Built,
        loc: Int,
    ): GameObject {
        val deco = PohFurniture.DECOS.values.first { loc in it.objs }
        val spot = spots(player, room).first { s -> s.hotspot.decos.any { it?.key == deco.key } }
        PohRooms.setFurniture(player, spot.key(room), deco.key)
        assertTrue(PlayerHouse.rebuild(player))
        val now = spots(player, room).first { it.key(room) == spot.key(room) }
        val tile = now.pieceTile(player.world, loc)
        return PohRooms.objectsAt(player.world, tile).firstOrNull { it.id == loc } ?: DynamicObject(loc, now.type, now.houseRot, tile)
    }

    private fun npcs(
        player: Player,
        id: Int,
    ): List<Npc> {
        val area = assertNotNull(PlayerHouse.houseArea(player.tile))
        val found = mutableListOf<Npc>()
        player.world.npcs.forEach { if (it.id == id && area.contains(it.tile)) found += it }
        return found
    }

    private fun coins(player: Player) = player.inventory.getItemCount(Items.COINS_995)

    @Test
    fun `every guard statue of the dungeon has its living npc and stands there outside building mode only`() {
        val corridor = PohRooms.Built(PohRooms.RoomType.DUNGEON_CORRIDOR, 4, 4, PohRooms.DUNGEON, 0)
        val player = inHouse(9311, corridor)
        try {
            val statue = build(player, corridor, 13366)
            PohDungeon.refresh(player)
            val guard = npcs(player, 3581).single()
            assertEquals(statue.tile, guard.tile)
            assertTrue(PohDungeon.isGuard(guard))
            assertTrue(PohRooms.objectsAt(player.world, statue.tile).none { it.id == 13366 }, "the statue makes place for the npc")
            assertFalse(PohDungeon.inChallenge(player))

            player.attr[PlayerHouse.BUILD_MODE_ATTR] = true
            assertTrue(PlayerHouse.rebuild(player))
            PohDungeon.refresh(player)
            assertEquals(0, npcs(player, 3581).size)
        } finally {
            leave(player)
        }
    }

    @Test
    fun `the guards' npcs all exist in the cache and are a built piece`() {
        val pieces = PohFurniture.DECOS.values.flatMap { it.objs.toList() }.toSet()
        PohDungeon.MONSTERS.forEach { (loc, npc) ->
            assertTrue(loc in pieces, "no piece has loc $loc")
            val def = BacklogBundleWorld.world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, npc)
            assertTrue(def.name.isNotBlank() && def.name != "null", "npc $npc")
        }
        PohDungeon.Trap.values().forEach { assertTrue(it.loc in pieces, "no piece has trap ${it.loc}") }
        PohDungeon.CHESTS.keys.forEach { assertTrue(it in pieces, "no piece has chest $it") }
        PohGames.PRIZE_CHESTS.keys.forEach { assertTrue(it in pieces, "no piece has chest $it") }
        (PohGames.StoneKind.values().map { it.loc } + PohGames.BalanceKind.values().map { it.loc }).forEach { assertTrue(it in pieces, "no piece has game $it") }
    }

    @Test
    fun `SPELER-20261231-20 the prize chest takes coins up to its limit and gives them all back in building mode`() {
        val games = PohRooms.Built(PohRooms.RoomType.GAMES_ROOM, 4, 5, PohRooms.GROUND_FLOOR, 0)
        val player = inHouse(9312, games)
        try {
            val chest = build(player, games, 13385)
            player.inventory.add(Items.COINS_995, 50_000)
            PohGames.fillPrize(player, 13385)
            assertEquals(30_000, coins(player), "an oak prize chest holds 20,000")
            PohGames.fillPrize(player, 13385)
            assertEquals(30_000, coins(player))
            assertTrue(PohGames.handle(player, chest))
            assertEquals(30_000, coins(player), "without a key and outside building mode the prize stays")

            player.attr[PlayerHouse.BUILD_MODE_ATTR] = true
            assertTrue(PohGames.handle(player, chest))
            assertEquals(50_000, coins(player))
        } finally {
            leave(player)
        }
    }

    @Test
    fun `the treasure room's chest takes and gives coins`() {
        val treasure = PohRooms.Built(PohRooms.RoomType.TREASURE_ROOM, 4, 4, PohRooms.DUNGEON, 0)
        val player = inHouse(9313, treasure)
        try {
            val chest = build(player, treasure, 13283)
            player.inventory.add(Items.COINS_995, 12_000)
            PohDungeon.fillChest(player, 13283)
            assertEquals(2_000, coins(player), "a wooden crate holds 10,000")
            PohDungeon.openChest(player, chest)
            assertEquals(12_000, coins(player))
            assertTrue(PohRooms.objectsAt(player.world, chest.tile).any { it.id == 13284 }, "the crate stands open")
        } finally {
            leave(player)
        }
    }

    @Test
    fun `the attack stone and the balance come out as npcs of the right kind`() {
        val games = PohRooms.Built(PohRooms.RoomType.GAMES_ROOM, 4, 5, PohRooms.GROUND_FLOOR, 0)
        for ((loc, npc) in listOf(13392 to 4097, 13394 to 4162, 13395 to 4021, 13397 to 4071, 13404 to 3944)) {
            val player = inHouse(9320 + loc % 100, games)
            try {
                val piece = build(player, games, loc)
                assertTrue(PohGames.handle(player, piece), "$loc")
                assertEquals(piece.tile, npcs(player, npc).single().tile, "$loc")
                assertTrue(PohRooms.objectsAt(player.world, piece.tile).none { it.id == loc }, "$loc makes place")
            } finally {
                leave(player)
            }
        }
    }

    @Test
    fun `cracks, shades and scores stay inside their npc forms and rules`() {
        assertEquals(0, PohGames.crack(intArrayOf(0, 0, 0), 400))
        assertEquals(48, PohGames.crack(intArrayOf(320, 0, 0), 400), "crush cracks the first digit")
        assertEquals(63, PohGames.crack(intArrayOf(400, 400, 400), 400))
        assertEquals(0, PohGames.shade(0, 0))
        assertEquals(6, PohGames.shade(6, 0), "red")
        assertEquals(7, PohGames.shade(-1, 0), "blue")
        assertEquals(18, PohGames.shade(0, 6), "green")
        assertEquals(24, PohGames.shade(5, -6), "cyan")
        assertEquals(0, PohGames.score(0.99, 0.5, hoop = false, level = 99))
        for (level in 1..99) assertTrue(PohGames.score(0.0, 0.999, hoop = false, level = level) in 1..10)
        assertEquals(1, PohGames.score(0.0, 0.9, hoop = true, level = 1))
    }

    @Test
    fun `the lit lights take off as the piece they were built as`() {
        PohRoomExtras.LIGHTS.forEach { (unlit, lit) ->
            assertTrue(PohFurniture.PIECE_IDS.containsKey(unlit))
            assertEquals(unlit, PohRoomExtras.LIT_PIECES[lit])
        }
    }

    @Test
    fun `every cape of the hanger has its own mounted object that can be admired and taken`() {
        val world = BacklogBundleWorld.world
        PohCapeHanger.MOUNTED.forEach { m ->
            val loc = world.definitions.get(gg.rsmod.game.fs.def.ObjectDef::class.java, m.loc)
            val cape = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, m.cape)
            assertTrue(loc.name.startsWith("Mounted "), "${m.loc} ${loc.name} for ${cape.name}")
            assertTrue("Admire" in loc.options && "Take" in loc.options, loc.name)
            // The first word tells the skill: "Mounted Attack Cape (t)" - "Attack cape (t)".
            if (m.cape in 9747..9812) assertEquals("(t)" in cape.name, "(t)" in loc.name, cape.name)
            loc.options.filterNotNull().filter { it.isNotEmpty() && it != "Admire" && it != "Take" }.forEach { option ->
                val known = PohCapeHanger.optionOf(cape, option.lowercase()) != null || (option == "Teleport" && "Fishing Guild" in cape.inventoryMenu)
                assertTrue(known, "${loc.name}: $option does nothing")
            }
        }
    }
}
