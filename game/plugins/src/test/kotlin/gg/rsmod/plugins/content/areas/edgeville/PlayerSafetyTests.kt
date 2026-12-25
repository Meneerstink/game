package gg.rsmod.plugins.content.areas.edgeville

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.edgeville.player_safety.PlayerSafety
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerSafetyTests {
    private fun def(id: Int) = BacklogBundleWorld.world.definitions.get(ObjectDef::class.java, id)

    @Test
    fun `the poster, the lever and the chest show their other form on the varbits we set`() {
        listOf(Triple(29735, PlayerSafety.POSTER_VARBIT, 29586), Triple(29736, PlayerSafety.LEVER_VARBIT, 29731), Triple(29734, PlayerSafety.CHEST_VARBIT, 29578))
            .forEach { (loc, varbit, shown) ->
                assertEquals(varbit, def(loc).varbit, "loc $loc")
                assertEquals(shown, def(loc).transforms!![1], "loc $loc")
            }
        PlayerSafety.PLAQUES.keys.forEach { door -> assertEquals("Read-plaque on", def(def(door).transforms!![0]).options[0], "door $door") }
    }

    @Test
    fun `the exam door is locked from the street until the guard explained the rules`() {
        val player = BacklogBundleWorld.player()
        player.tile = Tile(3087, 3457)
        assertFalse(PlayerSafety.mayOpenExamDoor(player))
        player.tile = Tile(3085, 3457)
        assertTrue(PlayerSafety.mayOpenExamDoor(player))
        player.tile = Tile(3086, 3457)
        player.attr[PlayerSafety.GUARD_TALKED] = true
        assertTrue(PlayerSafety.mayOpenExamDoor(player))
    }

    @Test
    fun `the chest needs room for its whole contents`() {
        val player = BacklogBundleWorld.player()
        assertTrue(PlayerSafety.roomForChest(player))
        player.inventory.add(Items.SHARK, 25)
        assertFalse(PlayerSafety.roomForChest(player))
        player.inventory.remove(Items.SHARK, 1)
        assertTrue(PlayerSafety.roomForChest(player))
    }

    @Test
    fun `everyone in the training centre can be talked to`() {
        listOf(7142, 7143, 7152, 7153, 7154, 7155, 7156, 7157).forEach {
            assertEquals("Talk-to", BacklogBundleWorld.world.definitions.get(NpcDef::class.java, it).options[0], "npc $it")
        }
    }
}
