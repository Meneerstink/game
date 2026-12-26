package gg.rsmod.plugins.content.items

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import java.io.File
import java.nio.file.Paths
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Equip requirements come from `items.yml` `skill_reqs` (ItemMetadataService); the 667 cache carries the client's wield requirements
 * as param pairs 749/750 .. 759/760 (skill id, level). The 2026-09-14 regression audit found native 667 equipment without the cache
 * requirement (1,423, e.g. Dragon platebody 60 Defence), with skill and level swapped (126, e.g. Third-age range top) and 29 value
 * conflicts. The conflicts were decided per OSRS Wiki item page (decision (d)): Mystic robes "require 40 Magic and 20 Defence",
 * pickaxes/axes need only Attack to wield ("41 Mining to use, and 40 Attack to equip"), Spiny helmet "5 Defence", lit bug lantern
 * "33 Slayer to wield" - all equal to the cache - while the Dagon'hai robes ("70 Magic and 40 Defence") and the Abyssal tentacle
 * ("75 Attack") differ from the 2011 cache and keep the OSRS values below, as does the param-less Dragon defender ("60 Defence").
 * OSRS item params 434-437 are not used: on 667 items they are production levels (Fire battlestaff 12 = 62 Crafting).
 */
class ItemSkillRequirementsCacheAuditTests {
    private val osrsOverrides: Map<Int, Map<Int, Int>> =
        mapOf(
            // N479, owner: same rules as all Void. RS Wiki /w/Void_knight_equipment includes Defence 42.
            Items.VOID_KNIGHT_DEFLECTOR_19712 to (0..6).associateWith { if (it == 5) 22 else 42 },
            14497 to mapOf(1 to 40, 6 to 70), 14499 to mapOf(1 to 40, 6 to 70), 14501 to mapOf(1 to 40, 6 to 70),
            14732 to mapOf(1 to 40, 6 to 70), 14733 to mapOf(1 to 40, 6 to 70), 14734 to mapOf(1 to 40, 6 to 70),
            Items.ABYSSAL_TENTACLE to mapOf(0 to 75),
            Items.DRAGON_DEFENDER to mapOf(1 to 60),
            // GODBOWS-LATER (owner 26-12): the god bows shoot like the Bow of Faerdhinen with its crystal set and need 80 Ranged.
            19143 to mapOf(4 to 80), 19146 to mapOf(4 to 80), 19149 to mapOf(4 to 80),
            // OSRS-audit 2026-09-17b: Initiate sallet/hauberk/cuisse (Recruitment Drive reward). The 2011 cache only
            // encodes 20 Defence for these 3 ids; OSRS Wiki "Initiate sallet"/"hauberk"/"cuisse" (fetched 2026-09-17b)
            // all state "requires 20 Defence, 10 Prayer... to equip". The sibling Proselyte armour set (same "Temple
            // Knight" lineage, ids 9672/9674/9676/9678) already has BOTH skills baked into this same cache
            // (`skill_reqs: [{'skill': 1, 'level': 30}, {'skill': 5, 'level': 20}]`), which is strong corroborating
            // evidence the missing Prayer requirement on Initiate is a genuine omission, not a deliberate 667 design
            // difference - kept as a sourced override (like Dagon'hai/Abyssal tentacle above) rather than guessed.
            Items.INITIATE_SALLET to mapOf(1 to 20, 5 to 10),
            Items.INITIATE_HAUBERK to mapOf(1 to 20, 5 to 10),
            Items.INITIATE_CUISSE to mapOf(1 to 20, 5 to 10),
        ) + wikiOverrides2312

    /**
     * 2026-12-23: the 2011 cache value differs from today's OSRS. Every value below is stated on the OSRS Wiki page of the item and,
     * except for the warhammers (Strength since the later rework), Rune gloves (OSRS cache) and White weapons, equal in osrsreboxed.
     */
    private val wikiOverrides2312: Map<Int, Map<Int, Int>>
        get() =
            // "requires 40 Strength to wield and has no Attack requirement"
            mapOf(1339 to 5, 1341 to 10, 1343 to 20, 1345 to 30, 1347 to 40).mapValues { mapOf(2 to it.value) } +
                mapOf(6613 to mapOf(2 to 10, 5 to 10), 6599 to mapOf(0 to 10, 2 to 5)) +
                // "The gloves require level 34 Defence to equip"
                mapOf(7460 to mapOf(1 to 34)) +
                // Penance hats "45 Defence", Penance skirt "level 60 Ranged and level 40 Defence"
                (10547..10550).associateWith { mapOf(1 to 45) } + mapOf(10555 to mapOf(4 to 60, 1 to 40)) +
                mapOf(13095 to mapOf(0 to 10), 13097 to mapOf(0 to 30), 13099 to mapOf(0 to 40)) +
                mapOf(13734 to mapOf(1 to 45, 5 to 55)) +
                // Zuriel's robes and Morrigan's leather: "requiring 78 Defence to wear"
                listOf(13858, 13861, 13864, 13870, 13873, 13876).associateWith { mapOf(1 to 78) } +
                // Torva: "requiring 80 Defence to wear", the Hitpoints requirement was removed
                listOf(20135, 20137, 20138, 20139, 20141, 20142, 20143, 20145, 20146).associateWith { mapOf(1 to 80) }

    private val library = CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toFile().toString())

    @AfterTest
    fun close() {
        library.close()
    }

    private fun ymlBlocks(): Map<Int, String> {
        val yml = File("../../data/cfg/items.yml").readText()
        val starts = Regex("(?m)^- id: (\\d+)$").findAll(yml).map { it.groupValues[1].toInt() to it.range.first }.toList()
        return starts.indices.associate { i -> starts[i].first to yml.substring(starts[i].second, if (i + 1 < starts.size) starts[i + 1].second else yml.length) }
    }

    private fun ymlRequirements(block: String): Map<Int, Int> =
        Regex("'skill': (\\d+), 'level': (\\d+)").findAll(block).associate { it.groupValues[1].toInt() to it.groupValues[2].toInt() }

    /** The cache wield requirements, or null when a pair is malformed (skill outside 0-24 or level outside 1-120). */
    private fun cacheRequirements(def: ItemDef): Map<Int, Int>? {
        val out = LinkedHashMap<Int, Int>()
        for (k in 749..759 step 2) {
            val skill = def.params[k]
            val level = def.params[k + 1]
            if (skill == null && level == null) continue
            if (skill !is Int || level !is Int || skill !in 0..24 || level !in 1..120) return null
            out[skill] = level
        }
        return out
    }

    @Test
    fun `every native equipment item requires exactly its cache wield requirements or its sourced OSRS override`() {
        val definitions = DefinitionSet()
        definitions.load(library, ItemDef::class.java)
        val imported = Regex("(?m)^  - local_item_id: (\\d+)").findAll(File("C:/RSPS/OSRS_IMPORT_MASTER.yml").readText()).map { it.groupValues[1].toInt() }.toSet()
        val blocks = ymlBlocks()
        @Suppress("UNCHECKED_CAST")
        val items = definitions.getAll(ItemDef::class.java) as Map<Int, ItemDef>
        var withRequirements = 0
        val offenders = mutableListOf<String>()
        items.values.sortedBy { it.id }.forEach { def ->
            if (def.noted || def.id >= 22753 || def.id in imported) return@forEach
            val block = blocks[def.id]?.takeIf { it.contains("    equip_slot:") } ?: return@forEach
            val yml = ymlRequirements(block)
            val expected = osrsOverrides[def.id] ?: cacheRequirements(def)?.takeIf { it.isNotEmpty() } ?: return@forEach
            withRequirements++
            if (yml != expected) offenders += "${def.id} ${def.name}: yml=$yml expected=$expected"
        }
        assertTrue(withRequirements > 2500, "native equipment with requirements: $withRequirements")
        assertTrue(offenders.isEmpty(), "${offenders.size} items differ, first: ${offenders.take(15)}")
    }

    @Test
    fun `imported OSRS equipment requires its OSRS levels`() {
        val blocks = ymlBlocks()
        mapOf(
            "Pegasian boots" to (22913 to mapOf(4 to 75, 1 to 75)),
            "Elidinis' ward (f)" to (22935 to mapOf(6 to 80, 1 to 80, 5 to 80)),
            "Black d'hide shield" to (26031 to mapOf(4 to 70, 1 to 40)),
            "Zamorak d'hide body" to (25063 to mapOf(4 to 70, 1 to 40)),
            "Samurai shirt" to (23592 to mapOf(1 to 35)),
            "Hood of darkness" to (23510 to mapOf(6 to 40, 1 to 20)),
            "Occult necklace (or)" to (22330 to mapOf(6 to 70)),
            "Rune heraldic helm" to (8464 to mapOf(1 to 40)),
            "Iban's staff" to (1409 to mapOf(0 to 50, 6 to 50)),
            "Keris" to (10581 to mapOf(0 to 50)),
        ).forEach { (name, item) -> assertEquals(item.second, ymlRequirements(blocks.getValue(item.first)), name) }
    }

    @Test
    fun `the OSRS overrides are present in items yml`() {
        val blocks = ymlBlocks()
        osrsOverrides.forEach { (id, reqs) -> assertEquals(reqs, ymlRequirements(blocks.getValue(id)), "item $id") }
    }
}
