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
    private val attack = intArrayOf(Items.ATTACK_POTION_4, Items.ATTACK_POTION_3, Items.ATTACK_POTION_2, Items.ATTACK_POTION_1)
    private val prayer = intArrayOf(Items.PRAYER_POTION_4, Items.PRAYER_POTION_3, Items.PRAYER_POTION_2, Items.PRAYER_POTION_1)
    private val notes = mapOf(
        Items.ATTACK_POTION_4 to Items.ATTACK_POTION_4_NOTED,
        Items.ATTACK_POTION_3 to Items.ATTACK_POTION_3_NOTED,
        Items.ATTACK_POTION_2 to Items.ATTACK_POTION_2_NOTED,
        Items.ATTACK_POTION_1 to Items.ATTACK_POTION_1_NOTED,
        Items.GUAM_POTION_UNF to Items.GUAM_POTION_UNF_NOTED,
        Items.GRIMY_GUAM to Items.GRIMY_GUAM_NOTED,
        Items.CLEAN_GUAM to Items.CLEAN_GUAM_NOTED,
        Items.VIAL to Items.VIAL_NOTED,
        Items.VIAL_OF_WATER to Items.VIAL_OF_WATER_NOTED,
    )

    init {
        every { player.inventory } returns inventory
        val attributes = AttributeMap()
        every { player.attr } returns attributes
        every { definitions.get(ItemDef::class.java, any()) } answers {
            val id = secondArg<Int>()
            ItemDef(id).apply {
                noteLinkId = notes[id] ?: 0
                notes.entries.firstOrNull { it.value == id }?.let {
                    noteLinkId = it.key
                    noteTemplateId = 799
                }
                stacks = id == Items.COINS_995
            }
        }
    }

    @Test
    fun `decant preserves doses for each family and note form`() {
        val decanting = ZahurDecanting(definitions, listOf(attack, prayer))
        inventory.add(Items.ATTACK_POTION_4)
        inventory.add(Items.ATTACK_POTION_1)
        inventory.add(Items.ATTACK_POTION_4_NOTED, 2)
        inventory.add(Items.VIAL_NOTED)
        inventory.add(Items.PRAYER_POTION_1, 3)
        inventory.add(Items.COINS_995, 10)

        fun total(ids: List<Int>) = ids.withIndex().sumOf { (index, id) -> (4 - index) * inventory.getItemCount(id) }
        val forms = listOf(attack.toList(), attack.map { notes.getValue(it) }, prayer.toList())
        val before = forms.map(::total)
        decanting.decant(inventory, target = 3, vialPrice = 4)

        assertEquals(before, forms.map(::total))
        assertEquals(1, inventory.getItemCount(Items.ATTACK_POTION_2))
        assertEquals(2, inventory.getItemCount(Items.ATTACK_POTION_3_NOTED))
        assertEquals(1, inventory.getItemCount(Items.ATTACK_POTION_2_NOTED))
        assertEquals(1, inventory.getItemCount(Items.PRAYER_POTION_3))
        assertEquals(2, inventory.getItemCount(Items.VIAL))
        assertEquals(0, inventory.getItemCount(Items.VIAL_NOTED))
        assertEquals(10, inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `a full inventory cannot split potions if the outputs do not fit`() {
        val decanting = ZahurDecanting(definitions, listOf(attack))
        inventory.add(Items.ATTACK_POTION_4)
        inventory.add(Items.COINS_995, 20)
        inventory.add(Items.BRONZE_SWORD, inventory.capacity - 2)

        assertEquals(ItemContents.NO_SPACE, decanting.decant(inventory, target = 1, vialPrice = 4))
        assertEquals(1, inventory.getItemCount(Items.ATTACK_POTION_4))
        assertEquals(0, inventory.getItemCount(Items.ATTACK_POTION_1))
        assertEquals(20, inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `splitting uses inventory vials then charges for the shortage`() {
        val decanting = ZahurDecanting(definitions, listOf(attack))
        inventory.add(Items.ATTACK_POTION_4)
        inventory.add(Items.VIAL)
        inventory.add(Items.COINS_995, 7)
        assertEquals("You don't have enough coins to buy the extra vials.", decanting.decant(inventory, 1, 4))
        assertEquals(1, inventory.getItemCount(Items.ATTACK_POTION_4))
        assertEquals(1, inventory.getItemCount(Items.VIAL))
        assertEquals(7, inventory.getItemCount(Items.COINS_995))

        inventory.add(Items.COINS_995, 1)
        decanting.decant(inventory, 1, 4)
        assertEquals(0, inventory.getItemCount(Items.ATTACK_POTION_4))
        assertEquals(4, inventory.getItemCount(Items.ATTACK_POTION_1))
        assertEquals(0, inventory.getItemCount(Items.VIAL))
        assertEquals(0, inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `cup and keg drinks are never decanted as vial potions`() {
        val guthix = intArrayOf(Items.GUTHIX_REST_4, Items.GUTHIX_REST_3, Items.GUTHIX_REST_2, Items.GUTHIX_REST_1)
        val ale = intArrayOf(Items.ASGARNIAN_ALE_4, Items.ASGARNIAN_ALE_3, Items.ASGARNIAN_ALE_2, Items.ASGARNIAN_ALE_1)
        val decanting = ZahurDecanting(definitions, listOf(attack, guthix, ale))
        inventory.add(Items.GUTHIX_REST_4)
        inventory.add(Items.ASGARNIAN_ALE_4)
        inventory.add(Items.VIAL, 3)
        inventory.add(Items.COINS_995, 30)

        assertEquals("You don't have any potions for me to decant.", decanting.decant(inventory, 1, 4))
        assertEquals(1, inventory.getItemCount(Items.GUTHIX_REST_4))
        assertEquals(0, inventory.getItemCount(Items.GUTHIX_REST_1))
        assertEquals(1, inventory.getItemCount(Items.ASGARNIAN_ALE_4))
        assertEquals(3, inventory.getItemCount(Items.VIAL))
        assertEquals(30, inventory.getItemCount(Items.COINS_995))

        inventory.add(Items.ATTACK_POTION_4)
        decanting.decant(inventory, 1, 4)
        assertEquals(4, inventory.getItemCount(Items.ATTACK_POTION_1))
        assertEquals(1, inventory.getItemCount(Items.GUTHIX_REST_4))
        assertEquals(1, inventory.getItemCount(Items.ASGARNIAN_ALE_4))
        assertEquals(0, inventory.getItemCount(Items.VIAL))
        assertEquals(30, inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `no potions leaves the inventory alone`() {
        val decanting = ZahurDecanting(definitions, listOf(attack))
        inventory.add(Items.VIAL, 2)
        inventory.add(Items.COINS_995, 30)

        assertEquals("You don't have any potions for me to decant.", decanting.decant(inventory, 4, 4))
        assertEquals(2, inventory.getItemCount(Items.VIAL))
        assertEquals(30, inventory.getItemCount(Items.COINS_995))
    }

    @Test
    fun `unfinished potions require diary or cape and only use affordable ingredients`() {
        inventory.add(Items.CLEAN_GUAM_NOTED, 4)
        inventory.add(Items.VIAL_OF_WATER_NOTED, 4)
        inventory.add(Items.COINS_995, 401)
        Zahur.makeUnfinished(player)
        assertEquals(0, inventory.getItemCount(Items.GUAM_POTION_UNF_NOTED))

        Diaries.tasks(Diaries.Diary.DESERT, Diaries.Tier.HARD).forEach {
            Diaries.adminSet(player, it.id, true)
        }
        Zahur.makeUnfinished(player)
        assertEquals(2, inventory.getItemCount(Items.GUAM_POTION_UNF_NOTED))
        assertEquals(2, inventory.getItemCount(Items.CLEAN_GUAM_NOTED))
        assertEquals(2, inventory.getItemCount(Items.VIAL_OF_WATER_NOTED))
        assertEquals(1, inventory.getItemCount(Items.COINS_995))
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
