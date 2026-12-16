package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FungiTests {
    @Test
    fun `two queued picks yield just one zygomite of the correct form`() {
        val firstPicker = BacklogBundleWorld.player()
        val secondPicker = BacklogBundleWorld.player()
        val world = firstPicker.world
        val forms = listOf(Npcs.FUNGI to Npcs.MUTATED_ZYGOMITE, Npcs.FUNGI_3345 to Npcs.MUTATED_ZYGOMITE_3347)
        forms.forEach { (dormant, awake) ->
            val fungus = Npc(dormant, Tile(2414, 4467), world)
            assertTrue(world.spawn(fungus))
            val zygomite = assertNotNull(Fungi.pick(firstPicker, fungus))
            try {
                assertEquals(awake, zygomite.id)
                assertFalse(zygomite.respawns)
                assertFalse(fungus.isSpawned())
                assertNull(Fungi.pick(secondPicker, fungus))
            } finally {
                world.remove(zygomite)
            }
        }
    }
}
