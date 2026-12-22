package gg.rsmod.plugins.content.mechanics.doors

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.quests.foundation.QuestFights
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OneWayDoorsTests {
    @Test
    fun `the black knights fortress front door only opens from inside`() {
        for ((id, z) in listOf(73 to 3515, 74 to 3516)) {
            assertEquals("You can't open this door.", OneWayDoors.refusal(id, Tile(3007, z), Tile(3007, z)))
            assertNull(OneWayDoors.refusal(id, Tile(3007, z), Tile(3008, z)), "from inside")
            assertNull(OneWayDoors.refusal(id, Tile(2571, z), Tile(2570, z)), "the other large doors")
        }
    }

    /** QUESTS-VOLLEDIG/44 */
    @Test
    fun `only the npc on the fight tile is the twin of the quest foe`() {
        val elvarg = Tile(2854, 9636)
        assertTrue(QuestFights.isTwinTile(elvarg, elvarg))
        assertFalse(QuestFights.isTwinTile(Tile(2538, 3321), Tile(2543, 3328)), "another mourner")
        assertFalse(QuestFights.isTwinTile(Tile(2854, 9636, 1), elvarg), "another floor")
    }
}
