package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.quests.foundation.bracket.ShiloVillage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Audit 25-12: walking away from a quest conversation never costs the items that step asks for. */
class QuestHandOverTests {
    private val definitions = mockk<DefinitionSet>().also { every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) } }
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val player = mockk<Player>(relaxed = true).also { every { it.inventory } returns inventory }
    private val task = QueueTask(player, TaskPriority.STANDARD)

    @Test
    fun `the items go after the conversation`() = runBlocking {
        inventory.add(Items.ZADIMUS_CORPSE)
        val given = FoundationRewards.handOver(task, Items.ZADIMUS_CORPSE to 1) { assertTrue(inventory.contains(Items.ZADIMUS_CORPSE)) }
        assertTrue(given)
        assertFalse(inventory.contains(Items.ZADIMUS_CORPSE))
    }

    @Test
    fun `a conversation that is cut off takes nothing`() {
        inventory.add(Items.ZADIMUS_CORPSE)
        assertFailsWith<IllegalStateException> {
            runBlocking { FoundationRewards.handOver(task, Items.ZADIMUS_CORPSE to 1) { error("walked away") } }
        }
        assertTrue(inventory.contains(Items.ZADIMUS_CORPSE))
    }

    @Test
    fun `one item gone during the conversation keeps the others`() = runBlocking {
        inventory.add(Items.GORAK_CLAWS)
        inventory.add(Items.STAR_FLOWER)
        val given = FoundationRewards.handOver(task, Items.GORAK_CLAWS to 1, Items.STAR_FLOWER to 1) { inventory.remove(Items.STAR_FLOWER) }
        assertFalse(given)
        assertEquals(1, inventory.getItemCount(Items.GORAK_CLAWS))
    }

    @Test
    fun `a lost corpse sends the player back to the temple of Shilo Village`() {
        assertEquals(ShiloVillage.steps[1], ShiloVillage.helperStep(player, 3))
        inventory.add(Items.ZADIMUS_CORPSE)
        assertEquals(ShiloVillage.steps[2], ShiloVillage.helperStep(player, 3))
        assertTrue(ShiloVillage.findsAgain)
    }
}
