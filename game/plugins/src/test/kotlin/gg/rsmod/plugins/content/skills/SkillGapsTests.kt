package gg.rsmod.plugins.content.skills

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.cooking.PieFilling
import gg.rsmod.plugins.content.skills.cooking.CookingData
import gg.rsmod.plugins.content.skills.crafting.gems.GemAction
import gg.rsmod.plugins.content.skills.crafting.gems.GemData
import gg.rsmod.plugins.content.skills.fletching.arrows.ArrowData
import gg.rsmod.plugins.content.skills.fletching.bolttips.BoltTipData
import gg.rsmod.plugins.content.skills.herblore.mixing.PotionData
import gg.rsmod.plugins.content.skills.mining.Mining
import gg.rsmod.plugins.content.skills.mining.RockType
import gg.rsmod.plugins.content.skills.thieving.PickLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The skill gaps the owner approved on 25-12 (UITKOMST blok H). */
class SkillGapsTests {
    private fun crushed(gem: GemData, level: Int) = (0..255).count { GemAction.crushes(gem, level, it) }

    @Test
    fun `soft gems crush less often at a higher Crafting level`() {
        val soft = GemData.values().filter { it.lowChance != -1 }
        assertEquals(3, soft.size)
        soft.forEach { assertTrue(crushed(it, 99) < crushed(it, 1), "$it: ${crushed(it, 1)} -> ${crushed(it, 99)}") }
        GemData.values().filter { it.lowChance == -1 }.forEach { assertEquals(0, crushed(it, 1), "$it never crushes") }
    }

    @Test
    fun `a better Varrock armour covers more rocks`() {
        val tiers = listOf(Items.VARROCK_ARMOUR_1, Items.VARROCK_ARMOUR_2, Items.VARROCK_ARMOUR_3, Items.VARROCK_ARMOUR_4)
        val covered = tiers.map { tier -> RockType.values().filter { Mining.varrockArmourWorks(it, tier) }.toSet() }
        covered.zipWithNext().forEach { (low, high) -> assertTrue(high.containsAll(low) && high.size > low.size) }
        assertTrue(RockType.COAL in covered[0])
        assertFalse(RockType.RUNITE in covered[2])
        assertTrue(RockType.RUNITE in covered[3])
        assertTrue(RockType.values().none { Mining.varrockArmourWorks(it, null) || Mining.varrockArmourWorks(it, Items.IRON_PLATEBODY) })
        listOf(RockType.ESSENCE, RockType.GEM).forEach { assertFalse(Mining.varrockArmourWorks(it, Items.VARROCK_ARMOUR_4), "$it") }
        assertEquals(0.1, Mining.VARROCK_ARMOUR_CHANCE)
    }

    @Test
    fun `every pie can be filled from a shell to something the range bakes`() {
        val steps = PieFilling.STEPS
        assertEquals(steps.size, steps.map { it.base to it.filling }.toSet().size, "a pair may be bound only once")
        val pies =
            listOf(
                Items.UNCOOKED_MEAT_PIE, Items.RAW_MUD_PIE, Items.RAW_GARDEN_PIE, Items.RAW_FISH_PIE,
                Items.RAW_ADMIRAL_PIE, Items.RAW_WILD_PIE, Items.RAW_SUMMER_PIE,
            )
        pies.forEach { pie ->
            assertTrue(CookingData.values().any { it.raw == pie }, "pie $pie bakes")
            var at = pie
            var count = 0
            while (at != Items.PIE_SHELL && count++ < 5) at = steps.first { it.result == at }.base
            assertEquals(Items.PIE_SHELL, at, "pie $pie starts at a shell")
        }
    }

    @Test
    fun `a small last set of arrows is offered and earns its share`() {
        assertEquals(1, ArrowData.sets(1, 15))
        assertEquals(1, ArrowData.sets(15, 15))
        assertEquals(2, ArrowData.sets(16, 15))
        assertEquals(10, ArrowData.sets(10_000, 15))
        ArrowData.values().forEach {
            assertEquals(it.experience, it.experienceFor(it.amount), 1e-9)
            assertEquals(it.experience / it.amount, it.experienceFor(1), 1e-9)
        }
    }

    @Test
    fun `lock picking gets easier with the level`() {
        assertTrue(PickLock.chance(13) in 56..64, "about 77% fails at 13: ${PickLock.chance(13)}")
        assertTrue(PickLock.chance(99) in 249..253, "about 2% fails at 99: ${PickLock.chance(99)}")
        assertFalse(PickLock.succeeds(99, 255))
        assertTrue(PickLock.succeeds(1, 0))
    }

    @Test
    fun `onyx gives 24 tips and the essence mix is an essence mix`() {
        assertEquals(24, BoltTipData.ONYX.amount)
        assertEquals(Items.MAGIC_ESSENCE_MIX_2, PotionData.MAGIC_ESSENCE_MIX.product)
    }
}
