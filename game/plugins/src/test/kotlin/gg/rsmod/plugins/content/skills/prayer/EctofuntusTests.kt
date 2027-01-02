package gg.rsmod.plugins.content.skills.prayer

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.prayer.burying.BoneData
import gg.rsmod.plugins.content.skills.prayer.ectofuntus.Ectofuntus
import gg.rsmod.plugins.content.skills.prayer.ectofuntus.Ectofuntus.Stage
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SPELER-20270102-2/-3/-4: worship, slime and bones of the Ectofuntus, by the OSRS Wiki and the Void donor. */
class EctofuntusTests {
    private val definitions = mockk<DefinitionSet>(relaxed = true).also {
        every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).apply { if (id == Items.ECTOTOKEN) stacks = true } }
    }
    private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
    private val bag = ItemContainer(definitions, INVENTORY_KEY)
    private val attributes = AttributeMap()
    private val player = mockk<Player>(relaxed = true).also {
        every { it.world } returns world
        every { it.inventory } returns bag
        every { it.attr } returns attributes
    }

    private fun count(item: Int) = bag.getItemCount(item)

    @Test
    fun `every bone of the grinder can be buried and every kind of bonemeal keeps its own experience`() {
        Ectofuntus.BONEMEAL.keys.forEach { assertTrue(it in BoneData.boneDefinitions, "$it") }
        assertEquals(72.0, Ectofuntus.EXPERIENCE[4261])
        assertEquals(125.0, Ectofuntus.EXPERIENCE[6728])
        Ectofuntus.BONEMEAL.entries.groupBy({ it.value }, { BoneData.boneDefinitions.getValue(it.key).experience }).forEach { (meal, xp) ->
            assertEquals(1, xp.distinct().size, "bonemeal $meal")
        }
    }

    @Test
    fun `hopper, handle and bin turn a bone and a pot into bonemeal`() {
        bag.add(Items.DRAGON_BONES, 2)
        bag.add(Items.EMPTY_POT, 1)
        assertFalse(Ectofuntus.wind(player), "nothing loaded")
        assertFalse(Ectofuntus.empty(player), "nothing ground")
        assertTrue(Ectofuntus.fill(player, Ectofuntus.firstBone(player)))
        assertFalse(Ectofuntus.fill(player, Items.DRAGON_BONES), "one bone at a time")
        assertEquals(1, count(Items.DRAGON_BONES))
        assertTrue(Ectofuntus.wind(player))
        assertEquals(Stage.BIN, Ectofuntus.stage(player))
        assertTrue(Ectofuntus.empty(player))
        assertEquals(1, count(4261))
        assertEquals(0, count(Items.EMPTY_POT))
        assertEquals(Stage.EMPTY, Ectofuntus.stage(player))
        Ectofuntus.fill(player, Items.DRAGON_BONES)
        Ectofuntus.wind(player)
        assertFalse(Ectofuntus.empty(player), "no pot left")
        assertEquals(Stage.BIN, Ectofuntus.stage(player), "the bonemeal waits in the bin")
    }

    @Test
    fun `a bucket on the slime becomes a bucket of slime in the same slot`() {
        bag.add(Items.BUCKET, 2)
        assertTrue(Ectofuntus.fillBucket(player))
        assertEquals(Items.BUCKET_OF_SLIME, bag[0]?.id)
        assertTrue(Ectofuntus.fillBucket(player))
        assertFalse(Ectofuntus.fillBucket(player))
        assertEquals(2, count(Items.BUCKET_OF_SLIME))
    }

    @Test
    fun `a worship takes slime and bonemeal and gives four times the experience of burying`() {
        assertFalse(Ectofuntus.worship(player))
        bag.add(Items.BUCKET_OF_SLIME, 1)
        assertFalse(Ectofuntus.worship(player), "slime alone")
        bag.add(4261, 1)
        assertTrue(Ectofuntus.worship(player))
        verify { player.addXp(Skills.PRAYER, 288.0) }
        assertEquals(listOf(1, 1, 0, 0), listOf(Items.BUCKET, Items.EMPTY_POT, Items.BUCKET_OF_SLIME, 4261).map { count(it) })
        assertEquals(5, Ectofuntus.tokens(player))
    }

    @Test
    fun `the fountain is full at 1,000 tokens until a disciple has paid them`() {
        bag.add(Items.BUCKET_OF_SLIME, 1)
        bag.add(4255, 1)
        repeat(199) {
            assertTrue(Ectofuntus.worship(player))
            Ectofuntus.swap(player, Items.BUCKET, Items.BUCKET_OF_SLIME)
            Ectofuntus.swap(player, Items.EMPTY_POT, 4255)
        }
        assertTrue(Ectofuntus.worship(player))
        Ectofuntus.swap(player, Items.BUCKET, Items.BUCKET_OF_SLIME)
        Ectofuntus.swap(player, Items.EMPTY_POT, 4255)
        assertEquals(1_000, Ectofuntus.tokens(player))
        assertFalse(Ectofuntus.worship(player))
        assertEquals(1, count(4255), "nothing taken")
        assertEquals(1_000, Ectofuntus.claimTokens(player))
        assertEquals(1_000, count(Items.ECTOTOKEN))
        assertEquals(0, Ectofuntus.claimTokens(player))
        assertTrue(Ectofuntus.worship(player))
    }

    @Test
    fun `tokens wait when there is no room`() {
        bag.add(Items.BUCKET_OF_SLIME, 1)
        bag.add(4255, 1)
        Ectofuntus.worship(player)
        bag.add(Items.BONES, 26)
        assertNull(Ectofuntus.claimTokens(player))
        assertEquals(5, Ectofuntus.tokens(player))
    }
}
