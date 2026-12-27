package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.quests.foundation.bracket.BlackKnightsFortress
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** QUESTS-VOLLEDIG/20: Black Knights' Fortress on the real map (donors Darkan and 2009scape blackknightsfortress). */
class BlackKnightsFortressTests {
    private val quest = BlackKnightsFortress

    private fun pocket(from: Tile) = Landing.pocket(RealMapWorld.world.collision, from, limit = 60_000)

    @Test
    fun `the doors and the hole stand where the quest looks for them`() {
        val world = RealMapWorld.world
        val problems = ArrayList<String>()
        for ((tile, id) in listOf(quest.GUARD_DOOR to 2337, quest.MEETING_DOOR to 2338, quest.HOLE to 2336)) {
            world.collision.isClipped(tile)
            val ids = world.chunks.getOrCreate(tile).getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).map { it.id }
            if (id !in ids) problems += "$id is not at $tile: $ids"
        }
        for (id in listOf(2337, 2338)) if ("Open" !in world.definitions.get(ObjectDef::class.java, id).options) problems += "$id has no Open"
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `the grill is not heard from outside and can be stood at inside`() {
        assertFalse(pocket(quest.OUTSIDE).any { it.isWithinRadius(quest.GRILL, 1) }, "the grill is reached without a door")
        assertTrue(pocket(Tile(3022, 3510, 0)).any { it.sameAs(quest.GRILL) }, "the ladder does not lead to the grill")
        assertTrue(pocket(quest.HOLE_SIDE).size > 3, "nobody can stand at the hole")
    }

    @Test
    fun `only the whole uniform passes for a guard`() {
        val definitions = mockk<DefinitionSet>(relaxed = true).also { every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) } }
        val worn = ItemContainer(definitions, EQUIPMENT_KEY)
        val player = mockk<Player>(relaxed = true).also { every { it.equipment } returns worn }
        assertFalse(quest.wearsUniform(player))
        worn[EquipmentType.HEAD.id] = Item(Items.BRONZE_MED_HELM)
        assertFalse(quest.wearsUniform(player), "helm only")
        worn[EquipmentType.CHEST.id] = Item(Items.IRON_CHAINBODY)
        assertTrue(quest.wearsUniform(player))
    }

    @Test
    fun `old saves keep their stage`() {
        assertEquals(4, quest.completedValue)
        assertEquals(3, quest.steps.size)
    }
}
