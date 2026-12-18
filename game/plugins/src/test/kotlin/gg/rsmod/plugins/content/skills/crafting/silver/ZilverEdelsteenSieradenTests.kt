package gg.rsmod.plugins.content.skills.crafting.silver

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.combine.CombinationData
import gg.rsmod.plugins.content.magic.N72Fixture
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.magic.jewelleryenchanting.EnchantmentData
import gg.rsmod.plugins.content.magic.jewelleryenchanting.JewelleryEnchantment
import gg.rsmod.plugins.content.skills.crafting.MouldItems
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * ZILVER-EDELSTEEN-SIERADEN 18-12: donor values of Zenyte-NR CraftingDefinitions.java:277-288 (JewelleryData: level, xp, gem,
 * product), :53 (stringing) and JewelleryEnchantment.java:33-55 (opal Lvl-1, jade Lvl-2, topaz Lvl-3), on the ids of import
 * tx-20261218-060855 (OSRS 21081-21183 -> 25848-25915; the live import must give the same ids). PROEF 18-12: +7 na a4 25848-25854.
 */
class ZilverEdelsteenSieradenTests {
    private data class Row(val product: Int, val gem: Int, val mould: MouldItems, val level: Int, val xp: Double)

    private val zenyte = listOf(
        Row(Items.OPAL_RING, Items.OPAL, MouldItems.RING, 1, 10.0),
        Row(Items.OPAL_NECKLACE, Items.OPAL, MouldItems.NECKLACE, 16, 35.0),
        Row(Items.OPAL_BRACELET, Items.OPAL, MouldItems.BRACELET, 22, 45.0),
        Row(Items.UNSTRUNG_OPAL_AMULET, Items.OPAL, MouldItems.AMULET, 27, 55.0),
        Row(Items.JADE_RING, Items.JADE, MouldItems.RING, 13, 32.0),
        Row(Items.JADE_NECKLACE, Items.JADE, MouldItems.NECKLACE, 25, 54.0),
        Row(Items.JADE_BRACELET, Items.JADE, MouldItems.BRACELET, 29, 60.0),
        Row(Items.UNSTRUNG_JADE_AMULET, Items.JADE, MouldItems.AMULET, 34, 70.0),
        Row(Items.TOPAZ_RING, Items.RED_TOPAZ, MouldItems.RING, 16, 35.0),
        Row(Items.TOPAZ_NECKLACE, Items.RED_TOPAZ, MouldItems.NECKLACE, 32, 70.0),
        Row(Items.TOPAZ_BRACELET, Items.RED_TOPAZ, MouldItems.BRACELET, 38, 75.0),
        Row(Items.UNSTRUNG_TOPAZ_AMULET, Items.RED_TOPAZ, MouldItems.AMULET, 45, 80.0),
    )

    @Test fun `the import ids are the ones of tx-20261218-060855`() {
        assertEquals(25855, Items.OPAL_RING)
        assertEquals(25867, Items.UNSTRUNG_OPAL_AMULET)
        assertEquals(25873, Items.OPAL_AMULET)
        assertEquals(25885, Items.RING_OF_PURSUIT)
        assertEquals(25887, Items.RING_OF_RETURNING_5)
        assertEquals(25901, Items.NECKLACE_OF_PASSAGE_5)
        assertEquals(25921, Items.BRACELET_OF_SLAUGHTER)
        val yml = File("../../data/cfg/items.yml").takeIf { it.exists() } ?: File("data/cfg/items.yml")
        val text = yml.readText()
        for ((id, name) in listOf(25855 to "Opal ring", 25897 to "Efaritay's aid", 25919 to "Flamtaer bracelet", 25922 to "Bracelet of slaughter")) {
            assertTrue(Regex("- id: $id\\r?\\n  name: \"${Regex.escape(name)}\"").containsMatchIn(text), "items.yml $id $name")
        }
    }

    @Test fun `silver data holds the twelve zenyte rows and the 667 window keeps its nine`() {
        assertEquals(9, SilverData.windowRows.size)
        assertEquals(zenyte.size, SilverData.gemRows.size)
        for (row in zenyte) {
            val data = SilverData.gemRows.single { it.resultItem.id == row.product }
            assertEquals(listOf(row.gem), data.extraItems)
            assertEquals(row.mould, data.mould)
            assertEquals(row.level, data.levelRequired)
            assertEquals(row.xp, data.experience)
            assertEquals(1, data.resultItem.amount)
        }
        // A window button never resolves to a gem row.
        assertTrue(SilverData.windowRows.none { it.componentArray.isEmpty() })
    }

    @Test fun `stringing the three gem amulets`() {
        for ((u, strung) in listOf(Items.UNSTRUNG_OPAL_AMULET to Items.OPAL_AMULET, Items.UNSTRUNG_JADE_AMULET to Items.JADE_AMULET,
            Items.UNSTRUNG_TOPAZ_AMULET to Items.TOPAZ_AMULET)) {
            val data = CombinationData.values.single { it.resultItem == strung }
            assertEquals(setOf(u, Items.BALL_OF_WOOL), data.items.toSet())
            assertEquals(4.0, data.experience)
        }
    }

    @Test fun `enchantments follow zenyte`() {
        val expected = mapOf(
            Items.OPAL_RING to (Items.RING_OF_PURSUIT to SpellbookData.LVL_1_ENCHANT),
            Items.OPAL_NECKLACE to (Items.DODGY_NECKLACE to SpellbookData.LVL_1_ENCHANT),
            Items.OPAL_BRACELET to (Items.EXPEDITIOUS_BRACELET to SpellbookData.LVL_1_ENCHANT),
            Items.OPAL_AMULET to (Items.AMULET_OF_BOUNTY to SpellbookData.LVL_1_ENCHANT),
            Items.JADE_RING to (Items.RING_OF_RETURNING_5 to SpellbookData.LVL_2_ENCHANT),
            Items.JADE_NECKLACE to (Items.NECKLACE_OF_PASSAGE_5 to SpellbookData.LVL_2_ENCHANT),
            Items.JADE_BRACELET to (Items.FLAMTAER_BRACELET to SpellbookData.LVL_2_ENCHANT),
            Items.JADE_AMULET to (Items.AMULET_OF_CHEMISTRY to SpellbookData.LVL_2_ENCHANT),
            Items.TOPAZ_RING to (Items.EFARITAYS_AID to SpellbookData.LVL_3_ENCHANT),
            Items.TOPAZ_NECKLACE to (Items.NECKLACE_OF_FAITH to SpellbookData.LVL_3_ENCHANT),
            Items.TOPAZ_BRACELET to (Items.BRACELET_OF_SLAUGHTER to SpellbookData.LVL_3_ENCHANT),
            Items.TOPAZ_AMULET to (Items.BURNING_AMULET_5 to SpellbookData.LVL_3_ENCHANT),
        )
        for ((raw, pair) in expected) {
            val data = EnchantmentData.values().single { it.raw == raw }
            assertEquals(pair, data.product to data.spell, "raw $raw")
        }
    }

    @Test fun `lvl-1 enchant turns an opal ring into a ring of pursuit for 17,5 xp`() {
        N72Fixture().use { f ->
            f.inventory[0] = Item(Items.OPAL_RING)
            f.runes(SpellbookData.LVL_1_ENCHANT)
            assertTrue(JewelleryEnchantment.cast(f.player, SpellbookData.LVL_1_ENCHANT, 0, Items.OPAL_RING))
            assertEquals(Items.RING_OF_PURSUIT, f.inventory[0]?.id)
            verify(exactly = 1) { f.player.addXp(Skills.MAGIC, 17.5) }
            // Wrong tier: a jade ring is not a Lvl-1 target.
            f.inventory[1] = Item(Items.JADE_RING)
            f.tick(3)
            f.runes(SpellbookData.LVL_1_ENCHANT)
            assertFalse(JewelleryEnchantment.cast(f.player, SpellbookData.LVL_1_ENCHANT, 1, Items.JADE_RING))
            assertEquals(Items.JADE_RING, f.inventory[1]?.id)
        }
    }

    @Test fun `the gem menu only lists what bar gem and mould allow and casting takes bar plus gem`() {
        N72Fixture().use { f ->
            f.inventory.add(Items.SILVER_BAR, 2)
            f.inventory.add(Items.OPAL, 2)
            f.inventory.add(Items.RING_MOULD)
            assertEquals(listOf(Items.OPAL_RING), SilverGemJewellery.craftable(f.player).map { it.resultItem.id })
            f.inventory.add(Items.AMULET_MOULD)
            assertEquals(listOf(Items.OPAL_RING, Items.UNSTRUNG_OPAL_AMULET), SilverGemJewellery.craftable(f.player).map { it.resultItem.id })

            f.skills.setBaseLevel(Skills.CRAFTING, 1); f.skills.setCurrentLevel(Skills.CRAFTING, 1)
            f.player.queue(TaskPriority.STRONG) { SilverAction.craftSilver(this, f.player, SilverData.OPAL_RING_SILVER, 1) }
            f.tick(6)
            assertEquals(1, f.inventory.getItemCount(Items.OPAL_RING))
            assertEquals(1, f.inventory.getItemCount(Items.SILVER_BAR))
            assertEquals(1, f.inventory.getItemCount(Items.OPAL))
            verify(exactly = 1) { f.player.addXp(Skills.CRAFTING, 10.0) }

            // No gem: the 667 silver window opens as before.
            f.inventory.remove(Items.OPAL, 1)
            assertTrue(SilverGemJewellery.craftable(f.player).isEmpty())
            assertFalse(SilverGemJewellery.tryOpen(f.player))
        }
    }
}
