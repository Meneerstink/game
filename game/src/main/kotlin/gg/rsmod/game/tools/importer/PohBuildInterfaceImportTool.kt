package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * BOUWKAMER-GUI (owner 2026-11-28, design v1 approved: screens/BOUWKAMER-GUI/mock/bouwvensters_v1.png, register
 * GOEDGEKEURDE-ONTWERPEN.txt): the two OSRS Construction build screens instead of the chat menus, built as revision-667 if3
 * interfaces through the same transactional, both-caches route and steelborder frame as [PohTeleportInterfaceImportTool].
 * Sources: Joshua-F/osrs-dumps (local copy reference/osrs-poh-ui).
 *
 *  - [ROOMS] OSRS 212 `poh_add_room` "Room Creation Menu" (488x300): "Select a room to build" (p12 orange, y 40), a 0x333333
 *    outline at 20,60 350x222, the list 22,60 332x222 with a scrollbar at 354,60, rows from `[proc,poh_add_room_initbutton]`:
 *    61 high every 62 px from y 5, the room's 3D models (65x61, OSRS camera per row), an outline 238 wide 0x333300, the text
 *    "Name: Lvl N" (p12 0xccccff, shadowed, left-aligned in max(162, text + 10) px ending at x 238, white-ish under the mouse) and
 *    the cost centred in the last 94 px (yellow, red when the player has too few coins - the server colours it). Op 1 = the
 *    room's name. Only the rooms this server builds, in the OSRS order; the old models carry the same ids as OSRS (same
 *    camera in the 667 interface 402), the OSRS-only rooms use their imported models.
 *  - [FURNITURE] OSRS 458 `poh_furniture_creation` "Furniture Creation Menu" (488x300): contents 8,40 472x252, the list 456 wide
 *    with a scrollbar on its right, 31 entries of 210x60 from `[clientscript,poh_furniture_creation_entry]`: the piece's icon
 *    (36x32 at 10,0, outline 1, shadow 0x333333), "Level N" (p11 orange, 56 wide under the icon), the name (p11 orange at 56,0)
 *    and the materials (p11 0xccccff from 56,12, one per line), the red cross (cross_interface,5 = 667 sprite 520, the same
 *    pixels) at 12,0 when it cannot be built, else the key label "N:". The server lays the entries out as
 *    `[clientscript,poh_furniture_creation_finalise]` does (<= 3: a header line and one column; <= 8: four on the left;
 *    else half and half).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.PohBuildInterfaceImportTool [--apply] [--replace-from-journal=<tx>]`
 * with the servers stopped.
 */
object PohBuildInterfaceImportTool {
    const val ROOMS = 1253
    const val FURNITURE = 1254

    const val INDEX_INTERFACES = 3
    const val LILAC = 0xCCCCFF
    const val LILAC_HOVER = 0xEEEEFF
    const val YELLOW = 0xFFFF00
    const val ORANGE = 0xFF981F

    /** 667 sprite 520 = OSRS cross_interface,5 (pixel-identical, checked 2026-11-28). */
    const val CROSS_SPRITE = 520

    /**
     * New clientscript (component, xof, yof, xan, yan, zan, zoom): IF_SETMODELANGLE - the OSRS model camera on a 667 component.
     * Its id is the first free one at the first run (5438 on 2026-11-28), kept by a re-run through the journal.
     */
    var ANGLE_SCRIPT = -1

    /** Room models whose camera comes from the 667 interface 402 (menagerie, pit): their origin is the 667 one. */
    private val LEGACY_667 = setOf(48350, 57920)

    /** One model of a room row: the OSRS `poh_add_room` component's model with its camera (origin, angles, zoom). */
    class RowModel(val model: Int, val originX: Int, val originY: Int, val xan: Int, val yan: Int, val zan: Int, val zoom: Int)

    /** A room row: the OSRS label, the server's room types it stands for (the plane decides which), cost/level shown from the first. */
    class RoomRow(val label: String, val types: List<String>, val models: List<RowModel>)

    private fun m(model: Int, ox: Int, oy: Int, xan: Int, yan: Int, zan: Int, zoom: Int) = RowModel(model, ox, oy, xan, yan, zan, zoom)

    private val CORRIDOR = listOf(m(12217, 0, 120, 0, 512, 0, 2150), m(12217, -66, 120, 0, 512, 0, 2150), m(12217, 71, 120, 0, 512, 0, 2150))

    /** OSRS `[clientscript,poh_add_room_init]` order; models from `poh_add_room.if3` (OSRS-only ones via OSRS_IMPORT_MASTER). */
    val ROOM_ROWS: List<RoomRow> =
        listOf(
            RoomRow("Parlour", listOf("PARLOUR"), listOf(m(12444, 0, 100, 79, 1841, 0, 1550))),
            RoomRow("Garden", listOf("GARDEN"), listOf(m(12937, 0, 300, 202, 1800, 0, 2000))),
            RoomRow("Kitchen", listOf("KITCHEN"), listOf(m(12632, 0, 120, 174, 272, 0, 1970))),
            RoomRow("Dining room", listOf("DINING_ROOM"), listOf(m(12457, 0, 80, 48, 403, 0, 2400))),
            RoomRow("Workshop", listOf("WORKSHOP"), listOf(m(12561, 0, 90, 78, 203, 0, 1834))),
            RoomRow("Bedroom", listOf("BEDROOM"), listOf(m(12393, 0, 130, 43, 1746, 0, 3000))),
            RoomRow("Hall - Skill trophies", listOf("SKILL_HALL", "SKILL_HALL_UP"), listOf(m(12551, 0, 160, 100, 1831, 0, 3000))),
            RoomRow("Games room", listOf("GAMES_ROOM"), listOf(m(12955, -10, 160, 34, 97, 0, 850))),
            RoomRow("Combat room", listOf("COMBAT_ROOM"), listOf(m(12179, 39, 30, 127, 1831, 0, 585))),
            RoomRow("Hall - Quest trophies", listOf("QUEST_HALL", "QUEST_HALL_UP"), listOf(m(12555, 0, 165, 86, 1994, 0, 2500))),
            // The server's menagerie is the outdoors one; OSRS 28934 is not imported - the 667 menagerie model (interface 402:24).
            RoomRow("Menagerie", listOf("MENAGERIE"), listOf(m(48350, 1, 15, 159, 210, 0, 2750))),
            RoomRow("Study", listOf("STUDY"), listOf(m(12970, 0, 200, 96, 28, 0, 3700))),
            RoomRow("Costume room", listOf("COSTUME_ROOM"), listOf(m(19004, 7, 470, 222, 1901, 0, 1600))),
            RoomRow("Chapel", listOf("CHAPEL"), listOf(m(12373, 5, 140, 123, 1904, 0, 2200))),
            RoomRow("Portal chamber", listOf("PORTAL_CHAMBER"), listOf(m(13192, 0, 80, 141, 1948, 0, 2200))),
            RoomRow("Formal garden", listOf("FORMAL_GARDEN"), listOf(m(13142, 0, 60, 114, 129, 0, 1066))),
            RoomRow("Throne room", listOf("THRONE_ROOM"), listOf(m(12594, 0, 150, 108, 1868, 0, 2200))),
            RoomRow("Oubliette", listOf("OUBLIETTE"), listOf(m(12433, 0, 120, 35, 1360, 0, 2500))),
            // OSRS 32111 -> local 4907 (OsrsLocImportTool tx-20261010-021402).
            RoomRow("Superior garden", listOf("SUPERIOR_GARDEN"), listOf(m(4907, 7, 470, 219, 1597, 0, 2200))),
            RoomRow("Dungeon - Corridor", listOf("DUNGEON_CORRIDOR"), CORRIDOR),
            RoomRow(
                "Dungeon - Junction", listOf("DUNGEON_JUNCTION"),
                listOf(
                    m(12217, -100, 150, 91, 91, 0, 3000), m(12217, -116, 127, 0, 512, 0, 3000),
                    m(12217, 116, 153, 85, 910, 0, 3000), m(12217, 129, 127, 0, 512, 0, 3000),
                ),
            ),
            RoomRow("Dungeon - Stairs", listOf("DUNGEON_STAIRS"), listOf(m(12217, -75, 120, 0, 512, 0, 2150), m(12551, 0, 130, 48, 1855, 0, 3000))),
            // Not in the OSRS list but buildable here: the 667 interface 402 row (its pit model 57920 behind the corridor).
            RoomRow("Dungeon - Pit", listOf("DUNGEON_PIT"), CORRIDOR + m(57920, -1, 24, 0, 1991, 0, 2500)),
            // OSRS 36052 -> local 4905 (the crystalline nexus of batch "poh-house"); OSRS camera of interface 212:68.
            RoomRow("Portal Nexus", listOf("PORTAL_NEXUS"), listOf(m(4905, 0, 320, 141, 1948, 0, 4504))),
            RoomRow("Treasure room", listOf("TREASURE_ROOM"), listOf(m(11123, 0, 70, 111, 1836, 0, 1168))),
            // OSRS 32158 -> local 4906; the other two gallery models (32194/32164 -> 70803/70804) need a wide model id.
            RoomRow("Achievement gallery", listOf("ACHIEVEMENT_GALLERY"), listOf(m(4906, 25, 470, 214, 0, 0, 1200))),
        )

    object Rooms {
        const val WIDTH = 488
        const val HEIGHT = 300
        const val HEADER = 14
        const val OUTLINE = 15
        const val LIST = 16
        const val SCROLLBAR = 17
        const val ROW_FIRST = 18

        /** Inside a row: +0 layer (op 1 = name), +1..+4 models, +5 outline, +6 name text, +7 cost text. */
        const val ROW_STRIDE = 8
        const val ROW_MODELS = 4
        const val ROW_OUTLINE = 5
        const val ROW_NAME = 6
        const val ROW_COST = 7
        const val LIST_W = 332
        const val LIST_H = 222
        const val ROW_H = 61
        const val ROW_STEP = 62
        const val ROW_TOP = 5
        const val NAME_RIGHT = 238

        fun row(index: Int): Int = ROW_FIRST + index * ROW_STRIDE

        val COUNT: Int get() = ROW_FIRST + ROOM_ROWS.size * ROW_STRIDE

        /** The list's scroll height (`poh_add_room_init`: 5 + rows * 62). */
        val SCROLL_HEIGHT: Int get() = ROW_TOP + ROOM_ROWS.size * ROW_STEP
    }

    object Furniture {
        const val WIDTH = 488
        const val HEIGHT = 300
        const val CONTENTS = 14
        const val LIST = 15
        const val SCROLLBAR = 16
        const val HEADER = 17
        const val ENTRY_FIRST = 18

        /** Inside an entry: +0 layer (op 1 Build), +1 icon, +2 level, +3 name, +4 materials, +5 cross, +6 key label. */
        const val ENTRY_STRIDE = 7
        const val ENTRY_ICON = 1
        const val ENTRY_LEVEL = 2
        const val ENTRY_NAME = 3
        const val ENTRY_MATERIALS = 4
        const val ENTRY_CROSS = 5
        const val ENTRY_KEY = 6
        const val ENTRIES = 31
        const val CONTENTS_W = 472
        const val CONTENTS_H = 252
        const val LIST_W = 456
        const val ENTRY_W = 210
        const val ENTRY_H = 60

        fun entry(index: Int): Int = ENTRY_FIRST + index * ENTRY_STRIDE

        const val COUNT = ENTRY_FIRST + ENTRIES * ENTRY_STRIDE
    }

    private fun hover(component: Int, over: Int, leave: Int): Pair<List<Int>, List<Int>> =
        listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, over) to listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, leave)

    /**
     * The width `[proc,poh_add_room_initbutton]` gives the label: max(162, parawidth(text, p12) + 10). Measured once with the p12
     * metrics (RuneLite runescape.ttf, 2026-11-28): every "Name: Lvl N" here is under 152 px except these two (156 px -> 166).
     */
    private val WIDE_LABELS = setOf("Hall - Quest trophies", "Achievement gallery")

    fun labelWidth(label: String): Int = if (label in WIDE_LABELS) 166 else 162

    fun rooms(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val r = Rooms
        val b = Builder(fonts)
        b.frame(r.WIDTH, r.HEIGHT, "Room Creation Menu")
        b.text(r.HEADER, 10, 40, r.WIDTH - 20, 20, DeathsOfficeInterfaceImportTool.WINDOW, fonts.p12, "Select a room to build")
        b.rect(r.OUTLINE, 20, 60, 350, 222, DeathsOfficeInterfaceImportTool.WINDOW, 0x333333)
        b.layer(r.LIST, 22, 60, r.LIST_W, r.LIST_H, DeathsOfficeInterfaceImportTool.WINDOW)
        b.scrollbarFor(r.SCROLLBAR, 354, 60, r.LIST_H, DeathsOfficeInterfaceImportTool.WINDOW, ROOMS, r.LIST)
        ROOM_ROWS.forEachIndexed { i, row ->
            val base = r.row(i)
            val name = base + r.ROW_NAME
            val (over, leave) = hover((ROOMS shl 16) or name, LILAC_HOVER, LILAC)
            b.add(
                Comp(
                    base, 0, 0, r.ROW_TOP + i * r.ROW_STEP, r.LIST_W, r.ROW_H, r.LIST,
                    ops = listOf(row.label), onMouseOver = over, onMouseLeave = leave,
                ),
            )
            require(row.models.size <= r.ROW_MODELS) { "${row.label}: ${row.models.size} models" }
            for (k in 0 until r.ROW_MODELS) {
                val md = row.models.getOrNull(k)
                b.add(
                    Comp(
                        base + 1 + k, 6, 0, 0, 65, r.ROW_H, base, hidden = md == null, model = md?.model ?: -1,
                        xan = md?.xan ?: 0, yan = md?.yan ?: 0, zan = md?.zan ?: 0, zoom = md?.zoom ?: 0,
                        // The two models taken from the 667 interface 402 keep its own if3 origin (screen pixels).
                        originX = if (md != null && md.model in LEGACY_667) md.originX else 0,
                        originY = if (md != null && md.model in LEGACY_667) md.originY else 0,
                        // OSRS `modelorigin` is a model-space offset (667 xof2d/yof2d), not the 667 if3 origin (screen pixels):
                        // only IF_SETMODELANGLE sets it, so every model sets its own camera on load ([ANGLE_SCRIPT]).
                        onLoad =
                            if (md == null || md.model in LEGACY_667) emptyList()
                            else listOf(ANGLE_SCRIPT, DeathsOfficeInterfaceImportTool.EVENT_COM, md.originX, md.originY, md.xan, md.yan, md.zan, md.zoom),
                    ),
                )
            }
            b.rect(base + r.ROW_OUTLINE, 0, 0, r.NAME_RIGHT, r.ROW_H, base, 0x333300)
            val w = labelWidth(row.label)
            b.text(name, r.NAME_RIGHT - w, 0, w, r.ROW_H, base, fonts.p12, "", colour = LILAC, alignX = 0, alignY = 1)
            b.text(base + r.ROW_COST, r.NAME_RIGHT, 0, r.LIST_W - r.NAME_RIGHT, r.ROW_H, base, fonts.p12, "", colour = YELLOW, alignX = 1, alignY = 1)
        }
        return b.done(r.COUNT)
    }

    fun furniture(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val f = Furniture
        val b = Builder(fonts)
        b.frame(f.WIDTH, f.HEIGHT, "Furniture Creation Menu")
        b.layer(f.CONTENTS, 8, 40, f.CONTENTS_W, f.CONTENTS_H, DeathsOfficeInterfaceImportTool.WINDOW)
        b.layer(f.LIST, 0, 0, f.LIST_W, f.CONTENTS_H, f.CONTENTS)
        b.scrollbarFor(f.SCROLLBAR, f.CONTENTS_W - 16, 0, f.CONTENTS_H, f.CONTENTS, FURNITURE, f.LIST)
        b.text(f.HEADER, 0, 0, f.LIST_W, 36, f.LIST, fonts.p12, "Select a piece of furniture to build.", alignX = 0, alignY = 0, hidden = true)
        for (i in 0 until f.ENTRIES) {
            val base = f.entry(i)
            b.layer(base, 0, 0, f.ENTRY_W, f.ENTRY_H, f.LIST, hidden = true, ops = listOf("Build"))
            b.item(base + f.ENTRY_ICON, 10, 0, base, emptyList(), outline = 1, hidden = true)
            b.text(base + f.ENTRY_LEVEL, 0, 32, 56, f.ENTRY_H - 32, base, fonts.p11, "", alignX = 1, alignY = 0)
            b.text(base + f.ENTRY_NAME, 56, 0, f.ENTRY_W - 56, 12, base, fonts.p11, "", alignX = 0, alignY = 0)
            b.text(base + f.ENTRY_MATERIALS, 56, 12, f.ENTRY_W - 56, f.ENTRY_H - 12, base, fonts.p11, "", colour = LILAC, alignX = 0, alignY = 0, lineHeight = 12)
            b.graphic(base + f.ENTRY_CROSS, 12, 0, 16, 16, base, CROSS_SPRITE)
            b.text(base + f.ENTRY_KEY, 0, 0, 56, 32, base, fonts.p11, "", colour = LILAC, alignX = 0, alignY = 0)
        }
        return b.done(f.COUNT)
    }

    /** [ANGLE_SCRIPT]: push args 1..6 then the component (arg 0), IF_SETMODELANGLE (CC 1109 + 1000), return. */
    fun angleScript(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) {
            out.write(v ushr 8 and 0xFF)
            out.write(v and 0xFF)
        }
        fun i32(v: Int) {
            u16(v ushr 16)
            u16(v and 0xFFFF)
        }
        var count = 0
        fun op(opcode: Int, operand: Int, byteOperand: Boolean = false) {
            u16(opcode)
            if (byteOperand) out.write(operand and 0xFF) else i32(operand)
            count++
        }
        out.write(0) // no name
        for (local in 1..6) op(33, local) // PUSH_INT_LOCAL xof, yof, xan, yan, zan, zoom
        op(33, 0) // component
        op(2109, 0, byteOperand = true) // IF_SETMODELANGLE
        op(21, 0, byteOperand = true) // RETURN
        i32(count)
        u16(7) // int locals
        u16(0)
        u16(0)
        u16(7) // int args
        u16(0)
        u16(0)
        out.write(0) // switch table count
        u16(1) // switch section length
        return out.toByteArray()
    }

    /**
     * `--rows`: only the list of the Room Creation Menu again (a room added to [ROOM_ROWS]): every component of [Rooms.LIST] and the rows
     * whose bytes differ from the cache, pinned to what is there now; the frame, [FURNITURE] and the camera script stay as they are.
     */
    private fun rewriteRows(apply: Boolean) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                val scripts = library.index(DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS)
                val camera = angleScript()
                ANGLE_SCRIPT = scripts.archiveIds().last { library.data(DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS, it, 0)?.contentEquals(camera) == true }
                rooms(LootKeyInterfaceImportTool.fonts(library)).filter { it.id == Rooms.LIST || it.id >= Rooms.ROW_FIRST }.mapNotNull { c ->
                    val now = library.data(INDEX_INTERFACES, ROOMS, c.id)
                    val bytes = DeathsOfficeInterfaceImportTool.encode(c)
                    if (now != null && now.contentEquals(bytes)) null
                    else CacheMutation(INDEX_INTERFACES, ROOMS, c.id, bytes, "interface $ROOMS:${c.id} type=${c.type}", expectedCurrentSha1 = now?.let { CacheItemProbeTool.sha1(it) })
                }
            } finally {
                library.close()
            }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("ROWS script=$ANGLE_SCRIPT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) return println("DRY RUN: pass --apply")
        transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        if ("--rows" in args) return rewriteRows(apply)
        val previous = args.firstOrNull { it.startsWith("--replace-from-journal=") }?.substringAfter('=')?.let(LootKeyInterfaceImportTool::journalIntendedSha1s) ?: emptyMap()
        val fonts: LootKeyInterfaceImportTool.Fonts
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            if (previous.isEmpty()) {
                listOf(ROOMS, FURNITURE).forEach { require(library.index(INDEX_INTERFACES).archive(it) == null) { "interface $it already exists" } }
            }
            val scripts = library.index(DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS)
            ANGLE_SCRIPT = previous.keys.firstNotNullOfOrNull { Regex("idx12_grp([0-9]+)_file0").matchEntire(it)?.groupValues?.get(1)?.toInt() }
                ?: ((scripts.archiveIds().maxOrNull() ?: -1) + 1)
            println("ANGLE_SCRIPT=$ANGLE_SCRIPT")
            ROOM_ROWS.flatMap { it.models }.map { it.model }.distinct().forEach { id ->
                require(library.index(7).archive(id) != null) { "room model $id is not in the cache" }
            }
        } finally {
            library.close()
        }
        val mutations = mutableListOf<CacheMutation>()
        listOf(ROOMS to rooms(fonts), FURNITURE to furniture(fonts)).forEach { (interfaceId, comps) ->
            comps.forEach { c ->
                mutations +=
                    CacheMutation(
                        INDEX_INTERFACES, interfaceId, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $interfaceId:${c.id} type=${c.type}",
                        expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${interfaceId}_file${c.id}"],
                    )
            }
        }
        mutations +=
            CacheMutation(
                DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS, ANGLE_SCRIPT, 0, angleScript(), "clientscript $ANGLE_SCRIPT (model camera)",
                expectedCurrentSha1 = previous["idx${DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS}_grp${ANGLE_SCRIPT}_file0"],
            )
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interfaces $ROOMS / $FURNITURE")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
