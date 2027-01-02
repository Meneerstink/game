package gg.rsmod.plugins.content.npcs.bulk

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.TableBuilder
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.MegaRare
import java.io.File
import java.io.FileReader

/**
 * Bulk, data-sourced npc drop tables (`data/cfg/npcs/drop-tables.json`), the loot counterpart of
 * [BulkNpcCombatDefs]. Generated offline by `C:\RSPS\tools\npc-combat-defs\generate-drops.js`
 * from the osrsbox (2007-era) monster drop lists; every item was matched to the 667 cache by id
 * and name before it was written, and every npc by name and combat level. See that script's
 * header for the provenance and exclusion rules.
 *
 * Tables are expressed in slots out of [TOTAL] for one roll of the main table, plus independent
 * tertiary rolls and a guaranteed list, which maps directly onto [DropTableBuilder]. They are
 * only registered for npc ids that have no hand-written drop table, so curated tables win.
 */
object BulkNpcDropTables {
    const val DEFAULT_PATH = "./data/cfg/npcs/drop-tables.json"

    /** The imported OSRS monsters (tools/npc-combat-defs/osrs-wiki-npcs.py): OSRS Wiki drops, same row format. */
    const val OSRS_PATH = "./data/cfg/npcs/osrs-drop-tables.json"
    const val TOTAL = 100_000

    /** The npcs whose drop table comes from these files (no hand-written one). */
    val registered: MutableSet<Int> = HashSet()

    /**
     * DROPS-OSRS-DIFF-REST2 (18-12): the main table rolls in 1/[MAIN_TOTAL] so the shared mega-rare table fits exactly.
     * osrsbox inlined the OSRS gem drop table per kill; its mega-rare lines (Rune spear 8/128, Shield left half 4/128, Dragon
     * spear 3/128 of 1/128 of the gem roll, ~1/233k-1/700k) were rounded up to 1 slot of 100 000 (1/100 000, 2-7x too common).
     * Every json slot is multiplied by [MAIN_SCALE]; the three spear lines of an inlined gem block become the shared
     * [MegaRare.megaRareTable] (OpenRune MegaRareDropTable, OSRS 8/4/3 of 128 + ring of wealth) at the OSRS gem-table access:
     * access = uncut sapphire x 128/32, mega-rare = access/128 = sapphire/32 of [TOTAL] = sapphire slots of [MAIN_TOTAL].
     */
    const val MAIN_SCALE = 32
    const val MAIN_TOTAL = TOTAL * MAIN_SCALE

    private const val UNCUT_SAPPHIRE = 1623

    /**
     * RAGBONE-BOTTEN-ZONDER-QUEST (owner 18-12 'Pas als de quest er is'): the 33 raw Rag and Bone Man bones (Goblin skull 7812 ...
     * Big frog leg 7908, every third id; the vinegar/polished forms in between are never drops). OSRS only drops them while
     * Rag and Bone Man I/II is in progress, and that quest does not exist here (QuestList only), so no bulk table drops them.
     * Remove this filter when the quest is built.
     */
    val RAG_AND_BONE_BONES: Set<Int> = (7812..7908 step 3).toSet()
    private val MEGA_RARE_LINES = setOf(1247, 2366, 1249) // rune spear, shield left half, dragon spear
    private val GEM_BLOCK_CORE = setOf(1623, 1621, 1619, 1617, 830, 987, 985) + MEGA_RARE_LINES
    private val GEM_BLOCK_OPTIONAL = setOf(1452, 1462) // chaos / nature talisman

    /** Index ranges of inlined OSRS gem drop tables in a json main list: a run that starts with an uncut sapphire and holds every core line once. */
    fun gemBlocks(main: List<Drop>): List<IntRange> {
        val blocks = ArrayList<IntRange>()
        var i = 0
        while (i < main.size) {
            if (main[i].item != UNCUT_SAPPHIRE) {
                i++
                continue
            }
            var j = i + 1
            while (j < main.size && main[j].item != UNCUT_SAPPHIRE && (main[j].item in GEM_BLOCK_CORE || main[j].item in GEM_BLOCK_OPTIONAL)) j++
            val ids = (i until j).map { main[it].item }
            if (ids.containsAll(GEM_BLOCK_CORE) && ids.size == ids.toSet().size) blocks += i until j
            i = j
        }
        return blocks
    }

    private sealed class MainLine {
        abstract var slots: Int

        class Obj(val id: Int, val range: IntRange, override var slots: Int) : MainLine()

        /** Lines the OSRS Wiki rolls more than once per hit ([Drop.rolls], Kurask herbs 3x, Dark beast rare herbs 2x): one nested table. */
        class Rolled(val lines: MutableList<Obj>, val rolls: Int) : MainLine() {
            override var slots: Int
                get() = lines.sumOf { it.slots }
                set(_) = error("a rolled block has no slots of its own")
        }

        class MegaRare(override var slots: Int) : MainLine()

        /** Chaos talisman underground (z >= [Gems.UNDERGROUND_Z]), nature talisman above: never both (OpenRune GemDropTable + UndergroundDropChecks). */
        class Talisman(override var slots: Int) : MainLine()
    }

    private const val CHAOS_TALISMAN = 1452
    private const val NATURE_TALISMAN = 1462

    class Drop(
        val item: Int = -1,
        val min: Int = 1,
        val max: Int = 1,
        val noted: Boolean = false,
        val slots: Int = 0,
        /** OSRS Wiki 'Rolls': neighbouring main lines with the same number above 1 are one table that is rolled this often when it is hit. */
        val rolls: Int = 1,
    )

    class Row(
        val id: Int = -1,
        val name: String = "",
        @SerializedName("osrs_id") val osrsId: Int = -1,
        val guaranteed: List<Drop> = emptyList(),
        val main: List<Drop> = emptyList(),
        val tertiary: List<Drop> = emptyList(),
    )

    data class Result(
        val tables: Map<Int, DropTableBuilder.() -> Unit>,
        val skippedUnknownNpc: Int,
        val droppedUnknownItem: Int,
        val droppedUnnotable: Int,
    )

    private fun TableBuilder.addLine(line: MainLine.Obj) {
        if (line.range.first == line.range.last) {
            obj(line.id, quantity = line.range.first, slots = line.slots)
        } else {
            obj(line.id, quantityRange = line.range, slots = line.slots)
        }
    }

    fun load(
        definitions: DefinitionSet,
        file: File = File(DEFAULT_PATH),
    ): Result {
        val rows: Array<Row> = FileReader(file).use { Gson().fromJson(it, Array<Row>::class.java) }
        return build(rows.asList(), definitions)
    }

    fun build(
        rows: List<Row>,
        definitions: DefinitionSet,
    ): Result {
        val notedIds = HashMap<Int, Int>()
        definitions.getAllKeys(ItemDef::class.java).forEach { id ->
            val def = definitions.getNullable(ItemDef::class.java, id) ?: return@forEach
            if (def.noted && def.noteLinkId > 0) {
                notedIds[def.noteLinkId] = id
            }
        }

        var skipped = 0
        var unknownItem = 0
        var unnotable = 0
        val tables = LinkedHashMap<Int, DropTableBuilder.() -> Unit>()

        fun resolve(drop: Drop): Pair<Int, IntRange>? {
            if (drop.item in RAG_AND_BONE_BONES) return null
            // 2-1-2027: the zombie and skeletal hand still dropped a Forinthry brace, which the login purge takes away again.
            if (definitions.getNullable(ItemDef::class.java, drop.item)?.let(RemovedItems::isUnobtainable) == true) return null
            if (drop.item < 0 || definitions.getNullable(ItemDef::class.java, drop.item) == null) {
                unknownItem++
                return null
            }
            val id =
                if (drop.noted) {
                    notedIds[drop.item] ?: run {
                        unnotable++
                        return null
                    }
                } else {
                    drop.item
                }
            val min = drop.min.coerceAtLeast(1)
            val max = drop.max.coerceAtLeast(min)
            return id to (min..max)
        }

        rows.forEach { row ->
            if (row.id < 0 || definitions.getNullable(NpcDef::class.java, row.id) == null) {
                skipped++
                return@forEach
            }
            val guaranteed = row.guaranteed.mapNotNull(::resolve)
            val blocks = gemBlocks(row.main)
            val main = ArrayList<MainLine>()
            row.main.forEachIndexed { index, d ->
                val block = blocks.firstOrNull { index in it }
                // osrsbox listed both talismans of the gem table at 3/128 each; OSRS gives one of them (same rule as Gems.kt).
                if (block != null && (d.item == CHAOS_TALISMAN || d.item == NATURE_TALISMAN) &&
                    block.any { row.main[it].item == CHAOS_TALISMAN } && block.any { row.main[it].item == NATURE_TALISMAN }
                ) {
                    if (d.item == NATURE_TALISMAN) main += MainLine.Talisman(d.slots.coerceAtLeast(1) * MAIN_SCALE)
                    return@forEachIndexed
                }
                if (block != null && d.item in MEGA_RARE_LINES) {
                    if (index == block.last || (block.last downTo index + 1).none { row.main[it].item in MEGA_RARE_LINES }) {
                        main += MainLine.MegaRare(row.main[block.first].slots.coerceAtLeast(1) * MAIN_SCALE / 32)
                    }
                    return@forEachIndexed
                }
                val line = resolve(d)?.let { MainLine.Obj(it.first, it.second, d.slots.coerceAtLeast(1) * MAIN_SCALE) } ?: return@forEachIndexed
                if (d.rolls <= 1) {
                    main += line
                    return@forEachIndexed
                }
                val open = main.lastOrNull() as? MainLine.Rolled
                if (open != null && open.rolls == d.rolls) open.lines += line else main += MainLine.Rolled(mutableListOf(line), d.rolls)
            }
            // The mega-rare share is bigger than the 1-slot lines it replaces; a json row that already fills the table gives way on the mega-rare line.
            var over = main.sumOf { it.slots } - MAIN_TOTAL
            main.filterIsInstance<MainLine.MegaRare>().sortedByDescending { it.slots }.forEach { m ->
                if (over > 0) {
                    val cut = minOf(over, m.slots - 1)
                    m.slots -= cut
                    over -= cut
                }
            }
            val tertiary = row.tertiary.mapNotNull { d -> resolve(d)?.let { Triple(it.first, it.second, d.slots.coerceAtLeast(1)) } }
            if (guaranteed.isEmpty() && main.isEmpty() && tertiary.isEmpty()) {
                return@forEach
            }
            val mainSlots = main.sumOf { it.slots }
            require(mainSlots <= MAIN_TOTAL) { "drop-tables.json row ${row.id} (${row.name}): main table uses $mainSlots of $MAIN_TOTAL slots" }

            tables[row.id] = {
                if (guaranteed.isNotEmpty()) {
                    guaranteed {
                        guaranteed.forEach { (id, range) ->
                            if (range.first == range.last) obj(id, quantity = range.first) else obj(id, quantityRange = range)
                        }
                    }
                }
                if (main.isNotEmpty()) {
                    main {
                        total(MAIN_TOTAL)
                        main.forEach { line ->
                            when (line) {
                                is MainLine.Rolled ->
                                    table(
                                        DropTableFactory.build {
                                            main {
                                                total(line.slots)
                                                line.lines.forEach { addLine(it) }
                                            }
                                        },
                                        slots = line.slots,
                                        label = null,
                                        rolls = line.rolls,
                                    )
                                is MainLine.MegaRare -> table(MegaRare.megaRareTable, slots = line.slots)
                                is MainLine.Talisman ->
                                    obj(if (player.tile.z >= Gems.UNDERGROUND_Z) CHAOS_TALISMAN else NATURE_TALISMAN, quantity = 1, slots = line.slots)
                                is MainLine.Obj -> addLine(line)
                            }
                        }
                        if (mainSlots < MAIN_TOTAL) {
                            nothing(MAIN_TOTAL - mainSlots)
                        }
                    }
                }
                tertiary.forEachIndexed { index, (id, range, slots) ->
                    table("tertiary_$index") {
                        total(TOTAL)
                        val used = slots.coerceAtMost(TOTAL)
                        if (range.first == range.last) obj(id, quantity = range.first, slots = used) else obj(id, quantityRange = range, slots = used)
                        if (used < TOTAL) {
                            nothing(TOTAL - used)
                        }
                    }
                }
            }
        }
        return Result(tables, skipped, unknownItem, unnotable)
    }
}
