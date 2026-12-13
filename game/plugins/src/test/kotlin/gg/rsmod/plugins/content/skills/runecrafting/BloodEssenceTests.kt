package gg.rsmod.plugins.content.skills.runecrafting

import com.google.gson.Gson
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute.CHARGES
import gg.rsmod.game.service.serializer.json.JsonPlayerSerializer.PersistentContainer
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.transfer
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BloodEssenceTests {
    private val definitions = mockk<DefinitionSet>()
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val bank = ItemContainer(definitions, BANK_KEY)
    private val player = mockk<Player>(relaxed = true)

    init {
        every { player.inventory } returns inventory
        every { player.bank } returns bank
        every { definitions.get(ItemDef::class.java, any()) } answers {
            val id = secondArg<Int>()
            ItemDef(id).apply { stacks = id == BloodEssence.INACTIVE || id == Items.BLOOD_RUNE }
        }
    }

    @Test
    fun `activation consumes one item and respects inventory space and duplicates`() {
        inventory[0] = Item(BloodEssence.INACTIVE, 2)
        assertEquals(-1, BloodEssence.activeCharges(player))
        for (slot in 1 until inventory.capacity) inventory[slot] = Item(Items.BRONZE_SWORD)
        BloodEssence.activate(player, 0)
        assertEquals(2, inventory[0]?.amount)
        assertFalse(inventory.contains(BloodEssence.ACTIVE))

        inventory[1] = null
        BloodEssence.activate(player, 0)
        BloodEssence.activate(player, 0)
        assertEquals(1, inventory.getItemCount(BloodEssence.INACTIVE))
        assertEquals(1, inventory.getItemCount(BloodEssence.ACTIVE))
        assertEquals(1000, inventory[1]?.getAttr(CHARGES))
        assertEquals(1000, BloodEssence.activeCharges(player))

        inventory[1] = Item(Items.BRONZE_SWORD)
        BloodEssence.activate(player, 0)
        assertEquals(1000, inventory[0]?.getAttr(CHARGES))
        assertFalse(inventory.contains(BloodEssence.INACTIVE))
    }

    @Test
    fun `only successful essence rolls pay out and charges never exceed runes received`() {
        inventory[0] = Item(BloodEssence.ACTIVE).putAttr(CHARGES, 3)
        val rolls = listOf(true, false, false, true).iterator()
        BloodEssence.grantBonus(player, 4) { rolls.next() }
        assertEquals(2, inventory.getItemCount(Items.BLOOD_RUNE))
        assertEquals(1, inventory[0]?.getAttr(CHARGES))

        BloodEssence.grantBonus(player, 28) { true }
        assertEquals(3, inventory.getItemCount(Items.BLOOD_RUNE))
        assertFalse(inventory.contains(BloodEssence.ACTIVE))
        BloodEssence.grantBonus(player, 28) { error("No active essence to roll for") }
        assertEquals(3, inventory.getItemCount(Items.BLOOD_RUNE))
    }

    @Test
    fun `an overflowing rune stack keeps the unspent charges`() {
        inventory[0] = Item(BloodEssence.ACTIVE).putAttr(CHARGES, 3)
        inventory[1] = Item(Items.BLOOD_RUNE, Int.MAX_VALUE - 1)
        BloodEssence.grantBonus(player, 3) { true }
        assertEquals(Int.MAX_VALUE, inventory.getItemCount(Items.BLOOD_RUNE))
        assertEquals(2, inventory[0]?.getAttr(CHARGES))
    }

    @Test
    fun `bank transfer and the save format retain charges without a second activation`() {
        inventory[0] = Item(BloodEssence.INACTIVE)
        inventory[1] = Item(BloodEssence.ACTIVE).putAttr(CHARGES, 417)
        assertTrue(assertNotNull(inventory.transfer(bank, inventory[1]!!, fromSlot = 1, unnote = true)).hasSucceeded())

        BloodEssence.grantBonus(player, 1) { error("Banked essence must not roll") }
        BloodEssence.activate(player, 0)
        assertEquals(1, inventory.getItemCount(BloodEssence.INACTIVE))
        assertFalse(inventory.contains(BloodEssence.ACTIVE))

        val gson = Gson()
        val saved = gson.toJson(PersistentContainer(BANK_KEY.name, bank.toMap()))
        val restored = gson.fromJson(saved, PersistentContainer::class.java)
        val restoredBank = ItemContainer(definitions, BANK_KEY)
        restored.items.forEach { (slot, item) -> restoredBank[slot] = item }
        val (slot, active) = restored.items.entries.single()
        assertTrue(assertNotNull(restoredBank.transfer(inventory, active, fromSlot = slot)).hasSucceeded())
        assertEquals(417, inventory.filterNotNull().single { it.id == BloodEssence.ACTIVE }.getAttr(CHARGES))
    }
}
