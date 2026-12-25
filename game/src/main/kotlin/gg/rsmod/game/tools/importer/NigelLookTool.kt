package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File
import javax.imageio.ImageIO

/**
 * REWARD-STORE-2512: what the owner reported about Nigel (OSRS npc 8390/8391) and his stores on 25-12, in one transaction.
 *
 *  - SPELER-20261225-3 'nigel heeft geen minimap icon': [MAP_SPRITE] = the OSRS icon (15 x 15, `data/cfg/dmm2/nigel-map-icon.png`), hung on
 *    both npcs with map element [MAP_ELEMENT] (npc opcode 142, like [StoreMapIconTool]).
 *  - SPELER-20261225-4 'rewards store heeft geen hover': OSRS 7144 gives every card cc_colour_swapper (over 0xb8a182, leave the normal
 *    colour), 7153 swaps the help icon ("menu_buttons,3" / ",2") and 7139 presses the stone buttons in. Same for the sigil store (1291).
 *    1205:[SELECTED_FRAME] is the orange outline of the selected card (7144: 0xff981f), a component of its own as in [SigilStoreWindowTool].
 *  - SPELER-20261225-6 'nigel kijkt je raar aan': he stood in the bare human stance (BAS 2532) although he holds a two-handed sword
 *    upright. [BAS] = the ready pose of OSRS seq 7053 (667: [READY]), also while he turns.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.NigelLookTool [--icon=<png>] [--apply]` (servers stopped; both caches).
 */
object NigelLookTool {
    const val REWARDS = 1205
    const val SIGILS = SigilStoreWindowTool.INTERFACE_ID
    const val SELECTED_FRAME = Dmm2WindowPort.INFO_FRAME_CLOSE + 1
    const val OVER = 0xb8a182
    const val NORMAL = 0x726551
    const val ORANGE = 0xff981f
    /** SCRIPT(component, sprite): if_setgraphic. */
    const val GRAPHIC_SCRIPT = 5488
    const val HELP_ICON_OUT = 9106
    const val HELP_ICON_IN = 9108

    const val MAP_SPRITE = 10002
    const val MAP_ELEMENT = 1269
    const val BAS = 2735
    const val READY = 15499
    const val WALK = 15498
    val NPCS = listOf(15316, 15317)

    /** The stone buttons (Buy/Sell 1, 5, 10, 50) and the first of their eight frame pieces. */
    val BUTTONS = (0 until 4).map { 26 + it to 156 + 9 * it }

    fun cards(iface: Int): List<Int> =
        if (iface == REWARDS) {
            (Dmm2WindowPort.REWARD_FIRST until Dmm2WindowPort.REWARD_INFO_TITLE step Dmm2WindowPort.REWARD_STRIDE).toList()
        } else {
            (0 until SigilStoreWindowTool.TILES).flatMap {
                listOf(
                    SigilStoreWindowTool.COMPACT_FIRST + it * SigilStoreWindowTool.COMPACT_STRIDE + SigilStoreWindowTool.CLICK,
                    SigilStoreWindowTool.EXPANDED_FIRST + it * SigilStoreWindowTool.EXPANDED_STRIDE + SigilStoreWindowTool.CLICK,
                )
            }
        }

    fun graphicScript(): ByteArray =
        ControlsSettingsInterfaceImportTool.Cs2().load(1).load(0).op(2105).ret().encode(intArgs = 2, intLocals = 2)

    /** Component -> (mouse over, mouse leave) of store window [iface]. */
    fun hooks(iface: Int): Map<Int, Pair<List<Int>, List<Int>>> {
        fun packed(component: Int) = (iface shl 16) or component
        val out = LinkedHashMap<Int, Pair<List<Int>, List<Int>>>()
        cards(iface).forEach {
            out[it] = listOf(AllSettingsData.SET_COLOUR_SCRIPT, packed(it), OVER) to listOf(AllSettingsData.SET_COLOUR_SCRIPT, packed(it), NORMAL)
        }
        out[12] = listOf(GRAPHIC_SCRIPT, packed(Dmm2WindowPort.HELP_ICON), HELP_ICON_IN) to
            listOf(GRAPHIC_SCRIPT, packed(Dmm2WindowPort.HELP_ICON), HELP_ICON_OUT)
        // StoneHover sets a backing and 8 pieces; these buttons have no backing, so its first slot repeats the first piece.
        fun stone(first: Int, sprite: Int): List<Int> {
            val sprites = (0 until 8).map { DeathsOfficeInterfaceImportTool.sprite(sprite + it) }
            return listOf(StoneHover.SCRIPT, packed(first)) + (0 until 8).map { packed(first + it) } + sprites.first() + sprites
        }
        BUTTONS.forEach { (layer, first) -> out[layer] = stone(first, StoneHover.STONE_IN) to stone(first, StoneHover.STONE_OUT) }
        return out
    }

    fun selectedFrame(): ByteArray {
        val r = Dmm2WindowPort.cardLayout(false, 0)[0]
        return OsrsInterfacePortTool.encode(
            OsrsInterfacePortTool.C(SELECTED_FRAME, 3, r.x, r.y, r.w, r.h, 38, 0, 0, 0, 0, true, colour = ORANGE), REWARDS)
    }

    fun bas(): ByteArray {
        fun s(v: Int) = byteArrayOf((v shr 8).toByte(), v.toByte())
        return byteArrayOf(38) + s(READY) + byteArrayOf(39) + s(READY) + byteArrayOf(1) + s(READY) + s(WALK) + byteArrayOf(0)
    }

    /** [npc] with its BAS (opcode 127) set to [BAS] and the map element at the end; the rest stays as it is. */
    fun npc(npc: ByteArray): ByteArray {
        val at = npc.indices.filter { it + 2 < npc.size && npc[it].toInt() == 127 && npc[it + 1] == 0x09.toByte() && npc[it + 2] == 0xe4.toByte() }
        val posed = if (at.isEmpty()) npc else npc.clone().also {
            check(at.size == 1) { "BAS 2532 found ${at.size} times" }
            it[at[0] + 1] = (BAS shr 8).toByte()
            it[at[0] + 2] = BAS.toByte()
        }
        return if (CasinoMinimapIconTool.appendedMapElement(posed) == MAP_ELEMENT) posed else CasinoMinimapIconTool.patched(posed, MAP_ELEMENT)
    }

    fun mapElement(ge: ByteArray): ByteArray =
        MansionMapIconTool.withCategory(ge.clone().also { it[1] = (MAP_SPRITE shr 8).toByte(); it[2] = MAP_SPRITE.toByte() }, 2601)

    private fun contains(bytes: ByteArray, script: Int, component: Int): Boolean {
        val want = byteArrayOf(0, 0, 0, (script shr 8).toByte(), script.toByte(), 0) + byteArrayOf((component shr 24).toByte(), (component shr 16).toByte(), (component shr 8).toByte(), component.toByte())
        return (0..bytes.size - want.size).any { at -> want.indices.all { bytes[at + it] == want[it] } }
    }

    fun mutations(library: CacheLibrary, icon: File): List<CacheMutation> {
        val out = ArrayList<CacheMutation>()
        fun put(index: Int, group: Int, file: Int, bytes: ByteArray, label: String, mustBeNew: Boolean = false) {
            val now = library.data(index, group, file)
            if (now != null && now.contentEquals(bytes)) return
            check(!mustBeNew || now == null) { "$label: $index/$group/$file is already something else" }
            out += CacheMutation(index, group, file, bytes, label, expectedCurrentSha1 = now?.let(CacheItemProbeTool::sha1))
        }
        put(12, GRAPHIC_SCRIPT, 0, graphicScript(), "clientscript $GRAPHIC_SCRIPT set graphic", true)
        checkNotNull(library.data(12, AllSettingsData.SET_COLOUR_SCRIPT, 0)) { "colour script missing" }
        checkNotNull(library.data(12, StoneHover.SCRIPT, 0)) { "stone script missing" }
        for (iface in listOf(REWARDS, SIGILS)) hooks(iface).forEach { (component, hook) ->
            val now = library.data(3, iface, component) ?: error("$iface:$component missing")
            if (contains(now, hook.first[0], hook.first[1])) return@forEach
            put(3, iface, component, GeHistoryInterfaceImportTool.withHoverHooks(now, hook.first, hook.second), "$iface:$component hover")
        }
        put(3, REWARDS, SELECTED_FRAME, selectedFrame(), "$REWARDS:$SELECTED_FRAME selected card", true)
        put(8, MAP_SPRITE, 0, StoreArtTool.encode(ImageIO.read(icon)), "Nigel map icon sprite", true)
        put(2, 36, MAP_ELEMENT, mapElement(library.data(2, 36, 637) ?: error("map element 637 missing")), "Nigel map element", true)
        put(2, 32, BAS, bas(), "Nigel ready pose", true)
        checkNotNull(library.data(20, READY ushr 7, READY and 127)) { "seq $READY missing" }
        NPCS.forEach { id -> put(18, id ushr 7, id and 127, npc(library.data(18, id ushr 7, id and 127) ?: error("npc $id missing")), "npc $id pose + map icon") }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val icon = File(args.firstOrNull { it.startsWith("--icon=") }?.substringAfter('=') ?: "../data/cfg/dmm2/nigel-map-icon.png")
        val targets = LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val mutations = try { mutations(library, icon) } finally { library.close() }
        println("PLAN ${mutations.size}: " + mutations.groupingBy { it.label.replace(Regex("[0-9]+ "), "").takeLast(28) }.eachCount())
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(targets = targets, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { errors.take(20).joinToString("\n") }
        println("PREFLIGHT ${plan.groupingBy { it.outcome }.eachCount()}")
        if ("--apply" !in args) return println("DRY RUN")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
