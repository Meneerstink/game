package gg.rsmod.plugins.content.skills.mining

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import gg.rsmod.plugins.content.mechanics.deadman.items.Sacks
import gg.rsmod.plugins.content.skills.cooking.UgthankiKebab
import gg.rsmod.plugins.content.skills.herblore.mixing.PotionData
import gg.rsmod.plugins.content.skills.prayer.burying.Bonecrusher
import io.mockk.every
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AUDIT-KLEIN-2312: the bags, the Bonecrusher, the ugthanki kebab and Serum 207 follow the OSRS Wiki of 25-12-2026. */
class AuditKleinTests {
    private val f = DeadmanPlayerFixture()
    private val p = f.player
    private val xp = mutableMapOf<Int, Double>()

    init {
        (
            MiningBags.GEMS + UgthankiKebab.CHOPPING.flatMap { (k, v) -> listOf(k.first, k.second, v) } + listOf(
                Items.COAL, Items.KNIFE, Items.PITTA_BREAD, Items.UGTHANKI_KEBAB, Items.UGTHANKI_KEBAB_1885, Items.BONES, Items.LONG_BONE,
                MiningBags.COAL_BAG, MiningBags.COAL_BAG_OPEN, MiningBags.GEM_BAG, MiningBags.GEM_BAG_OPEN, Bonecrusher.BONECRUSHER,
                Bonecrusher.NECKLACE, KourendItems.DRAGONBONE_NECKLACE, KourendItems.HYDRA_TAIL,
            )
        ).distinct().forEach { f.define(it) }
        every { p.skills.getMaxLevel(any()) } returns 99
        every { p.skills.getCurrentLevel(any()) } returns 99
        every { p.addXp(any(), any(), any(), any()) } answers { xp.merge(firstArg(), secondArg()) { a, b -> a + b } }
    }

    @Test
    fun `a coal bag holds 27 coal and smelting takes the inventory first`() {
        p.inventory.add(MiningBags.COAL_BAG)
        p.inventory.add(Items.COAL, 27)
        MiningBags.fillCoal(p)
        assertEquals(27, MiningBags.coal(p))
        p.inventory.add(Items.COAL, 2)
        MiningBags.fillCoal(p)
        assertEquals(27, MiningBags.coal(p), "full")
        assertEquals(29, MiningBags.coalAvailable(p))
        assertTrue(MiningBags.takeCoal(p, 8))
        assertEquals(0, p.inventory.getItemCount(Items.COAL))
        assertEquals(21, MiningBags.coal(p))
        assertFalse(MiningBags.takeCoal(p, 22))
        assertFalse(MiningBags.canDestroy(p, MiningBags.COAL_BAG))
        MiningBags.emptyCoal(p)
        assertEquals(21, p.inventory.getItemCount(Items.COAL))
        assertEquals(0, MiningBags.coal(p))
        p.inventory.remove(MiningBags.COAL_BAG)
        p.attr[MiningBags.COAL] = 5
        assertEquals(21, MiningBags.coalAvailable(p), "the bag must be carried")
    }

    @Test
    fun `an open coal bag takes mined coal, a closed one does not`() {
        p.inventory.add(MiningBags.COAL_BAG)
        Sacks.add(p, Items.COAL, 1)
        assertEquals(1, p.inventory.getItemCount(Items.COAL))
        MiningBags.toggle(p, p.inventory.getItemIndex(MiningBags.COAL_BAG, false))
        assertTrue(p.inventory.contains(MiningBags.COAL_BAG_OPEN))
        assertTrue(MiningBags.takesMined(p, Items.COAL))
        assertTrue(Sacks.add(p, Items.COAL, 1).hasSucceeded())
        assertEquals(1, MiningBags.coal(p))
        assertEquals(1, p.inventory.getItemCount(Items.COAL))
        assertEquals(0, Sacks.autoStore(p, Items.COAL, 1), "coal from drops stays out")
    }

    @Test
    fun `an open gem bag takes 60 of each gem`() {
        p.inventory.add(MiningBags.GEM_BAG)
        assertEquals(0, Sacks.autoStore(p, Items.UNCUT_RUBY, 1))
        MiningBags.toggle(p, p.inventory.getItemIndex(MiningBags.GEM_BAG, false))
        assertEquals(59, Sacks.autoStore(p, Items.UNCUT_RUBY, 59))
        p.inventory.add(Items.UNCUT_RUBY, 3)
        Sacks.afterPickup(p, Items.UNCUT_RUBY, 3)
        assertEquals(60, MiningBags.gems(p)[Items.UNCUT_RUBY])
        assertEquals(2, p.inventory.getItemCount(Items.UNCUT_RUBY))
        assertEquals(1, Sacks.autoStore(p, Items.UNCUT_DRAGONSTONE, 1))
        MiningBags.emptyGems(p)
        assertEquals(60 + 1 + 2, MiningBags.GEMS.sumOf { p.inventory.getItemCount(it) + (MiningBags.gems(p)[it] ?: 0) }, "nothing lost")
        assertEquals(28, p.inventory.occupiedSlotCount)
    }

    @Test
    fun `the bonecrusher gives half the xp, all of it with the elite diary`() {
        assertFalse(Bonecrusher.crush(p, Item(Items.BONES)))
        p.inventory.add(Bonecrusher.BONECRUSHER)
        assertTrue(Bonecrusher.crush(p, Item(Items.BONES)))
        assertEquals(2.25, xp[Skills.PRAYER])
        assertFalse(Bonecrusher.crush(p, Item(Items.LONG_BONE)), "tertiary bones drop as usual")
        Diaries.setClaimed(p, Diaries.Diary.MORYTANIA, 4)
        assertTrue(Bonecrusher.crush(p, Item(Items.BONES, 2)))
        assertEquals(2.25 + 9.0, xp[Skills.PRAYER])
        Bonecrusher.toggle(p)
        assertFalse(Bonecrusher.crush(p, Item(Items.BONES)))
        Bonecrusher.toggle(p)
        assertFalse(Bonecrusher.combine(p))
        p.inventory.add(KourendItems.DRAGONBONE_NECKLACE)
        p.inventory.add(KourendItems.HYDRA_TAIL)
        assertTrue(Bonecrusher.combine(p))
        assertEquals(1, p.inventory.occupiedSlotCount)
        Bonecrusher.dismantle(p, p.inventory.getItemIndex(Bonecrusher.NECKLACE, false))
        assertEquals(3, p.inventory.occupiedSlotCount)
        assertTrue(Bonecrusher.combine(p))
        p.inventory.remove(Bonecrusher.NECKLACE)
        assertFalse(Bonecrusher.owned(p))
        p.equipment[EquipmentType.AMULET.id] = Item(Bonecrusher.NECKLACE)
        assertTrue(Bonecrusher.crush(p, Item(Items.BONES)))
    }

    @Test
    fun `an ugthanki kebab can be chopped in any order`() {
        fun orders(bowl: Int, left: List<Int>): List<Int> =
            if (left.isEmpty()) listOf(bowl) else left.flatMap { food -> UgthankiKebab.CHOPPING[bowl to food]?.let { orders(it, left - food) } ?: emptyList() }
        // Onion first is the older recipe of cutting_recipes.plugin.kts, so this table holds the other four orders.
        assertEquals(listOf(Items.KEBAB_MIX), orders(Items.BOWL, listOf(Items.TOMATO, Items.ONION, Items.UGTHANKI_MEAT)).distinct())
        assertEquals(listOf(Items.KEBAB_MIX), orders(Items.CHOPPED_ONION, listOf(Items.TOMATO, Items.UGTHANKI_MEAT)).distinct())
        assertEquals(0.46, UgthankiKebab.chance(1), 0.01)
        assertEquals(1.0, UgthankiKebab.chance(37), 0.01)
        assertTrue(UgthankiKebab.chance(30) < 1.0)
        p.inventory.add(Items.KEBAB_MIX, 2)
        p.inventory.add(Items.PITTA_BREAD, 2)
        every { p.skills.getCurrentLevel(any()) } returns 1
        assertTrue(UgthankiKebab.make(p, 0.4))
        assertTrue(UgthankiKebab.make(p, 0.5))
        assertFalse(UgthankiKebab.make(p, 0.4))
        assertEquals(40.0, xp[Skills.COOKING])
        assertEquals(listOf(1, 1, 2), listOf(UgthankiKebab.GOOD, UgthankiKebab.SMELLING, Items.BOWL).map { p.inventory.getItemCount(it) })
    }

    @Test
    fun `serum 207 is ashes in a tarromin potion`() {
        val serum = PotionData.values().single { it.product == Items.SERUM_207_3 }
        assertEquals(listOf(Items.TARROMIN_POTION_UNF, Items.ASHES, 15), listOf(serum.primary, serum.secondary, serum.levelRequirement))
        assertEquals(50.0, serum.experience)
    }
}
