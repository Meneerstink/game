package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SimonTempletonTests {
    private val definitions = mockk<DefinitionSet>()
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val player = mockk<Player>(relaxed = true)

    init {
        val attributes = AttributeMap()
        every { player.inventory } returns inventory
        every { player.attr } returns attributes
        every { definitions.get(ItemDef::class.java, any()) } answers {
            val id = secondArg<Int>()
            ItemDef(id).apply {
                if (id == Items.COINS_995) stacks = true
                if (id == Items.IVORY_COMB_NOTED) noteTemplateId = 799
            }
        }
    }

    @Test
    fun `pyramid top pays ten thousand and does not complete the easy diary task`() {
        inventory.add(Items.PYRAMID_TOP)
        inventory.add(Items.BRONZE_SWORD, inventory.capacity - 1)
        val offer = SimonTempleton.offer(player, tops = true)
        repeat(2) { SimonTempleton.sell(player, offer, tops = true) }
        assertEquals(10_000, inventory.getItemCount(Items.COINS_995))
        assertEquals(0, inventory.getItemCount(Items.PYRAMID_TOP))
        assertFalse(Diaries.isDone(player, "DES_EA8"))
    }

    @Test
    fun `artefact completes the task and notes require easy diary and dialogue`() {
        inventory.add(Items.IVORY_COMB_NOTED, 3)
        assertTrue(SimonTempleton.offer(player, tops = false).isEmpty())
        inventory.add(Items.GOLDEN_STATUETTE)
        SimonTempleton.sell(player, SimonTempleton.offer(player, tops = false), tops = false)
        assertTrue(Diaries.isDone(player, "DES_EA8"))
        assertEquals(1_250, inventory.getItemCount(Items.COINS_995))

        Diaries.tasks(Diaries.Diary.DESERT, Diaries.Tier.EASY).forEach {
            Diaries.adminSet(player, it.id, true)
        }
        val slot = inventory.getItemIndex(Items.IVORY_COMB_NOTED, skipAttrItems = false)
        assertTrue(SimonTempleton.offer(player, tops = false, slot = slot).isEmpty())
        SimonTempleton.sell(player, SimonTempleton.offer(player, tops = false), tops = false)
        assertEquals(1_400, inventory.getItemCount(Items.COINS_995))
        assertEquals(0, inventory.getItemCount(Items.IVORY_COMB_NOTED))
    }

    @Test
    fun `coin overflow or inventory change leaves the sale unapplied`() {
        inventory.add(Items.COINS_995, Int.MAX_VALUE - 49)
        inventory.add(Items.IVORY_COMB)
        val offer = SimonTempleton.offer(player, tops = false)
        SimonTempleton.sell(player, offer, tops = false)
        assertFalse(Diaries.isDone(player, "DES_EA8"))
        assertEquals(1, inventory.getItemCount(Items.IVORY_COMB))

        inventory.remove(Items.COINS_995, 100)
        inventory.add(Items.IVORY_COMB)
        SimonTempleton.sell(player, offer, tops = false)
        assertEquals(2, inventory.getItemCount(Items.IVORY_COMB))
        assertEquals(Int.MAX_VALUE - 149, inventory.getItemCount(Items.COINS_995))
    }
}
