package gg.rsmod.game.tools.importer

import org.junit.BeforeClass
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * OSRS-IMPORT owner requirement 2026-09-14: every imported item carries exactly the OSRS equipment stats of the pinned
 * build-240 definition (attack/defence 0-9, melee strength 10, prayer 11, ranged strength 189 else 12, magic damage 299
 * in tenths of a percent, weapon speed 14), and every other `items.yml` item that is an OSRS item carries the OSRS ranged
 * strength and magic damage. Failures name each offending item and field.
 */
class OsrsEquipmentStatsAuditTests {
    @Test
    fun `every imported item matches the OSRS cache params on every stat`() {
        val mismatches =
            OsrsEquipmentStatsAudit.auditImported(YML, SOURCE, MAPPING).filterNot { m ->
                // Nameless OSRS stack-count variants are cache-only definitions without an items.yml entry, and so are display-only
                // objects that cannot be worn (nachtsuite 10-12: 25774 'Vampyre' = OSRS 24708, a Slayer Rewards icon, ICON_IMPORTS):
                // with no wear slot there are no equipment stats to compare.
                (m.field == "entry" && SOURCE.getValue(m.upstreamId).let { it.name == "null" || it.wearPos1 == -1 }) ||
                    m.localId in IMPORTED_EXCEPTIONS.keys && m.field == "equipment" ||
                    m.localId in CORRUPTED_WEAPONS || m.isWikiValue()
            }
        assertTrue(mismatches.isEmpty(), "imported items differ from OSRS:\n" + mismatches.joinToString("\n"))
    }

    @Test
    fun `OSRS items keep the OSRS ranged strength and magic damage`() {
        val ambiguous = mutableListOf<String>()
        val offenders =
            OsrsEquipmentStatsAudit.auditByName(YML, SOURCE, MAPPING.keys, ambiguous)
                .flatMap { it.diffs }
                .filter { it.field in OsrsEquipmentStatsAudit.RANGED_MAGIC_FIELDS && it.localId !in OsrsEquipmentStatsAudit.RANGED_MAGIC_EXCLUDED && !it.isWikiValue() }
        assertTrue(offenders.isEmpty(), "ranged strength / magic damage differ from OSRS:\n" + offenders.joinToString("\n"))
    }

    @Test
    fun `OSRS items keep every OSRS stat except the recorded 667 exclusions`() {
        val ambiguous = mutableListOf<String>()
        val offenders =
            OsrsEquipmentStatsAudit.auditByName(YML, SOURCE, MAPPING.keys, ambiguous)
                .flatMap { it.diffs }
                .filter { it.localId !in OsrsEquipmentStatsAudit.ALL_FIELDS_EXCLUDED && it.osrs != null && !it.isWikiValue() }
        assertTrue(offenders.isEmpty(), "stats differ from OSRS (owner decision (d)):\n" + offenders.joinToString("\n"))
        // Owner decisions (f)/(g): salamanders and 667 thrown javelins stay excluded.
        assertTrue((10146..10149).all { it in OsrsEquipmentStatsAudit.ALL_FIELDS_EXCLUDED } && (825..830).all { it in OsrsEquipmentStatsAudit.ALL_FIELDS_EXCLUDED })
    }

    @Test
    fun `magic damage keeps OSRS tenth-of-a-percent precision`() {
        val byId = YML.associateBy { it.path("id").asInt() }
        // Occult necklace 5 %, Seers ring (i) 0.5 %, Ahrim's staff 5 % (build 240 params 50 / 5 / 50).
        assertEquals(5.0, byId.getValue(22328).path("equipment").path("magic_damage").asDouble())
        assertEquals(5.0, byId.getValue(4710).path("equipment").path("magic_damage").asDouble())
        assertEquals("0.5", OsrsEquipmentStatsAudit.format("magic_damage", 5))
    }

    @Test
    fun `N521 same-id robe tops and quest hat match the source instead of their namesakes`() {
        val ids = setOf(540, 544, 546, 740)
        val matches = OsrsEquipmentStatsAudit.auditByName(YML, SOURCE, MAPPING.keys, mutableListOf()).filter { it.localId in ids }
        assertEquals(ids, matches.map { it.localId }.toSet())
        matches.forEach { m ->
            assertEquals(m.localId, m.upstreamId)
            assertTrue(m.diffs.isEmpty(), m.toString())
        }
        val byId = YML.associateBy { it.path("id").asInt() }
        for ((id, slot, prayer) in listOf(Triple(538, 7, 4), Triple(540, 4, 4), Triple(542, 7, 5), Triple(544, 4, 6), Triple(546, 4, 5), Triple(548, 7, 4))) {
            assertEquals(slot, SOURCE.getValue(id).wearPos1)
            assertEquals(slot, byId.getValue(id).path("equipment").path("equip_slot").asInt())
            assertEquals(prayer, byId.getValue(id).path("equipment").path("prayer").asInt())
        }
    }

    @Test
    fun `N521 retired tools retain a source slot without being wearable`() {
        for (id in (466..478 step 2) + (492..506 step 2)) {
            assertEquals(3, SOURCE.getValue(id).wearPos1)
            assertTrue(!OsrsEquipmentStatsAudit.osrsWearable(SOURCE.getValue(id)), "retired tool $id")
        }
    }

    companion object {
        /** OSRS Wiki "Toxic blowpipe": the blowpipe "cannot be wielded if it is uncharged". */
        private val IMPORTED_EXCEPTIONS =
            mapOf(
                22624 to "Toxic blowpipe (empty)",
                // N490 (owner plan 2026-10-31 17:3x): the OSRS shield-book is only read here (Read / Destroy), never worn.
                24624 to "Ruinous powers",
            )

        /**
         * DMM2 corrupted weapons (Voidwaker, dragon claws, Armadyl godsword, twisted bow, Scythe charged/uncharged, dark bow): items.yml
         * carries the lower OSRS Wiki values from docs/dmm2-research (item pages read 2026-11-16), the cache params differ from those.
         */
        private val CORRUPTED_WEAPONS = setOf(24958, 24960, 24962, 24964, 24966, 24967, 24976)

        /**
         * OSRS changed these after the pinned build (or the build holds only one of two states): the value of the OSRS Wiki infobox,
         * read again on 2026-12-28. Only exactly this value passes.
         */
        private val WIKI: Map<Pair<Int, String>, Int> =
            mapOf(
                (3194 to "defence_slash") to 1, (3194 to "defence_crush") to 2, // Steel halberd
                (6760 to "attack_speed") to 6, (6762 to "attack_speed") to 6, (6764 to "attack_speed") to 6, // the three mjolnirs
                (7439 to "melee_strength") to 26, // Spatula
                (7539 to "defence_stab") to 5, (7539 to "defence_slash") to 4, // Crab helmet
                (8856 to "defence_ranged") to 7, // Defensive shield
                (9341 to "ranged_strength") to 122, // Dragon bolts
                (10858 to "attack_speed") to 6, // Shadow sword
                (23916 to "defence_slash") to 1, (23918 to "defence_slash") to 1, // Viggora's chainmace
                (23919 to "defence_slash") to 0, (23921 to "defence_slash") to 0, // Ursine chainmace
                // The autocast sceptres (a): the OSRS dps calculator (GearDpsCalcBonusTests).
                (23925 to "attack_speed") to 5, (23926 to "attack_speed") to 5, (23930 to "attack_speed") to 5, (23931 to "attack_speed") to 5,
                // Keris partisan of amascut: the numbers inside the Tombs; KerisOfAmascut takes the difference off elsewhere.
                (24653 to "attack_stab") to 108, (24653 to "melee_strength") to 67,
                (24951 to "defence_magic") to -2, // Deadman's legs
                (24956 to "attack_speed") to 4, // Starter staff
                (25710 to "attack_speed") to 5, // Western banner 2
            ) +
                // The numbered crystal bow (4212, 4214-4223): the build has 0. 70 when full, 2 less for every tenth (night run 2026-12-30).
                mapOf((4212 to "ranged_strength") to 70) + (0..9).associate { (4214 + it to "ranged_strength") to 70 - 2 * it }

        private fun OsrsEquipmentStatsAudit.Mismatch.isWikiValue(): Boolean = local != null && WIKI[localId to field] == local

        private lateinit var YML: List<com.fasterxml.jackson.databind.JsonNode>
        private lateinit var SOURCE: Map<Int, ModernItemDef>
        private lateinit var MAPPING: Map<Int, Int>

        @BeforeClass
        @JvmStatic
        fun load() {
            YML = OsrsEquipmentStatsAudit.loadYml(File("../data/cfg/items.yml"))
            val pinned = OsrsEquipmentStatsAudit.loadSource()
            val imported = OsrsEquipmentStatsAudit.importedMapping()
            // Items newer than the pinned build (e.g. 34625 Imbued ancient max cape) are audited against the newer OpenRS2 cache when
            // this machine has it; without it only those items are left out, never the whole audit.
            val newer = File(gg.rsmod.game.RspsPaths.root("import-source/openrs2-2762/source/cache"))
            val missing = imported.values.filter { it !in pinned }.toSet()
            val extra =
                if (missing.isEmpty() || !File(newer, "main_file_cache.idx2").isFile) emptyMap()
                else OsrsEquipmentStatsAudit.loadSource(cache = newer).filterKeys { it in missing }
            println("imported items newer than the pin: $missing, audited from the newer cache: ${extra.keys}")
            SOURCE = pinned + extra
            MAPPING = imported.filterValues { it in SOURCE }
        }
    }
}
