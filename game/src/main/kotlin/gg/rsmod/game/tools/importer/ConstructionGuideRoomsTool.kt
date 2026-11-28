package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * CON99-GUIDE (27-11, owner 28-11 'construction volledig af'): the Construction skill guide's Rooms tab lacked the two OSRS rooms
 * this server builds - Superior garden (65) and Achievement gallery (80). The guide rows (and the level-up text 'You can now build
 * a ...') are clientscript 3: args (tab, row), switch table 1 = the Rooms tab, one case per row = level, icon item, name, then the
 * level-up text joined from 5 strings; the list stops at the first row without a case. Rows here (level order like OSRS):
 * 17 Oubliette 65, 18 Superior garden 65 (new), 19 Dungeon 70, 20 Dungeon pit 70 (built here, PohRooms.DUNGEON_PIT), 21 Treasure
 * room 75, 22 Achievement gallery 80 (new). New blocks are clones of the Treasure room case (same opcodes), placed in front of
 * the switch's default target; cases 18..22 point at them (the old Dungeon / Dungeon pit / Treasure blocks stay, unused).
 */
object ConstructionGuideRoomsTool {
    const val CLIENTSCRIPT_INDEX = 12
    const val GUIDE_SCRIPT = 3
    const val ROOMS_TABLE = 1

    /** Icons: Spirit tree (the Superior garden's spirit tree) and the Completionist cape (achievements). */
    const val SUPERIOR_GARDEN_ICON = 6063
    const val ACHIEVEMENT_GALLERY_ICON = 20769

    data class Row(val level: Int, val icon: Int, val name: String, val article: String, val tail: String)

    val NEW_ROWS: Map<Int, Row> =
        linkedMapOf(
            18 to Row(65, SUPERIOR_GARDEN_ICON, "Superior garden", "You can now build a ", " for your house."),
            19 to Row(70, 8123, "Dungeon", "You can now build a ", " for your house."),
            20 to Row(70, 8122, "Dungeon pit", "You can now build a ", " in your dungeon (after Love Story)."),
            21 to Row(75, 8151, "Treasure room", "You can now build a ", " for your house."),
            22 to Row(80, ACHIEVEMENT_GALLERY_ICON, "Achievement gallery", "You can now build an ", " for your house."),
        )

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val data =
            try {
                requireNotNull(library.data(CLIENTSCRIPT_INDEX, GUIDE_SCRIPT, 0)) { "missing clientscript $GUIDE_SCRIPT" }
            } finally {
                library.close()
            }
        val patched = patch(data)
        if (patched.contentEquals(data)) {
            println("ALREADY_DONE clientscript $GUIDE_SCRIPT has the rows")
            return
        }
        val mutation =
            CacheMutation(
                CLIENTSCRIPT_INDEX, GUIDE_SCRIPT, 0, patched,
                "clientscript $GUIDE_SCRIPT: Construction guide Rooms + Superior garden 65, Achievement gallery 80",
                expectedCurrentSha1 = CacheItemProbeTool.sha1(data),
            )
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = listOf(mutation))
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write clientscript $GUIDE_SCRIPT")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }

    /** The name pushed by the case of Rooms row [row] (its third instruction). */
    fun rowName(
        script: ClientScriptEditor,
        row: Int,
    ): String? {
        val start = script.switchTarget(ROOMS_TABLE, row) ?: return null
        return script.code.getOrNull(script.indexOf(start) + 2)?.string
    }

    fun patch(data: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(data)
        if (rowName(script, 22) == "Achievement gallery") return data
        val expected = mapOf(17 to "Oubliette", 18 to "Dungeon", 19 to "Dungeon pit", 20 to "Treasure room")
        expected.forEach { (row, name) -> check(rowName(script, row) == name) { "Rooms row $row is '${rowName(script, row)}', expected '$name'" } }
        check(script.switchTarget(ROOMS_TABLE, 21) == null) { "Rooms row 21 already exists" }
        // The Treasure room case: PUSH level, PUSH icon, name, article, colour, lower name, </col>, tail, JOIN, RETURN (10 instructions).
        val treasure = script.indexOf(script.switchTarget(ROOMS_TABLE, 20)!!)
        val template = script.code.subList(treasure, treasure + 10).toList()
        check(template[2].string == "Treasure room" && template[9].opcode == ClientScriptEditor.RETURN) { "unexpected Treasure room case: $template" }
        // In front of the instruction after the last row's RETURN (the switch default's jump); branches keep their Ins targets.
        var at = treasure + 10
        val table = script.switchTables()[ROOMS_TABLE]
        NEW_ROWS.forEach { (row, r) ->
            val block =
                template.mapIndexed { i, t ->
                    when (i) {
                        0 -> ClientScriptEditor.Ins(t.opcode, r.level)
                        1 -> ClientScriptEditor.Ins(t.opcode, r.icon)
                        2 -> ClientScriptEditor.Ins(t.opcode, string = r.name)
                        3 -> ClientScriptEditor.Ins(t.opcode, string = r.article)
                        5 -> ClientScriptEditor.Ins(t.opcode, string = r.name.lowercase())
                        7 -> ClientScriptEditor.Ins(t.opcode, string = r.tail)
                        else -> ClientScriptEditor.Ins(t.opcode, t.int, t.string, t.long)
                    }
                }
            script.insert(at, block)
            at += block.size
            table.removeIf { it.first == row }
            table.add(row to block.first())
        }
        table.sortBy { it.first }
        return script.encode()
    }
}
