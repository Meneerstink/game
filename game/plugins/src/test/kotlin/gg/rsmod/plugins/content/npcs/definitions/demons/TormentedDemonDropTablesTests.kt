package gg.rsmod.plugins.content.npcs.definitions.demons

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTable
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.VoidDropTables
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import java.security.SecureRandom
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Owner 2026-12-22: all 21 tormented demon ids drop the OSRS table. */
class TormentedDemonDropTablesTests {
    /** OSRS Wiki, Tormented Demon (dropsline 2026-12-16): the chance of each row once neither unique was rolled. */
    @Test
    fun `the main table has the wiki chances and amounts`() {
        val main = HashMap<Int, Double>()
        voidExpectation("tormented_demon_synapse", null, 1 / (0.998 * 0.998), main)
        listOf(23028, 23741).forEach { main.remove(it) } // the two uniques, tested below
        val wiki =
            mapOf(
                1127 to 51 / 4.0, 1215 to 51 / 3.0, 1392 to 51 / 3.0, 1201 to 51 / 2.0, 562 to 51 / 4.0, 892 to 51 / 4.0, 566 to 51 / 2.0,
                391 to 51 / 4.0, 2434 to 51.0, 141 to 51.0, 73 to 255 / 29.0, 70 to 255.0, 26163 to 51 / 2.0, 570 to 51 / 2.0, 11237 to 51.0,
                213 to 40.8, 217 to 51.0, 215 to 51.0, 2485 to 68.0, 211 to 81.6, 207 to 102.0, 3051 to 102.0, 219 to 136.0,
                5295 to 425.0, 5300 to 455.4, 5304 to 579.5, 5321 to 607.1, 5313 to 637.5, 5314 to 708.3, 5315 to 708.3, 5288 to 910.7,
                5316 to 1159.1, 5289 to 1275.0, 5317 to 1593.7,
            )
        assertEquals(wiki.keys, main.keys)
        wiki.forEach { (item, oneIn) -> assertTrue(abs(1 / main.getValue(item) - oneIn) < 0.1, "item $item 1/${1 / main.getValue(item)}, wiki 1/$oneIn") }
        val amounts = DOC.tables.values.flatMap { it.drops }.filter { it.table == null && it.max > 1 }.associate { it.item to (it.min to it.max) }
        assertEquals(
            mapOf(562 to (25 to 100), 892 to (65 to 125), 566 to (50 to 75), 391 to (1 to 2), 141 to (2 to 2), 26163 to (2 to 3), 570 to (5 to 7), 11237 to (30 to 40), 5321 to (15 to 15)),
            amounts,
        )
        assertEquals(TormentedDemonDrops.NPC_IDS.map { it.toString() }.toSet(), DOC.npcs.keys)
    }

    @Test
    fun `every item exists in the 667 cache as the same unnoted or noted item`() {
        val wrong =
            DOC.tables.values.flatMap { it.drops }.filter { it.table == null }.mapNotNull { d ->
                val def = DEFINITIONS.getNullable(ItemDef::class.java, d.item) ?: return@mapNotNull "${d.key} ${d.item} absent from the 667 cache"
                val noted = d.key!!.endsWith("_noted")
                if (def.noted != noted) return@mapNotNull "${d.key} ${d.item} noted=${def.noted}"
                val name = if (def.noted) DEFINITIONS.get(ItemDef::class.java, def.noteLinkId).name else def.name
                val key = d.key!!.removeSuffix("_noted").replace(Regex("[^a-z0-9]"), "")
                val words = name.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() && !it.all(Char::isDigit) }
                val ok = words.all { w -> var i = 0; for (c in key) if (i < w.length && w[i] == c) i++; i == w.length }
                if (ok) null else "${d.key} -> '$name'"
            }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    private fun voidExpectation(name: String, rollOverride: Int?, weight: Double, out: MutableMap<Int, Double>) {
        val table = DOC.tables.getValue(name)
        table.drops.forEach { d ->
            val w = if (table.type == "all") weight else weight * d.chance / (rollOverride ?: table.roll)
            val ref = d.table
            if (ref != null) voidExpectation(ref, d.roll, w, out) else out.merge(d.item, w, Double::plus)
        }
    }

    private fun builtExpectation(builder: DropTableBuilder.() -> Unit): Map<Int, Double> {
        val out = HashMap<Int, Double>()
        fun walk(table: DropTable, weight: Double) {
            val total = table.entries.last().index.toDouble()
            var previous = 0
            table.entries.forEach { e ->
                val w = weight * (e.index - previous) / total
                previous = e.index
                when (val drop = e.drop) {
                    is DropEntry.ItemDrop -> out.merge(drop.item.id, w, Double::plus)
                    is DropEntry.ItemRangeDrop -> out.merge(drop.item.id, w, Double::plus)
                    is DropEntry.TableDrop -> walk(drop.table, w)
                    is DropEntry.MultiDrop -> drop.items.forEach { out.merge(it.id, w, Double::plus) }
                    DropEntry.NothingDrop -> {}
                }
            }
        }
        DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(builder).build().forEach { table ->
            if (table.name == "guaranteed") {
                table.entries.forEach { (it.drop as? DropEntry.ItemDrop)?.let { d -> out.merge(d.item.id, 1.0, Double::plus) } }
            } else {
                walk(table, 1.0)
            }
        }
        return out
    }

    @Test
    fun `every demon id reproduces the table and is registered`() {
        TormentedDemonDrops.tables(DOC).forEach { (npc, builder) ->
            val expected = HashMap<Int, Double>()
            voidExpectation(DOC.npcs.getValue(npc.toString()), null, 1.0, expected)
            val built = builtExpectation(builder)
            assertEquals(expected.keys, built.keys, "npc $npc item set")
            expected.forEach { (item, p) -> assertTrue(abs(p - built.getValue(item)) < 1e-12, "npc $npc item $item expected $p got ${built[item]}") }
        }
        val demon = builtExpectation(TormentedDemonDrops.tables(DOC).getValue(8349))
        assertEquals(1.0, demon.getValue(22312), "OSRS Infernal ashes (110 xp) always")
        assertTrue(abs(demon.getValue(23028) - 1.0 / 500) < 1e-12, "Tormented synapse 1/500")
        assertTrue(abs(demon.getValue(23741) - 499.0 / 250_000) < 1e-12, "Burning claw 499/250,000")
        assertTrue(14484 !in demon, "no Dragon claws (667 table)")
        TormentedDemonDrops.register(DOC)
        TormentedDemonDrops.NPC_IDS.forEach { assertTrue(DropTableFactory.hasTable(it), "npc $it registered") }
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/demons/tormented_demon.plugin.kts").readText()
        assertTrue(!plugin.contains("DRACONIC_VISAGE") && !plugin.contains("BIG_BONES"), "invented table removed")
    }

    @Test
    fun `print tormented demon animation lengths`() {
        // Evidence for the change/death animation conflict (Void: change 10917, death 10924; Novite 667: death 10917).
        listOf(10917, 10918, 10919, 10922, 10923, 10924).forEach { id ->
            println("TD_ANIM $id cycleLength=${DEFINITIONS.getNullable(AnimDef::class.java, id)?.cycleLength ?: "absent"}")
        }
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()
        private lateinit var LIBRARY: CacheLibrary
        private lateinit var DOC: VoidDropTables.Document

        @BeforeClass
        @JvmStatic
        fun load() {
            LIBRARY = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            DEFINITIONS.loadAll(LIBRARY)
            DOC = VoidDropTables.load(Paths.get("..", "..", "data", "cfg", "npcs", "tormented-demon-drops.json").toFile())
        }

        @AfterClass
        @JvmStatic
        fun close() {
            LIBRARY.close()
        }
    }
}
