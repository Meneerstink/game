package gg.rsmod.plugins.content.skills.herblore

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.items.ItemContents
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ZahurTests {
    private val definitions = mockk<DefinitionSet>()
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val player = mockk<Player>(relaxed = true)

    init {
        every { player.inventory } returns inventory
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        every { definitions.get(ItemDef::class.java, any()) } answers {
            val id = secondArg<Int>()
            ItemDef(id).apply {
                when (id) {
                    Items.GRIMY_GUAM -> noteLinkId = Items.GRIMY_GUAM_NOTED
                    Items.CLEAN_GUAM -> noteLinkId = Items.CLEAN_GUAM_NOTED
                    Items.GRIMY_GUAM_NOTED, Items.CLEAN_GUAM_NOTED -> noteTemplateId = 799
                    Items.COINS_995 -> stacks = true
                }
            }
        }
    }

    @Test
    fun `requires payment and awards progress only for a completed exchange`() {
        inventory.add(Items.GRIMY_GUAM)
        val offer = Zahur.offer(player)
        Zahur.clean(player, offer)
        assertEquals(1, inventory.getItemCount(Items.GRIMY_GUAM))
        assertFalse(Diaries.isDone(player, "DES_EA6"))

        inventory.add(Items.COINS_995, 201)
        inventory.add(Items.BRONZE_SWORD, inventory.capacity - 2)
        Zahur.clean(player, offer)
        assertEquals(1, inventory.getItemCount(Items.CLEAN_GUAM))
        assertEquals(1, inventory.getItemCount(Items.COINS_995))
        assertTrue(Diaries.isDone(player, "DES_EA6"))

        Zahur.clean(player, offer)
        assertEquals(1, inventory.getItemCount(Items.CLEAN_GUAM))
        assertEquals(1, inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `noted single herb needs diary and space while the entire stack can replace itself`() {
        inventory.add(Items.GRIMY_GUAM_NOTED, 2)
        inventory.add(Items.COINS_995, 401)
        inventory.add(Items.BRONZE_SWORD, inventory.capacity - 2)
        val slot = inventory.getItemIndex(Items.GRIMY_GUAM_NOTED, skipAttrItems = false)
        assertTrue(Zahur.offer(player, slot).isEmpty())

        Diaries.tasks(Diaries.Diary.DESERT, Diaries.Tier.HARD).forEach {
            Diaries.adminSet(player, it.id, true)
        }
        assertEquals(ItemContents.NO_SPACE, Zahur.clean(player, Zahur.offer(player, slot), slot))
        assertEquals(2, inventory.getItemCount(Items.GRIMY_GUAM_NOTED))
        assertEquals(401, inventory.getItemCount(Items.COINS_995))
        assertFalse(Diaries.isDone(player, "DES_EA6"))

        Zahur.clean(player, Zahur.offer(player))
        assertEquals(2, inventory.getItemCount(Items.CLEAN_GUAM_NOTED))
        assertEquals(1, inventory.getItemCount(Items.COINS_995))
        assertTrue(Diaries.isDone(player, "DES_EA6"))
    }
}
