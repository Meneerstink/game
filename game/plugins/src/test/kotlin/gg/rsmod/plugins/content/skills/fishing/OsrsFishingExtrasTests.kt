package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.skills.cooking.CookingData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** LIJST 24-12 point 4: anglerfish, sacred eel, the better harpoons, angler's outfit and fish barrel follow the OSRS Wiki numbers. */
class OsrsFishingExtrasTests {
    @Test
    fun `anglerfish and sacred eel have the OSRS level, xp and catch chance`() {
        assertEquals(82, Fish.ANGLERFISH.level)
        assertEquals(120.0, Fish.ANGLERFISH.xp)
        assertEquals(87, Fish.SACRED_EEL.level)
        assertEquals(105.0, Fish.SACRED_EEL.xp)
        // 1 + floor(low * (99 - L) / 98 + high * (L - 1) / 98 + 0.5) out of 256
        assertEquals(37, Fish.ANGLERFISH.chance(99))
        assertEquals(61, Fish.SACRED_EEL.chance(99))
        assertEquals(listOf(FishingItems.SANDWORMS), FishingTool.ANGLER_ROD.baitId)
        assertEquals(listOf(Items.FISHING_BAIT), FishingTool.SACRED_EEL_ROD.baitId)
    }

    @Test
    fun `the bait spot on the OSRS tiles catches anglerfish or sacred eel and nowhere else`() {
        val (ax, az, ah) = Fishing.ANGLERFISH_SPOTS.first()
        val (sx, sz, sh) = Fishing.SACRED_EEL_SPOTS.first()
        assertEquals(FishingTool.ANGLER_ROD, Fishing.spotTool(ax, az, ah, FishingTool.FISHING_ROD_SEA))
        assertEquals(FishingTool.SACRED_EEL_ROD, Fishing.spotTool(sx, sz, sh, FishingTool.FISHING_ROD_SEA))
        assertEquals(FishingTool.FISHING_ROD_SEA, Fishing.spotTool(2638, 3444, 0, FishingTool.FISHING_ROD_SEA))
        assertEquals(FishingTool.SMALL_FISHING_NET, Fishing.spotTool(ax, az, ah, FishingTool.SMALL_FISHING_NET))
    }

    @Test
    fun `cooking anglerfish and dark crab follows the OSRS burn charts`() {
        val angler = CookingData.ANGLERFISH
        assertEquals(listOf(84, 1, 200, 1, 220, 12, 260), listOf(angler.levelRequirement, angler.lowChance, angler.highChance, angler.rangeLowChance, angler.rangeHighChance, angler.gauntletLowChance, angler.gauntletHighChance))
        assertEquals(230.0, angler.experience)
        assertEquals(Items.ANGLERFISH, angler.cooked)
        val crab = CookingData.DARK_CRAB
        assertEquals(listOf(90, 10, 222), listOf(crab.levelRequirement, crab.lowChance, crab.highChance))
        assertEquals(215.0, crab.experience)
        assertEquals(Fish.DARK_CRAB.id, crab.raw)
    }

    @Test
    fun `a dissected sacred eel gives 3 to 9 scales by Cooking level and 100 xp plus 3 per scale`() {
        assertEquals(3, Fishing.sacredEelScales(72, 0))
        assertEquals(5, Fishing.sacredEelScales(79, 2))
        assertEquals(4, Fishing.sacredEelScales(80, 0))
        assertEquals(8, Fishing.sacredEelScales(99, 2))
        assertEquals(9, Fishing.sacredEelScales(104, 2))
        assertEquals(9, Fishing.sacredEelScales(120, 2))
        assertEquals(109.0, Fishing.sacredEelXp(3))
        assertEquals(127.0, Fishing.sacredEelXp(9))
    }

    @Test
    fun `the best harpoon the Fishing level allows is used`() {
        val all = setOf(KourendItems.DRAGON_HARPOON, FishingItems.CRYSTAL_HARPOON, FishingItems.INFERNAL_HARPOON)
        assertNull(Harpoons.best(all, 60))
        assertEquals(Harpoons.Kind.DRAGON, Harpoons.best(all, 61))
        assertEquals(Harpoons.Kind.CRYSTAL, Harpoons.best(all, 71))
        assertEquals(Harpoons.Kind.INFERNAL, Harpoons.best(setOf(KourendItems.DRAGON_HARPOON, FishingItems.INFERNAL_HARPOON), 75))
        assertEquals(Harpoons.Kind.DRAGON, Harpoons.best(setOf(KourendItems.DRAGON_HARPOON, FishingItems.INFERNAL_HARPOON), 74))
        assertEquals(1.35, Harpoons.Kind.CRYSTAL.boost)
        assertEquals(1.2, Harpoons.Kind.INFERNAL.boost)
        assertEquals(1.2, Harpoons.Kind.DRAGON.boost)
        // Wiki Infernal harpoon: half the Cooking xp of the fish (shark 210).
        assertEquals(105.0, Harpoons.infernalXp(Items.RAW_SHARK))
        assertNull(Harpoons.infernalXp(Items.CASKET))
    }

    @Test
    fun `the angler's outfit gives 2,5 percent as a set and the piece shares otherwise`() {
        val set = setOf(FishingItems.ANGLER_HAT, FishingItems.ANGLER_TOP, FishingItems.ANGLER_WADERS, FishingItems.ANGLER_BOOTS)
        assertEquals(0.025, Fishing.anglerBonus(set))
        assertEquals(0.004, Fishing.anglerBonus(setOf(FishingItems.ANGLER_HAT)))
        assertEquals(0.018, Fishing.anglerBonus(set - FishingItems.ANGLER_BOOTS), 1e-9)
        assertEquals(0.0, Fishing.anglerBonus(emptySet()))
    }

    @Test
    fun `the fish barrel takes raw fish only and its contents text round-trips`() {
        assertTrue(FishingItems.RAW_ANGLERFISH in FishBarrel.FISH)
        assertTrue(Items.RAW_SHARK in FishBarrel.FISH)
        assertFalse(Items.CASKET in FishBarrel.FISH)
        assertFalse(Items.RAW_KARAMBWANJI in FishBarrel.FISH)
        val map = FishBarrel.parse("383:20,26334:8")
        assertEquals(mapOf(383 to 20, 26334 to 8), map)
        assertEquals("383:20,26334:8", FishBarrel.format(map))
        assertEquals(28, FishBarrel.CAPACITY)
    }

    @Test
    fun `shark lures follow the OSRS charts - chance, ticks, xp and the amount used`() {
        // Wiki Raw shark: low/high 9/120, 13/180, 18/240 with a harpoon; at 99 the chance is 1 + high.
        assertEquals(listOf(121, 181, 241), SharkLure.values().map { Fish.SHARK.chance(99, 1.0, it.chance) })
        assertEquals(listOf(10, 14, 19), SharkLure.values().map { Fish.SHARK.chance(1, 1.0, it.chance) })
        // Dragon harpoon 9/144, 13/216, 18/288; crystal 12/162, 18/243, 24/324.
        assertEquals(listOf(145, 217, 289), SharkLure.values().map { Fish.SHARK.chance(99, 1.2, it.chance) })
        assertEquals(listOf(163, 244, 325), SharkLure.values().map { Fish.SHARK.chance(99, 1.35, it.chance) })
        assertEquals(41, Fish.SHARK.chance(99))
        assertEquals(listOf(5.5, 5.0, 4.5), SharkLure.values().map { (it.ticks(true) + it.ticks(false)) / 2.0 })
        assertEquals(listOf(27.5, 22.0, 17.6), SharkLure.values().map { it.xp })
        assertNull(SharkLure.of(5, 0))
        assertEquals(SharkLure.ONE, SharkLure.of(1, 80))
        assertEquals(SharkLure.THREE, SharkLure.of(5, 4))
        assertEquals(SharkLure.FIVE, SharkLure.of(5, 5))
    }
}
