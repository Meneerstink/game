package gg.rsmod.plugins.content.npcs.bulk

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.content.combat.attack.AnimSkeletons
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.api.ext.NPC_STRENGTH_BONUS_INDEX
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Loads the real `data/cfg/npcs/combat-defs.json` against the real rev-667 cache. This is the
 * whole-roster check the project's completeness rule asks for: every row must be a cache npc,
 * every source lifepoints value must be real HP * 10 and is converted to 1:1 runtime HP, every animation
 * left on a definition must exist in the cache, and the table must actually cover the
 * attackable npcs it was generated for rather than a handful of exemplars.
 */
class BulkNpcCombatDefsTests {
    @Test
    fun `the whole generated table loads against the real cache`() {
        val result = BulkNpcCombatDefs.load(definitions, TABLE)

        assertEquals(0, result.skippedUnknownNpc, "every row must refer to an npc id present in the 667 cache")
        assertTrue(result.defs.size > 4000, "expected the table to cover thousands of attackable npcs, got ${result.defs.size}")

        val badLifepoints = result.defs.filter { (_, def) -> def.lifepoints <= 0 }
        assertTrue(badLifepoints.isEmpty(), "runtime lifepoints must be positive: ${badLifepoints.keys.take(10)}")

        val badAnims =
            result.defs.filter { (_, def) ->
                listOf(def.attackAnimation, def.blockAnimation, *def.deathAnimation.toTypedArray())
                    .any { it > -1 && definitions.getNullable(AnimDef::class.java, it) == null }
            }
        assertTrue(badAnims.isEmpty(), "animation ids must exist in the cache: ${badAnims.keys.take(10)}")

        val badStats = result.defs.filter { (_, def) -> def.stats.size != 5 || def.stats.any { it < 1 } }
        assertTrue(badStats.isEmpty(), "every stat must be at least 1: ${badStats.keys.take(10)}")
    }

    @Test
    fun `monsters come back after the OSRS respawn time, not after one default`() {
        // Audit 30-12: 1,400 rows still had the generator's default of 60 ticks. OSRS Wiki infobox "respawn" per monster id.
        val defs = BulkNpcCombatDefs.load(definitions, TABLE).defs
        val osrs = mapOf(5363 to 30, 1591 to 30, 2783 to 50, 1624 to 15, 1608 to 15, 3068 to 15, 6238 to 25, 6255 to 25, 95 to 90, 1460 to 50,
            2881 to 150, 2882 to 150, 2883 to 150)
        for ((id, ticks) in osrs) assertEquals(ticks, defs.getValue(id).respawnDelay, "respawn of npc $id")
        // Slayer xp and the ranged max hit of the wiki rows that were empty or old.
        assertEquals(150.5, defs.getValue(1117).slayerXp); assertEquals(102.0, defs.getValue(5409).slayerXp)
        // OSRS's Frost dragon is another monster (Sailing); the 667 one keeps its own time.
        assertEquals(60, defs.getValue(51).respawnDelay)
    }

    @Test
    fun `Ape Atoll monkey guards and the other OSRS-aggressive npcs hunt players`() {
        // SPELER-20261219-11: Monkey Guard 167 (Darkan combatdefs monkey_guard_(167) AGGRESSIVE radius 4, Void ape_atoll.npcs.toml
        // hunt_mode cowardly); Phrin/Asyn Shadow and Desert Lizard are aggressive in osrsreboxed-db monsters-complete.json.
        val defs = BulkNpcCombatDefs.load(definitions, TABLE).defs
        for (id in listOf(1455, 1456, 1457, 1458, 1459, 1460, 1243, 1247, 2804, 2805, 2806)) {
            assertTrue(defs.getValue(id).aggressiveRadius > 0, "npc $id must be aggressive")
        }
    }

    @Test
    fun `sourced rows reproduce the donor max hit through this codebase's melee formula`() {
        // Fire giant (110): OSRS/2007 stats hp 111, str 65, max hit 11; Matrix anims 4652/4651/4653.
        val def = BulkNpcCombatDefs.load(definitions, TABLE).defs.getValue(110)
        assertEquals(111, def.lifepoints)
        assertEquals(65, def.stats[NpcSkills.STRENGTH])
        assertEquals(4652, def.attackAnimation)
        assertEquals(4651, def.blockAnimation)
        assertEquals(listOf(4653), def.deathAnimation)
        assertEquals(StyleType.SLASH, def.attackStyleType)
        assertTrue(NpcSpecies.FIERY in def.species)
        assertTrue(def.aggressiveRadius > 0, "OSRS marks the Fire giant aggressive")

        val strength = def.stats[NpcSkills.STRENGTH].toDouble()
        val bonus = def.bonuses[NPC_STRENGTH_BONUS_INDEX]
        val maxHit = Math.floor(0.5 + (strength + 9) * (bonus + 64.0) / 640.0).toInt()
        assertEquals(11, maxHit, "strength bonus must be solved so the formula yields the sourced max hit")
    }

    @Test
    fun `hand-written definitions are not in the table`() {
        // Kree'arra, Barrows brothers and the Ardougne roster have set_combat_def blocks; the generator
        // must leave them to those blocks so a fallback can never shadow curated data.
        val defs = BulkNpcCombatDefs.load(definitions, TABLE).defs
        listOf(6222, 6260, 50, 2030, 187).forEach { id ->
            assertTrue(id !in defs, "npc $id has a hand-written combat def and must not appear in the bulk table")
        }
    }

    @Test
    fun `animation ids absent from the cache are dropped, not passed through`() {
        val rows = listOf(row(id = 110, attackAnim = 999_999, blockAnim = -1, deathAnim = 4653))
        val result = BulkNpcCombatDefs.build(rows, definitions)
        val def = result.defs.getValue(110)
        assertEquals(-1, def.attackAnimation)
        assertEquals(listOf(4653), def.deathAnimation)
        assertEquals(1, result.droppedAnimations)
    }

    @Test
    fun `rows for npc ids missing from the cache are skipped`() {
        val result = BulkNpcCombatDefs.build(listOf(row(id = 999_999)), definitions)
        assertTrue(result.defs.isEmpty())
        assertEquals(1, result.skippedUnknownNpc)
    }

    @Test
    fun `a lifepoints value that is not real HP times ten is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            BulkNpcCombatDefs.build(listOf(row(id = 110, lifepoints = 111)), definitions)
        }
    }

    @Test
    fun `magic style npcs without a spell use their magic level for the melee-strategy attack roll`() {
        val def = BulkNpcCombatDefs.build(listOf(row(id = 110, style = "MAGIC", attack = 1, magic = 90)), definitions).defs.getValue(110)
        assertEquals(90, def.stats[NpcSkills.ATTACK])
        assertEquals(90, def.stats[NpcSkills.MAGIC])
    }

    private fun row(
        id: Int,
        lifepoints: Int = 100,
        attack: Int = 10,
        magic: Int = 1,
        style: String = "CRUSH",
        attackAnim: Int = -1,
        blockAnim: Int = -1,
        deathAnim: Int = -1,
    ) = BulkNpcCombatDefs.Row(
        id = id,
        name = "test",
        lifepoints = lifepoints,
        attack = attack,
        strength = 10,
        defence = 10,
        magic = magic,
        ranged = 1,
        style = style,
        attackAnim = attackAnim,
        blockAnim = blockAnim,
        deathAnim = deathAnim,
        source = "test",
    )

    /**
     * 2026-10-08: tools\npc-combat-defs\fill-anims-2009scape.js filled the -1 animations of 814 rows from 2009scape and
     * same-body npcs ("anim_source"). Every such animation must animate the npc's own rev-667 skeleton (its BAS idle
     * animation's frame base) - a donor id reused for another npc would play on the wrong body.
     */
    @Test
    fun `filled animations animate the npc's own skeleton`() {
        val rows = com.google.gson.JsonParser().parse(TABLE.readText()).asJsonArray.map { it.asJsonObject }
            .filter { it.has("anim_source") }
        assertTrue(rows.size > 800, "filled rows: ${rows.size}")
        val wrong =
            rows.flatMap { r ->
                val id = r["id"].asInt
                listOf("attack_anim", "block_anim", "death_anim").map { it to r[it].asInt }
                    // NPC-ZONDER-ANIMATIE-1312: a Mort'ton Shadow fights as its Shade (MortonShadows), so its sequences fit the shade.
                    .filter { (_, anim) ->
                        val shown = gg.rsmod.plugins.content.npcs.definitions.undeads.MortonShadows.SHADE_OF[id] ?: id
                        anim >= 0 && !AnimSkeletons.fits(definitions, store, shown, anim)
                    }
                    .map { (field, anim) -> "$id ${r["name"].asString} $field $anim" }
            }
        assertTrue(wrong.isEmpty(), "${wrong.size} filled animations on another skeleton: $wrong")
    }

    @Test
    fun `night run 26-12 - live monsters that vanished now die on their own skeleton, also with the newest sequences`() {
        val defs = BulkNpcCombatDefs.load(definitions, TABLE).defs
        // Ice trolls, corpse archers and mages, Vyrewatch, bandits, dungeon rats, mithril dragon (Void / the same creature).
        val ids = listOf(88, 195, 678, 1477, 1936, 1942, 3202, 4920, 5363, 5473, 5476, 5521, 5528, 7459, 7492, 7693, 7914, 7916, 7921, 7923, 8387, 9612, 9622, 13246, 13456)
        ids.forEach { id ->
            val def = defs.getValue(id)
            assertTrue(def.deathAnimation.any { it > 0 } && def.attackAnimation > 0, "npc $id")
            (def.deathAnimation + def.attackAnimation + def.blockAnimation).filter { it > 0 }.forEach {
                assertTrue(AnimSkeletons.fits(definitions, store, id, it), "npc $id anim $it is another skeleton")
            }
        }
        val imported = BulkNpcCombatDefs.load(definitions, TABLE.resolveSibling("osrs-combat-defs.json"))
        assertEquals(0, imported.droppedAnimations, "sequence ids have gaps, so ids above getCount() exist")
        listOf(15621, 15894, 15946, 15947, 15948, 15949).forEach { assertTrue(imported.defs.getValue(it).deathAnimation.any { a -> a > 0 }, "npc $it") }
    }

    /** 31-12: the twelve Crocodiles at the Ruins of Ullek had an Attack option but no stats, animations or drops at all. */
    @Test
    fun `the imported crocodile fights with the stats of its wiki page and its own animations`() {
        val def = BulkNpcCombatDefs.load(definitions, TABLE.resolveSibling("osrs-combat-defs.json")).defs.getValue(15199)
        assertEquals(62, def.lifepoints)
        assertEquals(listOf(53, 54, 54, 1, 1), listOf(0, 1, 2, 3, 4).map { def.stats[it] })
        assertEquals(40, def.respawnDelay)
        (def.deathAnimation + def.attackAnimation + def.blockAnimation).forEach {
            assertTrue(it > 0 && AnimSkeletons.fits(definitions, store, 15199, it), "anim $it")
        }
    }

    /** OSRS Wiki infobox "poisonresistance = 100". */
    @Test
    fun `waterfiends, kurasks, desert bandits and mithril dragons cannot be poisoned`() {
        val defs = BulkNpcCombatDefs.load(definitions, TABLE).defs
        listOf(5361, 1608, 1609, 1926, 1931, 5363, 1247, 347, 753, 1018, 1403).forEach { assertTrue(defs.getValue(it).poisonImmunity, "npc $it") }
    }

    /**
     * SPELER-20261229-4 (owner: "ice fiends heeft rare attack animatie"): rows of the 2012 list named sequences above the 667 range (15000+). They
     * were dropped until our OSRS imports filled those numbers with animations of other monsters: 65 monsters (all of the God Wars Dungeon, the
     * TzHaar) were torn apart when they were hit or died. tools/cache667/animfit.py lists every monster and animation that do not belong together.
     */
    @Test
    fun `no monster plays an imported animation of another skeleton`() {
        val wrong =
            BulkNpcCombatDefs.load(definitions, TABLE).defs.flatMap { (id, def) ->
                (def.deathAnimation + def.attackAnimation + def.blockAnimation).filter { it >= 15000 }
                    .map { gg.rsmod.game.model.LookAnims.of(id, it) }
                    .filter { !AnimSkeletons.fits(definitions, store, id, it) }.map { "$id $it" }
            }
        assertEquals(emptyList(), wrong)
    }

    companion object {
        private val TABLE = Paths.get("..", "..", "data", "cfg", "npcs", "combat-defs.json").toFile()

        private val definitions = DefinitionSet()

        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            definitions.loadAll(store)
            assertNotEquals(0, definitions.getCount(NpcDef::class.java))
            assertNotEquals(0, definitions.getCount(AnimDef::class.java))
            assertTrue(TABLE.exists(), "missing ${TABLE.absolutePath}")
        }
    }
}
