package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * TAB-SUMMONING-CLANCHAT punten 21-25 (owner 10-12 22:1x, photos screens/TAB-SUMMONING-CLANCHAT/eigenaar-1012/): one cache
 * transaction on top of [BottomTabRowTool] / [FriendsChatTabOsrsTool] / [DmmWorldLabels]. Every change checks the old value first
 * and is idempotent (a re-run with everything in place changes nothing).
 *
 *  21 Clan Chat Setup (94 port, list script 5449): the friend name starts at x 5 like OSRS [proc,chatchannel_setup_build]
 *     (cc_setposition(5, ...)); it was x 0, against the left edge of the Name column.
 *  22 Clan Chat member list (1109, script 1593): the world label becomes 'W345 Deadman' (OSRS chatchannel_current_build: "W<world>",
 *     right aligned, no column divider). Text right aligned 3 px from the column edge (it was left aligned at x 22 with the full
 *     column width, so it ran into the scrollbar); the draggable divider's line 1109:12 is hidden and the divider 1109:11 moves
 *     from x 74 to [DIVIDER_X] so the star + label fit (varc 1505 keeps a dragged position: the server sends the new x at login).
 *  23 OSRS has no Kick/ban button in the chat-channel tab: kicking is the right-click option on a member ('Kick user'). The 667
 *     button 1109:20 goes off the panel; script 1595 already offers the right-click kick, its label 'Kick/ban user' -> 'Kick user'.
 *     (The Leave colour is server text: FriendsChatTab.)
 *  24 Tab swap: Clan Chat on the first bottom button, Follower Details on the third. The tab buttons keep their tab numbers (8 and
 *     10); the scripts that map a tab to its pane (8, 1387, 1314 - the same three SummoningInterfaceScriptTool point 3 remapped)
 *     swap the two panes, so tab 8 shows the Clan Chat pane 548:214 / 746:100 and tab 10 the Follower Details slot 548:221 / 746:107.
 *     Icons (548:107/109, 746:31/33, clientscript 1766) and op1 texts swap with them.
 *  25 Account Management (1286 = OSRS 109): the right-hand tab pieces were mirrored upside down. The 667 client's first flip byte
 *     is the up-down flip (DeathsOfficeInterfaceImportTool.flipBytes), the port wrote the OSRS flipH there: moved to the second
 *     byte. OSRS draws the tabs with tabs_tall,8/9 (chosen) and tabs_tall,10/11 + backing 12/13 (the others, [proc,script2597] /
 *     [proc,script2598], side_transparency 0): sprites 6325..6328 are imported for that (the server picks them, AccountManagement).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.ClanAccountPolishTool [--apply]` (servers stopped; both caches).
 */
object ClanAccountPolishTool {
    private const val IF = 3
    private const val SPRITES = 8
    private const val SCRIPTS = 12

    // ---- 21
    const val SETUP_SCRIPT = 5449
    private const val SETUP_NAME_X = 140
    const val SETUP_NAME_X_NEW = 5

    // ---- 22
    const val MEMBERS_SCRIPT = 1593
    // Owner 10-12 23:0x (klikkeuze): "W345" as OSRS - "W345 Deadman" left room for only ~3 letters of a member name.
    const val WORLD_LABEL = "W345"
    const val PREVIOUS_LABEL = "W345 Deadman"
    const val DIVIDER = 11
    const val DIVIDER_LINE = 12

    /** tx-20261210-213528 moved the divider to 22 for "W345 Deadman"; with "W345" it goes back to the original 74. */
    const val DIVIDER_X_PREVIOUS = 22

    /** Names column layer 1109:10 starts at x 43; world column = 115 - x (script 1593: width(8) - (x + 43 - 12 + 4)). */
    const val DIVIDER_X = 74
    const val DIVIDER_VARC = 1505

    // ---- 23
    const val KICK = 20
    const val KICK_SCRIPT = 1595
    const val KICK_OLD = "Kick/ban user " // trailing space: the script appends the name
    const val KICK_NEW = "Kick user "

    // ---- 24
    val TAB_SCRIPTS = mapOf(8 to listOf(31, 37, 88, 94), 1387 to listOf(204, 236, 498, 524), 1314 to listOf(39, 47, 124, 132))
    private fun h(iface: Int, comp: Int) = iface shl 16 or comp
    val TAB8_PANES = listOf(h(746, 107), h(548, 221))
    val TAB10_PANES = listOf(h(746, 100), h(548, 214))
    const val ICON_SCRIPT = 1766
    val ICON_SCRIPT_STRINGS = listOf(467, 471)
    const val FOLLOWER_DETAILS = "Follower Details"

    val SWAPPED_ICONS
        get() =
            listOf(
                BottomTabRowTool.Icon(548, 107, 1, 0, 33, 36, { BottomTabRowTool.CLAN_CHAT_ICON }, "Clan Chat"),
                BottomTabRowTool.Icon(548, 109, 65, 8, 25, 25, { BottomTabRowTool.SUMMONING_ICON }, "Summoning"),
                BottomTabRowTool.Icon(746, 31, 209, 1, 33, 36, { BottomTabRowTool.CLAN_CHAT_ICON }, "Clan Chat"),
                BottomTabRowTool.Icon(746, 33, 153, 5, 25, 25, { BottomTabRowTool.SUMMONING_ICON }, "Summoning"),
            )

    /** Third bottom button (tab 10): its baked op1. The first button's op1 comes from 1766 (varc 823 == 2). */
    val TAB10_BUTTONS = listOf(548 to 101, 746 to 49)

    // ---- 25
    const val ACCOUNT = AccountLogoutInterfaces.ACCOUNT
    val RIGHT_PIECES = listOf(7, 8, 15, 16, 24, 25)

    /** OSRS tabs_tall,8 / 9 (chosen tab outline) and 10 / 11 (other tabs' outline) -> 667 ids (after GPT-B's 9574). */
    val TAB_SPRITES = linkedMapOf(6325 to 9580, 6326 to 9581, 6327 to 9582, 6328 to 9583)
    val CHOSEN_LEFT get() = TAB_SPRITES.getValue(6325)
    val CHOSEN_MIDDLE get() = TAB_SPRITES.getValue(6326)
    val OTHER_LEFT get() = TAB_SPRITES.getValue(6327)
    val OTHER_MIDDLE get() = TAB_SPRITES.getValue(6328)

    /** Flip bytes of a legacy if3 graphic without a name: graphic @19, then angle 2, flags, transparency, outline, shadow 4. */
    private const val FLIP_FIRST = 32
    private const val FLIP_SECOND = 33

    fun moveFlip(bytes: ByteArray, label: String): ByteArray {
        require(bytes[0].toInt() and 0xFF == 255 && bytes[1].toInt() == 5) { "$label is not an unnamed legacy if3 graphic" }
        val first = bytes[FLIP_FIRST].toInt()
        val second = bytes[FLIP_SECOND].toInt()
        if (first == 0 && second == 1) return bytes
        check(first == 1 && second == 0) { "$label flip bytes $first/$second, expected 1/0" }
        return bytes.copyOf().also {
            it[FLIP_FIRST] = 0
            it[FLIP_SECOND] = 1
        }
    }

    /** x of a legacy if3 component (any x mode). */
    fun setX(bytes: ByteArray, label: String, old: Int, new: Int): ByteArray {
        require(bytes[0].toInt() and 0xFF == 255) { "$label is not a legacy if3 component" }
        val x = ((bytes[4].toInt() and 0xFF) shl 8) or (bytes[5].toInt() and 0xFF)
        if (x == new) return bytes
        check(x == old) { "$label x is $x, expected $old" }
        return bytes.copyOf().also {
            it[4] = (new shr 8).toByte()
            it[5] = new.toByte()
        }
    }

    private fun ClientScriptEditor.Ins.isInt(opcode: Int, value: Int) = this.opcode == opcode && this.string == null && this.int == value

    /** 21: name x 0 -> 5. */
    fun patchSetup(current: ByteArray): ByteArray {
        val e = ClientScriptEditor.decode(current)
        val c = e.code
        check(c[SETUP_NAME_X + 1].isInt(33, 9) && c[SETUP_NAME_X + 4].opcode == 1000) { "clientscript $SETUP_SCRIPT: no name cc_setposition at $SETUP_NAME_X" }
        if (c[SETUP_NAME_X].isInt(0, SETUP_NAME_X_NEW)) return current
        check(c[SETUP_NAME_X].isInt(0, 0)) { "clientscript $SETUP_SCRIPT instruction $SETUP_NAME_X is ${c[SETUP_NAME_X]}, expected 0 0" }
        c[SETUP_NAME_X].int = SETUP_NAME_X_NEW
        return e.encode()
    }

    /** 22: 'W345 Deadman', right aligned inside the world column. */
    fun patchMembers(current: ByteArray): ByteArray {
        val e = ClientScriptEditor.decode(current)
        val c = e.code
        val label = c.indexOfFirst { it.opcode == 3 && it.string == WORLD_LABEL }
        if (label >= 0) return current
        val previous = c.indexOfFirst { it.opcode == 3 && it.string == PREVIOUS_LABEL }
        if (previous >= 0) {
            val old = c[previous]
            c[previous] = ClientScriptEditor.Ins(3, string = WORLD_LABEL)
            e.retarget(old, c[previous])
            return e.encode()
        }
        // 312 push 345 (DmmWorldLabels), 313 tostring, 314 sstore 3
        check(c[312].isInt(0, DmmWorldLabels.WORLD) && c[313].opcode == 4106 && c[314].isInt(36, 3)) { "clientscript $MEMBERS_SCRIPT: no world label at 312" }
        // 405 iload 18, 406 push 2, 407 add, 408 iload 22, ... 413 cc_setposition; 418..420 align pushes, 421 cc_settextalign
        check(c[405].isInt(33, 18) && c[406].isInt(0, 2) && c[407].opcode == 4000 && c[413].opcode == 1000) { "clientscript $MEMBERS_SCRIPT: no world text position at 405" }
        check(c[418].isInt(0, 0) && c[419].isInt(0, 0) && c[420].isInt(0, 0) && c[421].opcode == 1114) { "clientscript $MEMBERS_SCRIPT: no world text align at 418" }
        val removed = c[313]
        check(c.none { it.target === removed }) { "clientscript $MEMBERS_SCRIPT: a branch lands on 313" }
        c[418].int = 2 // right
        c[405].opcode = 0
        c[405].int = -3
        c[406].int = 0
        val old312 = c[312]
        c[312] = ClientScriptEditor.Ins(3, string = WORLD_LABEL)
        e.retarget(old312, c[312])
        c.removeAt(313)
        return e.encode()
    }

    /** 23: right-click label. */
    fun patchKickLabel(current: ByteArray): ByteArray {
        // A raw swap of the NUL-terminated string: jumps count instructions, not bytes, and the metadata sits behind the code, so a
        // shorter string moves nothing (ClientScriptEditor does not decode every 1595 operand width, 10-12 dry-run).
        val old = (KICK_OLD + "\u0000").toByteArray(Charsets.ISO_8859_1)
        val new = (KICK_NEW + "\u0000").toByteArray(Charsets.ISO_8859_1)
        if (indexOf(current, new) >= 0 && indexOf(current, old) < 0) return current
        val at = indexOf(current, old)
        check(at >= 0 && indexOf(current, old, at + 1) < 0) { "clientscript $KICK_SCRIPT: '$KICK_OLD' not found once" }
        return current.copyOfRange(0, at) + new + current.copyOfRange(at + old.size, current.size)
    }

    private fun indexOf(hay: ByteArray, needle: ByteArray, from: Int = 0): Int =
        (from..hay.size - needle.size).firstOrNull { i -> needle.indices.all { hay[i + it] == needle[it] } } ?: -1

    /** 24: tab 8 <-> tab 10 panes in the tab -> pane scripts. Indices: [resizable tab 8, resizable tab 10, fixed tab 8, fixed tab 10]. */
    fun patchTabScript(current: ByteArray, id: Int, clanFirst: Boolean = true): ByteArray {
        val at = TAB_SCRIPTS.getValue(id)
        val changes = mapOf(
            at[0] to (TAB8_PANES[0] to TAB10_PANES[0]),
            at[1] to (TAB10_PANES[0] to TAB8_PANES[0]),
            at[2] to (TAB8_PANES[1] to TAB10_PANES[1]),
            at[3] to (TAB10_PANES[1] to TAB8_PANES[1]),
        )
        return QuestTabIconScriptPatchTool.patchOperands(current, id, direction(changes, clanFirst))
    }

    /** 24: 1766 - the first button (varc 823 == 2 block) gets the Clan Chat icon and op1, the third the Summoning icon. */
    fun patchIconScript(current: ByteArray, clanFirst: Boolean = true): ByteArray {
        val ops = QuestTabIconScriptPatchTool.patchOperands(
            current, ICON_SCRIPT,
            direction(mapOf(
                460 to (BottomTabRowTool.SUMMONING_ICON to BottomTabRowTool.CLAN_CHAT_ICON),
                463 to (BottomTabRowTool.SUMMONING_ICON to BottomTabRowTool.CLAN_CHAT_ICON),
                486 to (BottomTabRowTool.CLAN_CHAT_ICON to BottomTabRowTool.SUMMONING_ICON),
                489 to (BottomTabRowTool.CLAN_CHAT_ICON to BottomTabRowTool.SUMMONING_ICON),
            ), clanFirst),
        )
        val e = ClientScriptEditor.decode(ops)
        val c = e.code
        var changed = false
        val (from, to) = if (clanFirst) FOLLOWER_DETAILS to BottomTabRowTool.NEW_NAME else BottomTabRowTool.NEW_NAME to FOLLOWER_DETAILS
        ICON_SCRIPT_STRINGS.forEach { i ->
            if (c[i].opcode == 3 && c[i].string == to) return@forEach
            check(c[i].opcode == 3 && c[i].string == from) { "clientscript $ICON_SCRIPT instruction $i is ${c[i]}, expected '$from'" }
            val old = c[i]
            c[i] = ClientScriptEditor.Ins(3, string = to)
            e.retarget(old, c[i])
            changed = true
        }
        return if (changed) e.encode() else ops
    }

    private fun direction(changes: Map<Int, Pair<Int, Int>>, clanFirst: Boolean): Map<Int, Pair<Int, Int>> =
        if (clanFirst) changes else changes.mapValues { (_, change) -> change.second to change.first }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val mutations = mutableListOf<CacheMutation>()
        val sha = { b: ByteArray -> CacheItemProbeTool.sha1(b) }
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        try {
            fun add(index: Int, group: Int, file: Int, now: ByteArray, next: ByteArray, label: String) {
                if (!next.contentEquals(now)) mutations += CacheMutation(index, group, file, next, label, expectedCurrentSha1 = sha(now))
            }
            fun iface(group: Int, comp: Int) = requireNotNull(library.data(IF, group, comp)) { "$group:$comp missing" }
            fun script(id: Int) = requireNotNull(library.data(SCRIPTS, id, 0)) { "clientscript $id missing" }
            // 21
            script(SETUP_SCRIPT).let { add(SCRIPTS, SETUP_SCRIPT, 0, it, patchSetup(it), "clientscript $SETUP_SCRIPT: setup name x 5 (OSRS)") }
            // 22
            script(MEMBERS_SCRIPT).let { add(SCRIPTS, MEMBERS_SCRIPT, 0, it, patchMembers(it), "clientscript $MEMBERS_SCRIPT: '$WORLD_LABEL' right aligned") }
            iface(1109, DIVIDER).let { add(IF, 1109, DIVIDER, it, setX(it, "1109:$DIVIDER", DIVIDER_X_PREVIOUS, DIVIDER_X), "1109:$DIVIDER divider x $DIVIDER_X") }
            iface(1109, DIVIDER_LINE).let { add(IF, 1109, DIVIDER_LINE, it, setX(it, "1109:$DIVIDER_LINE", 0, 1000), "1109:$DIVIDER_LINE divider line hidden") }
            // 23
            iface(1109, KICK).let { add(IF, 1109, KICK, it, setX(it, "1109:$KICK", 164 - FriendsChatTabOsrsTool.KICK_HOLDER_X, 1000), "1109:$KICK kick button off the panel (OSRS: right-click)") }
            script(KICK_SCRIPT).let { add(SCRIPTS, KICK_SCRIPT, 0, it, patchKickLabel(it), "clientscript $KICK_SCRIPT: '$KICK_NEW'") }
            // 24
            TAB_SCRIPTS.keys.forEach { id -> script(id).let { add(SCRIPTS, id, 0, it, patchTabScript(it, id), "clientscript $id: tab 8 = Clan Chat pane, tab 10 = Follower Details") } }
            script(ICON_SCRIPT).let { add(SCRIPTS, ICON_SCRIPT, 0, it, patchIconScript(it), "clientscript $ICON_SCRIPT: first button Clan Chat, third Summoning") }
            SWAPPED_ICONS.forEach { icon ->
                val now = iface(icon.iface, icon.comp)
                add(IF, icon.iface, icon.comp, now, BottomTabRowTool.patchIcon(now, icon, if (icon.iface == 548) 0 to 0 else 2 to 2), "${icon.iface}:${icon.comp} icon ${icon.label}")
            }
            TAB10_BUTTONS.forEach { (group, comp) ->
                val now = iface(group, comp)
                add(IF, group, comp, now, BottomTabRowTool.patchTooltip(now, group, comp, BottomTabRowTool.NEW_NAME, FOLLOWER_DETAILS), "$group:$comp op1 '$FOLLOWER_DETAILS'")
            }
            // 25
            RIGHT_PIECES.forEach { comp -> iface(ACCOUNT, comp).let { add(IF, ACCOUNT, comp, it, moveFlip(it, "$ACCOUNT:$comp"), "$ACCOUNT:$comp left-right flip") } }
            ModernCacheReader(File(LootKeyInterfaceImportTool.SOURCE_CACHE)).use { source ->
                TAB_SPRITES.forEach { (osrs, id) ->
                    val bytes = source.file(SPRITES, osrs, 0) ?: error("OSRS sprite $osrs missing")
                    val have = library.data(SPRITES, id, 0)
                    check(have == null || have.contentEquals(bytes)) { "sprite $id is already something else" }
                    if (have == null) mutations += CacheMutation(SPRITES, id, 0, bytes, "sprite osrs:$osrs (tabs_tall) -> 667:$id", expectedCurrentSha1 = null)
                }
            }
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO")
            return
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
