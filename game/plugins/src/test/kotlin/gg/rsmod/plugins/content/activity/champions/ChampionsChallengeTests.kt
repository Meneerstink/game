package gg.rsmod.plugins.content.activity.champions

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The numbers and rules of the OSRS Wiki page "Champions' Challenge" (2026-12-25). */
class ChampionsChallengeTests {
    private val defs get() = BacklogBundleWorld.world.definitions

    @Test
    fun `experience equals the wiki totals with and without the lamps`() {
        // "A total of 40,348 Hitpoints and Slayer experience is rewarded from defeating all the champions and claiming all the lamps."
        assertEquals(40_348, Champion.values().sumOf { it.xp + ChampionsRewards.lampXp(it) })
    }

    @Test
    fun `every champion has his npc, his scroll and a rule of his own`() {
        assertEquals(10, Champion.CHALLENGERS.size)
        Champion.values().forEach { c ->
            assertTrue(defs.get(NpcDef::class.java, c.npc).options.contains("Attack"), "${c.title} can be attacked")
        }
        Champion.CHALLENGERS.forEach { c ->
            val def = defs.get(ItemDef::class.java, c.scroll)
            assertEquals("Champion's scroll", def.name)
            assertEquals("Read", def.inventoryMenu[0])
        }
        assertEquals(Champion.values().size, Champion.values().map { it.rule }.toSet().size)
    }

    @Test
    fun `the style rules of the fights`() {
        fun allowed(c: Champion) = CombatClass.values().filter { ChampionsChallenge.allowsStyle(c.rule, it) }.toSet()
        assertEquals(setOf(CombatClass.MAGIC), allowed(Champion.GOBLIN))
        assertEquals(setOf(CombatClass.RANGED), allowed(Champion.SKELETON))
        assertEquals(setOf(CombatClass.MELEE), allowed(Champion.GIANT))
        assertEquals(setOf(CombatClass.MELEE, CombatClass.RANGED), allowed(Champion.ZOMBIE))
        assertEquals(setOf(CombatClass.MAGIC, CombatClass.RANGED), allowed(Champion.HOBGOBLIN))
        assertEquals(setOf(CombatClass.MELEE, CombatClass.MAGIC), allowed(Champion.JOGRE))
        listOf(Champion.IMP, Champion.GHOUL, Champion.EARTH_WARRIOR, Champion.LESSER_DEMON, Champion.LEON).forEach { assertEquals(3, allowed(it).size) }
    }

    @Test
    fun `Leon waits until all ten are beaten and the lamps come one by one`() {
        val nine = Champion.ALL_CHALLENGERS and Champion.JOGRE.bit.inv()
        assertFalse(ChampionsChallenge.mayFightLeon(nine))
        assertTrue(ChampionsChallenge.mayFightLeon(nine or Champion.JOGRE.bit))
        var lamps = Champion.GOBLIN.bit or Champion.LEON.bit
        assertEquals(Champion.GOBLIN, ChampionsRewards.nextLamp(lamps))
        lamps = lamps and Champion.GOBLIN.bit.inv()
        assertEquals(Champion.LEON, ChampionsRewards.nextLamp(lamps))
        assertEquals(null, ChampionsRewards.nextLamp(0))
    }

    @Test
    fun `the scroll sources are monsters of this game`() {
        assertEquals(listOf(Champion.GIANT), ChampionScrolls.championsOf("Hill Giant"))
        assertEquals(listOf(Champion.SKELETON, Champion.ZOMBIE), ChampionScrolls.championsOf("Skogre"))
        assertTrue(ChampionScrolls.championsOf("Cyclops").isEmpty())
        val names = (0 until defs.getCount(NpcDef::class.java)).mapNotNull { defs.getNullable(NpcDef::class.java, it)?.name?.lowercase() }.toSet()
        Champion.CHALLENGERS.forEach { c -> assertTrue(ChampionScrolls.SOURCES.getValue(c).any { it in names }, "${c.title} has a source here") }
    }

    @Test
    fun `the cape, the lamp and the chest are the imported ones`() {
        val cape = defs.get(ItemDef::class.java, ChampionsRewards.CAPE)
        assertEquals("Champion's cape", cape.name)
        assertEquals(1, cape.equipSlot)
        val lamp = defs.get(ItemDef::class.java, ChampionsRewards.LAMP)
        assertEquals("Champion's lamp", lamp.name)
        assertTrue(lamp.inventoryMenu.contains("Rub"))
        assertEquals("Open", defs.get(ObjectDef::class.java, ChampionsRewards.CHEST).options[0])
        assertEquals("Search", defs.get(ObjectDef::class.java, ChampionsRewards.CHEST_OPEN).options[0])
        // The ten banners of the cellar are multilocs on the varbits this game writes.
        ChampionsChallenge.BANNERS.values.forEachIndexed { i, varbit -> assertEquals(varbit, defs.get(ObjectDef::class.java, 46960 + i).varbit) }
    }
}
