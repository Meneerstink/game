package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.plugins.content.skills.mining.RockType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Owner 2026-12-26 "wegaan alles doen 1 tot 6 en voor de orb moet de juiste volgorde gecontroleerd worden". */
class FamiliarDonorRoundTests {
    @Test
    fun `every forager finds something by itself, except the albino rat (cheese after its scroll) and the desert wyrm (ore with Burrow)`() {
        val foragers = SummoningCatalogue.inCategory(FamiliarCategory.FORAGER).map { it.pouch }.toSet()
        assertEquals(setOf(SummoningPouchData.ALBINO_RAT, SummoningPouchData.DESERT_WYRM), foragers - FamiliarUpkeep.FORAGE.keys)
        assertEquals(emptySet(), FamiliarUpkeep.FORAGE.keys - foragers, "a familiar without a pack to put it in")
    }

    @Test
    fun `every roll of a forage table picks an item by its weight`() {
        FamiliarUpkeep.FORAGE.forEach { (pouch, table) ->
            val picked = (0 until table.totalWeight).groupingBy { table.pick(it) }.eachCount()
            assertEquals(table.items.toMap(), picked, pouch.name)
        }
        assertEquals(128, FamiliarUpkeep.FORAGE.getValue(SummoningPouchData.MACAW).totalWeight)
    }

    @Test
    fun `the owner is warned at one minute and at thirty seconds and at no other cycle`() {
        assertEquals(listOf(50, 100), (0..5_000).filter { FamiliarUpkeep.warning(it, 600) != null })
        assertEquals(FamiliarUpkeep.ONE_MINUTE_LEFT, FamiliarUpkeep.warning(100, 600))
        assertEquals(FamiliarUpkeep.HALF_MINUTE_LEFT, FamiliarUpkeep.warning(50, 600))
    }

    @Test
    fun `every familiar but the phoenix calls out`() {
        assertEquals(setOf(SummoningPouchData.PHOENIX), SummoningPouchData.values.toSet() - FamiliarOverheads.LINES.keys)
        FamiliarOverheads.LINES.forEach { (pouch, lines) -> assertTrue(lines.isNotEmpty() && lines.none { it.isBlank() }, pouch.name) }
    }

    @Test
    fun `the void shifter saves below ten percent, never a dead player`() {
        assertTrue(FamiliarPerks.belowShiftThreshold(9, 99))
        assertFalse(FamiliarPerks.belowShiftThreshold(10, 99))
        assertFalse(FamiliarPerks.belowShiftThreshold(0, 99))
    }

    @Test
    fun `titans defend against melee and the wolpertinger against magic only`() {
        assertEquals(1.05, FamiliarPerks.defenceMultiplier(SummoningPouchData.IRON_TITAN, magic = false))
        assertEquals(1.075, FamiliarPerks.defenceMultiplier(SummoningPouchData.STEEL_TITAN, magic = false))
        assertEquals(1.025, FamiliarPerks.defenceMultiplier(SummoningPouchData.WOLPERTINGER, magic = true))
        assertEquals(1.0, FamiliarPerks.defenceMultiplier(SummoningPouchData.STEEL_TITAN, magic = true))
        assertEquals(1.0, FamiliarPerks.defenceMultiplier(SummoningPouchData.WOLPERTINGER, magic = false))
        assertEquals(1.0, FamiliarPerks.defenceMultiplier(null as SummoningPouchData?, magic = false))
    }

    @Test
    fun `the bunyip takes raw fish only and the geyser titan fills every amulet to four`() {
        assertNotNull(FamiliarPerks.BUNYIP_FISH[Items.RAW_SHARK])
        assertNull(FamiliarPerks.BUNYIP_FISH[Items.RAW_CHICKEN])
        assertEquals(setOf(Items.AMULET_OF_GLORY_4, Items.AMULET_OF_GLORY_T4), FamiliarPerks.GLORIES.values.toSet())
        assertEquals(8, FamiliarPerks.GLORIES.size)
    }

    @Test
    fun `the left-click choice lists the actions in the order of the cache's own window 880`() {
        assertEquals((0..6).toList(), FamiliarAction.ORDERED.map { it.leftClickValue })
        assertEquals("Follower Details", FamiliarAction.ORDERED.first().label)
    }

    @Test
    fun `the desert wyrm digs up the best ore it can reach and never silver or better`() {
        val iron = RockType.IRON.objectIds.first()
        val clay = RockType.CLAY.objectIds.first()
        val runite = RockType.RUNITE.objectIds.first()
        assertEquals(RockType.IRON.reward, FamiliarAbilities.burrowOre(listOf(clay, iron, runite)))
        assertEquals(RockType.CLAY.reward, FamiliarAbilities.burrowOre(listOf(clay, runite)))
        assertNull(FamiliarAbilities.burrowOre(listOf(runite)))
        assertNull(FamiliarAbilities.burrowOre(emptyList()))
    }

    @Test
    fun `only the honey badger, the talon beast and the spirit dagannoth sometimes hit more than once`() {
        assertEquals(2, FamiliarCombat.hitsPerAttack(SummoningPouchData.HONEY_BADGER, 0, onPlayer = false))
        assertEquals(3, FamiliarCombat.hitsPerAttack(SummoningPouchData.TALON_BEAST, 0, onPlayer = false))
        SummoningPouchData.values.forEach { assertEquals(1, FamiliarCombat.hitsPerAttack(it, 1, onPlayer = false), it.name) }
        val several = SummoningPouchData.values.filter { FamiliarCombat.hitsPerAttack(it, 0, onPlayer = false) > 1 }
        assertEquals(setOf(SummoningPouchData.HONEY_BADGER, SummoningPouchData.TALON_BEAST, SummoningPouchData.SPIRIT_DAGANNOTH), several.toSet())
        assertEquals(2, FamiliarCombat.hitsPerAttack(SummoningPouchData.SPIRIT_DAGANNOTH, 0, onPlayer = false))
    }

    @Test
    fun `against players only the spirit dagannoth hits more than once`() {
        val several = SummoningPouchData.values.filter { FamiliarCombat.hitsPerAttack(it, 0, onPlayer = true) > 1 }
        assertEquals(listOf(SummoningPouchData.SPIRIT_DAGANNOTH), several)
        SummoningPouchData.values.forEach { assertFalse(FamiliarCombat.tramples(it, moved = true, onPlayer = true), it.name) }
    }

    @Test
    fun `the graahk strikes twice only when it had to walk to its target`() {
        assertTrue(FamiliarCombat.tramples(SummoningPouchData.SPIRIT_GRAAHK, moved = true, onPlayer = false))
        assertFalse(FamiliarCombat.tramples(SummoningPouchData.SPIRIT_GRAAHK, moved = false, onPlayer = false))
        assertFalse(FamiliarCombat.tramples(SummoningPouchData.SPIRIT_LARUPIA, moved = true, onPlayer = false))
    }

    @Test
    fun `only the Tz-Kih and the abyssal titan take Prayer instead of hitpoints`() {
        val drains = SummoningPouchData.values.filter { FamiliarCombat.drainsPrayer(it) }.toSet()
        assertEquals(setOf(SummoningPouchData.SPIRIT_TZ_KIH, SummoningPouchData.ABYSSAL_TITAN), drains)
    }

    @Test
    fun `the giant ent helps with fruit trees, belladonna and cacti and the wolpertinger with berries`() {
        val ent = SeedType.values().filter { FamiliarPerks.extraHarvest(SummoningPouchData.GIANT_ENT, it) == 50 }.toSet()
        assertEquals(setOf(SeedType.FruitTree, SeedType.Belladonna, SeedType.Cactus), ent)
        val wolpertinger = SeedType.values().filter { FamiliarPerks.extraHarvest(SummoningPouchData.WOLPERTINGER, it) == 100 }
        assertEquals(listOf(SeedType.Bush), wolpertinger)
        assertTrue(SeedType.values().all { FamiliarPerks.extraHarvest(null as SummoningPouchData?, it) == 0 })
    }

    @Test
    fun `every familiar with an attack of its own may be ordered to attack`() {
        listOf(SummoningPouchData.SMOKE_DEVIL, SummoningPouchData.KARAMTHULHU_OVERLORD, SummoningPouchData.BARKER_TOAD).forEach {
            assertEquals(true, FamiliarCapabilityTable.forNpc(it.npc)?.canReceiveAttackCommand, it.name)
        }
    }
}
