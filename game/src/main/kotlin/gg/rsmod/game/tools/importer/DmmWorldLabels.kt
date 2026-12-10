package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream

/**
 * TAB-SUMMONING-CLANCHAT (design v4, owner 10-12 'world 345 wordt dmm 345'): the world labels show the DMM star + 345.
 *  - Clan Chat member list (clientscript 1593): the 24x12 'RS' world badge (sprite 2173) becomes the 16x16 DMM star and the
 *    world number text becomes 345 (the member's real world id stays in the packet: the client compares it with its own world).
 *  - Friends List header (clientscript 4552): 'RuneScape <world>' becomes '<img=4>DMM 345' (name icon 4 = the star; the client
 *    appends it to name_icons, Sprites.DMM_STAR_GROUP).
 *  - Friends List rows: the server sends '<img=4>DMM 345' as the world name (UpdateFriendListEncoder).
 * Every replaced instruction is checked against its expected old value first, so a changed script refuses instead of breaking.
 */
object DmmWorldLabels {
    const val WORLD = 345
    const val FC_MEMBERS_SCRIPT = 1593
    const val FRIENDS_HEADER_SCRIPT = 4552
    const val RS_WORLD_BADGE = 2173
    const val INDEX_SCRIPTS = 12

    /** One CS2 instruction: [opcode] with its int or string operand. */
    data class Op(val opcode: Int, val int: Int? = null, val str: String? = null)

    private const val PUSH_INT = 0
    private const val PUSH_STRING = 3
    private const val ILOAD = 33

    fun fcMembers(star: Int): Map<Int, Pair<Op, Op>> = mapOf(
        312 to (Op(ILOAD, 20) to Op(PUSH_INT, WORLD)), // the text beside the badge: tostring(world) -> 345
        316 to (Op(ILOAD, 20) to Op(PUSH_INT, WORLD)), // 'World ' + world -> 'World 345'
        321 to (Op(PUSH_INT, 24) to Op(PUSH_INT, 16)), // text x = 2 + badge width + 2
        345 to (Op(PUSH_INT, RS_WORLD_BADGE) to Op(PUSH_INT, star)), // badge sprite -> DMM star
        347 to (Op(PUSH_INT, 24) to Op(PUSH_INT, 16)), // badge size 24x12 -> 16x16
        348 to (Op(PUSH_INT, 12) to Op(PUSH_INT, 16)),
        354 to (Op(PUSH_INT, 3) to Op(PUSH_INT, 0)), // badge y = row y + 3 -> + 0 (same centre line)
    )

    val FRIENDS_HEADER: Map<Int, Pair<Op, Op>> = mapOf(
        2 to (Op(PUSH_STRING, str = "RuneScape ") to Op(PUSH_STRING, str = "<img=4>DMM ")),
        3 to (Op(3318, 0) to Op(PUSH_INT, WORLD)), // own world id -> 345 (op4106 after it makes the string)
    )

    /** [current] with the instructions of [changes] replaced; refuses when an instruction is not its expected old value. */
    fun replace(current: ByteArray, scriptId: Int, changes: Map<Int, Pair<Op, Op>>): ByteArray {
        val decoded = ProductionTabClientScriptPatchTool.decode(current)
        fun op(i: Int) = decoded[i].let { Op(it.opcode, it.intOperand, it.stringOperand) }
        if (changes.all { (i, c) -> op(i) == c.second }) return current
        changes.forEach { (i, c) -> check(op(i) == c.first) { "clientscript $scriptId instruction $i is ${op(i)}, expected ${c.first}" } }
        val out = ByteArrayOutputStream()
        out.write(current, 0, decoded.first().start)
        decoded.forEachIndexed { i, ins ->
            val next = changes[i]?.second
            if (next == null) out.write(current, ins.start, ins.end - ins.start) else out.write(encode(next))
        }
        val tail = decoded.last().end
        out.write(current, tail, current.size - tail)
        val result = out.toByteArray()
        val check = ProductionTabClientScriptPatchTool.decode(result)
        check(check.size == decoded.size) { "clientscript $scriptId instruction count changed" }
        decoded.indices.forEach { i ->
            val expected = changes[i]?.second ?: op(i)
            check(check[i].let { Op(it.opcode, it.intOperand, it.stringOperand) } == expected) { "clientscript $scriptId instruction $i differs after patch" }
        }
        return result
    }

    private fun encode(op: Op): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(op.opcode ushr 8 and 0xFF)
        out.write(op.opcode and 0xFF)
        when {
            op.opcode == PUSH_STRING -> {
                out.write(requireNotNull(op.str).toByteArray(Charsets.ISO_8859_1))
                out.write(0)
            }
            op.opcode == 54 -> error("long operands are not supported")
            op.opcode >= 150 || op.opcode == 21 || op.opcode == 38 || op.opcode == 39 -> out.write(requireNotNull(op.int) and 0xFF)
            else -> requireNotNull(op.int).let { n -> listOf(24, 16, 8, 0).forEach { out.write(n ushr it and 0xFF) } }
        }
        return out.toByteArray()
    }

    /** The client loads this group as name icon 4 (Sprites.DMM_STAR_GROUP): both must stay the same id. */
    const val CLIENT_STAR_GROUP = 9554

    fun mutations(library: CacheLibrary, star: Int): List<CacheMutation> {
        check(star == CLIENT_STAR_GROUP) { "star sprite $star != client Sprites.DMM_STAR_GROUP $CLIENT_STAR_GROUP" }
        // 5449 (setup rank column, SetupRankColumn) is patched together with its rename in BottomTabRowTool: one mutation per group
        return listOf(FC_MEMBERS_SCRIPT to fcMembers(star), FRIENDS_HEADER_SCRIPT to FRIENDS_HEADER).mapNotNull { (id, changes) ->
            val now = requireNotNull(library.data(INDEX_SCRIPTS, id, 0)) { "clientscript $id missing" }
            val next = replace(now, id, changes)
            if (next.contentEquals(now)) null
            else CacheMutation(INDEX_SCRIPTS, id, 0, next, "clientscript $id: DMM star + $WORLD world label", expectedCurrentSha1 = CacheItemProbeTool.sha1(now))
        }
    }
}

/**
 * TAB-SUMMONING-CLANCHAT (design v4 'SETUP NIEUW: rang in de Rank-kolom'): in Clan Chat Setup (our OSRS 94 port, list script 5449)
 * the rank text of a friend row started at x 137 with width 131 and ran over the Name/Rank divider. It becomes the Rank column
 * (x 170, width 110, measured on the 10-12 testclient photo: divider at +170, scrollbar at +280), centred; the long
 * 'Not in Clan Chat' (rank 0 = friend without a rank) uses p12 like the design (b12 is 105 of the 110 px).
 */
object SetupRankColumn {
    const val SCRIPT = 5449
    private const val RANK_X = 330
    private const val RANK_WIDTH = 335
    private const val SHADOW_ARG = 342
    private const val SET_SHADOW = 343
    private const val FRIEND_INDEX_LOCAL = 3
    private const val CC_SETTEXTALIGN = 1114
    private const val CC_SETTEXTFONT = 1113
    private const val FRIEND_GETRANK = 3603
    private const val BRANCH_NOT = 7

    fun patch(current: ByteArray, p12: Int): ByteArray {
        val editor = ClientScriptEditor.decode(current)
        val code = editor.code
        if (code[RANK_X].opcode == 0 && code[RANK_X].int == 170 && code[RANK_WIDTH].int == 110) return current
        fun expect(i: Int, opcode: Int, int: Int) =
            check(code[i].opcode == opcode && code[i].int == int) { "clientscript $SCRIPT instruction $i is ${code[i]}, expected $opcode $int" }
        expect(RANK_X, 0, 137)
        expect(RANK_X + 4, 1000, 0) // cc_setposition
        expect(RANK_WIDTH, 0, 131)
        expect(RANK_WIDTH + 4, 1001, 0) // cc_setsize
        expect(SHADOW_ARG, 0, 1)
        expect(SET_SHADOW, 1115, 0)
        check(code[SET_SHADOW + 2].string == "Not in Friends Chat" || code[SET_SHADOW + 2].string == "Not in Clan Chat") {
            "clientscript $SCRIPT: no rank op list after the shadow"
        }
        code[RANK_X].int = 170
        code[RANK_WIDTH].int = 110
        val afterFont = code[SET_SHADOW + 1]
        editor.insert(SET_SHADOW + 1, listOf(
            ClientScriptEditor.Ins(0, 1), ClientScriptEditor.Ins(0, 0), ClientScriptEditor.Ins(0, 0), ClientScriptEditor.Ins(CC_SETTEXTALIGN),
            ClientScriptEditor.Ins(33, FRIEND_INDEX_LOCAL), ClientScriptEditor.Ins(FRIEND_GETRANK), ClientScriptEditor.Ins(0, 0),
            ClientScriptEditor.Ins(BRANCH_NOT, target = afterFont),
            ClientScriptEditor.Ins(0, p12), ClientScriptEditor.Ins(CC_SETTEXTFONT),
        ))
        return editor.encode()
    }
}
