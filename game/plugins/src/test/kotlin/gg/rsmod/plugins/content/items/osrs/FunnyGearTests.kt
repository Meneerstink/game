package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.content.combat.CombatAnimation
import gg.rsmod.plugins.content.mechanics.moderation.AdminItems
import gg.rsmod.plugins.content.mechanics.moderation.AdminItemsTests
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** GRAPPIG-2912 (owner 2026-12-29: "importeer 50 hilarische dingen ... waaronder zoiezo de clown outfit"). */
class FunnyGearTests {
    /** With items.yml: the slot and the hidden hands come from there, not from the cache. */
    private val definitions = AdminItemsTests.definitions

    @Test
    fun `fifty items, each in the cache under its own name with an option and a slot to wear it`() {
        assertEquals(50, FunnyGear.ALL.size)
        val clothes = EquipmentType.values().map { it.id }
        for (piece in FunnyGear.ALL) {
            val def = assertNotNull(definitions.getNullable(ItemDef::class.java, piece.item), piece.name)
            assertEquals(piece.name, def.name)
            assertTrue(def.inventoryMenu.filterNotNull().any { it == "Wear" || it == "Wield" }, "${piece.name}: ${def.inventoryMenu.toList()}")
            assertTrue(def.equipSlot in clothes, "${piece.name}: slot ${def.equipSlot}")
        }
    }

    @Test
    fun `every piece is for sale in exactly one costume and has a price`() {
        assertEquals(FunnyGear.ALL.map { it.osrs }.sorted(), FunnyGear.Costume.values().flatMap { it.osrs.toList() }.sorted())
        assertEquals(FunnyGear.Costume.values().toList(), FunnyGear.FOR_SALE)
        assertEquals(1_250, FunnyGear.Costume.CLOWN.price)
        assertTrue(FunnyGear.FOR_SALE.all { it.price == it.items.size * FunnyGear.PIECE_PRICE })
        assertEquals(FunnyGear.FOR_SALE.size, FunnyGear.FOR_SALE.map { it.named }.toSet().size, "one row per costume, each with its own name")
    }

    @Test
    fun `the item tool shows them`() {
        val shown = AdminItems.entries(definitions).filter { !it.searchOnly }.map { it.id }.toSet()
        assertEquals(emptyList(), FunnyGear.ALL.filter { it.item !in shown }.map { it.name })
    }

    @Test
    fun `skis, carrot sword and cursed banana have their own OSRS moves`() {
        for ((osrs, attack) in mapOf(26649 to 9347, 24537 to 8640, 25500 to 6278)) {
            val item = assertNotNull(FunnyGear.id(osrs))
            assertTrue(FunnyGear.seq(attack) > 0, "sequence $attack")
            assertTrue(item in assertNotNull(CombatAnimation.getItemAnimation(itemId = item)).itemIds, "$osrs")
        }
    }

    @Test
    fun `only the beach boxing gloves hide the bare hands`() {
        val gloves = FunnyGear.ids(11705, 11706)
        assertEquals(gloves, FunnyGear.ALL.map { it.item }.filter { definitions.get(ItemDef::class.java, it).removeHands })
    }
}
