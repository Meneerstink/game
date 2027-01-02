package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C
import java.io.File
import javax.imageio.ImageIO

/**
 * MEMBER-BENEFITS-2312 (owner 23-12, design screens/MEMBER-BENEFITS/voorstel-1.png approved): '78 Member Benefits' = OSRS interface 275
 * 'Membership Benefits' (openrs2 2686), opened from Account Management.
 *
 *  - Frame: clientscript 703 -> 711 (backing 297, corners 824..827, edges 820..823, divider 829 / 828 / 830, close 831, hover 832).
 *  - List: 2556 (five rows of 33 px, 10 px apart: backing 1040, b12 text at x 62, icon 42x33 at x 10, '+' 1738 at the right; mouse-over 2558
 *    = a white sheet at transparency 220 and the lighter '+' 1739; op 'View Benefits').
 *  - Opened row: 2563 (backing 1040, '-' 1740 / 1741 with op 'Close', title at 52,5, icon at 5,5, p12 white text 14 px a line, picture
 *    210x160 bottom right).
 *  - Button: 2560 / 2562 (208 the stone button, under the mouse 198 the pressed one), alone in the middle like for an OSRS member (2559).
 *
 * The server fills the five titles, texts, icons and pictures ([gg.rsmod.plugins.content.inter.gameframe.MemberBenefits]); as long as a reward is
 * not chosen the window shows [ICON_EMPTY] and [PICTURE_EMPTY].
 *
 * Account Management 1286: OSRS script 2503 turns the Bond Pouch button into 'View Benefits' (icon 2150) for an account without
 * membership. Ours always does (the Bond Pouch does not exist here): 1286:37 / 39 / 40 / 41.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.MemberBenefitsInterfaceTool [--apply]` (servers stopped; both caches, one
 * transaction; a re-run with everything in place writes nothing).
 */
object MemberBenefitsInterfaceTool {
    const val INTERFACE_ID = 1293
    const val REWARDS = 5

    /** New sprites: the OSRS ones this window needs that no earlier import brought, and our two empty pictures. */
    val OSRS_SPRITES = mapOf(832 to 18220, 1738 to 18221, 1739 to 18222, 1740 to 18223, 1741 to 18224, 2150 to 18225)
    const val ICON_EMPTY = 18226
    const val PICTURE_EMPTY = 18227

    /** The five rewards (SPELER-20270102-11), in the order of the window: icon of reward i = [FIRST_ART] + 2i, its picture one further. */
    const val FIRST_ART = 18420
    private val REWARD_ART = listOf("pets", "trinkets", "crown", "barrows", "tokens")
    private val ART = mapOf(ICON_EMPTY to "question.png", PICTURE_EMPTY to "picture.png") +
        REWARD_ART.flatMapIndexed { i, name -> listOf(FIRST_ART + 2 * i to "icon_$name.png", FIRST_ART + 2 * i + 1 to "picture_$name.png") }

    const val WINDOW = 1
    private const val FRAME = 2
    const val CLOSE = 16
    private const val CLOSE_NORMAL = 17
    private const val CLOSE_HOVER = 18
    const val LIST = 19
    private const val FIRST_ROW = 20
    private const val ROW_STRIDE = 8
    const val DETAIL = FIRST_ROW + REWARDS * ROW_STRIDE
    const val DETAIL_CLOSE = DETAIL + 2
    const val DETAIL_TITLE = DETAIL + 5
    const val DETAIL_ICON = DETAIL + 6
    const val DETAIL_TEXT = DETAIL + 7
    const val DETAIL_PICTURE = DETAIL + 8
    const val DETAIL_PICTURE_TEXT = DETAIL + 9
    const val UPGRADE = DETAIL + 10
    private const val UPGRADE_NORMAL = UPGRADE + 1
    private const val UPGRADE_HOVER = UPGRADE_NORMAL + 10
    const val UPGRADE_TEXT = UPGRADE_HOVER + 10
    const val COMPONENT_COUNT = UPGRADE_TEXT + 1

    /** Row [i]: the click layer; +1 backing, +2 mouse-over layer (+3 sheet, +4 lighter plus), +5 title, +6 icon, +7 plus. */
    fun row(i: Int) = FIRST_ROW + i * ROW_STRIDE

    fun rowTitle(i: Int) = row(i) + 5

    fun rowIcon(i: Int) = row(i) + 6

    private const val ORANGE = 0xff981f
    private const val WHITE = 0xffffff
    private const val PICTURE_GREY = 0xbeb4a0

    private fun hash(comp: Int) = INTERFACE_ID shl 16 or comp

    /** clientscript 5468: hide the first, show the second. */
    private fun swap(hide: Int, show: Int) = listOf(DmmStartLocationInterfaceImportTool.HOVER_SCRIPT, hash(hide), hash(show))

    /** Every component; [sprite] maps an OSRS sprite id to the local one. */
    fun components(fonts: LootKeyInterfaceImportTool.Fonts, sprite: (Int) -> Int): List<C> {
        val out = ArrayList<C>()
        fun layer(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0, hidden: Boolean = false,
                  ops: List<String> = emptyList(), opBase: String = "", over: List<Int> = emptyList(), leave: List<Int> = emptyList()) {
            out += C(id, 0, x, y, w, h, parent, wm, hm, xm, ym, hidden, ops = ops, opBase = opBase, mouseOver = over, mouseLeave = leave)
        }
        fun graphic(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, local: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0, tiling: Boolean = false) {
            out += C(id, 5, x, y, w, h, parent, wm, hm, xm, ym, false, sprite = local, tiling = tiling)
        }
        fun text(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, text: String, colour: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0,
                 ym: Int = 0, alignX: Int = 0, alignY: Int = 1, lineHeight: Int = 0) {
            out += C(id, 4, x, y, w, h, parent, wm, hm, xm, ym, false, font = font, text = text, lineHeight = lineHeight, alignX = alignX,
                alignY = alignY, shadow = true, colour = colour)
        }
        fun stone(first: Int, parent: Int, backing: Int, piece: Int) {
            graphic(first, 0, 0, 2, 2, parent, sprite(backing), 1, 1, 1, 1, tiling = true)
            graphic(first + 1, 0, 0, 9, 9, parent, sprite(piece), tiling = true)
            graphic(first + 2, 0, 0, 9, 9, parent, sprite(piece + 1), xm = 2, tiling = true)
            graphic(first + 3, 0, 0, 9, 9, parent, sprite(piece + 2), ym = 2, tiling = true)
            graphic(first + 4, 0, 0, 9, 9, parent, sprite(piece + 3), xm = 2, ym = 2, tiling = true)
            graphic(first + 5, 0, 9, 9, 18, parent, sprite(piece + 4), hm = 1, tiling = true)
            graphic(first + 6, 9, 0, 18, 9, parent, sprite(piece + 5), wm = 1, tiling = true)
            graphic(first + 7, 0, 9, 9, 18, parent, sprite(piece + 6), hm = 1, xm = 2, tiling = true)
            graphic(first + 8, 9, 0, 18, 9, parent, sprite(piece + 7), wm = 1, ym = 2, tiling = true)
        }
        layer(0, 0, 0, 0, 0, -1, 1, 1)
        layer(WINDOW, 0, 0, 488, 310, 0, xm = 1, ym = 1)
        // [proc,script711]
        graphic(FRAME, 1, 1, 2, 2, WINDOW, sprite(297), 1, 1, tiling = true)
        text(FRAME + 1, 6, 6, 12, 23, WINDOW, fonts.b12, "78 Member Benefits", ORANGE, wm = 1, alignX = 1)
        graphic(FRAME + 2, 0, 0, 32, 32, WINDOW, sprite(824), tiling = true)
        graphic(FRAME + 3, 0, 0, 32, 32, WINDOW, sprite(825), xm = 2, tiling = true)
        graphic(FRAME + 4, 0, 0, 32, 32, WINDOW, sprite(826), ym = 2, tiling = true)
        graphic(FRAME + 5, 0, 0, 32, 32, WINDOW, sprite(827), xm = 2, ym = 2, tiling = true)
        graphic(FRAME + 6, 32, -13, 64, 32, WINDOW, sprite(820), wm = 1, tiling = true)
        graphic(FRAME + 7, 32, 310 - 20, 64, 32, WINDOW, sprite(822), wm = 1, tiling = true)
        graphic(FRAME + 8, -13, 32, 32, 64, WINDOW, sprite(821), hm = 1, tiling = true)
        graphic(FRAME + 9, 488 - 20, 32, 32, 64, WINDOW, sprite(823), hm = 1, tiling = true)
        graphic(FRAME + 10, 0, 17, 32, 32, WINDOW, sprite(829), tiling = true)
        graphic(FRAME + 11, 0, 17, 32, 32, WINDOW, sprite(830), xm = 2, tiling = true)
        graphic(FRAME + 12, 11, 15, 22, 32, WINDOW, sprite(828), wm = 1, tiling = true)
        // FRAME + 13 stays free for a bond line; an empty hidden layer keeps the ids closed.
        layer(FRAME + 13, 0, 0, 0, 0, WINDOW, hidden = true)
        layer(CLOSE, 488 - 26, 10, 16, 16, WINDOW, ops = listOf("Close"), over = swap(CLOSE_NORMAL, CLOSE_HOVER), leave = swap(CLOSE_HOVER, CLOSE_NORMAL))
        graphic(CLOSE_NORMAL, 0, 0, 16, 16, CLOSE, sprite(831))
        out += C(CLOSE_HOVER, 5, 0, 0, 16, 16, CLOSE, 0, 0, 0, 0, true, sprite = sprite(832))
        // 275:3 / 7 / 8: 454 x 205 at 17, 45.
        layer(LIST, 17, 45, 454, 205, WINDOW)
        for (i in 0 until REWARDS) {
            val r = row(i)
            layer(r, 0, i * 43, 454, 33, LIST, ops = listOf("View"), opBase = "<col=ff9040>Benefits</col>", over = swap(r + 7, r + 2), leave = swap(r + 2, r + 7))
            graphic(r + 1, 0, 0, 0, 0, r, sprite(1040), 1, 1, tiling = true)
            layer(r + 2, 0, 0, 0, 0, r, 1, 1, hidden = true)
            out += C(r + 3, 3, 0, 0, 0, 0, r + 2, 1, 1, 0, 0, false, colour = WHITE, filled = true, opacity = 220)
            graphic(r + 4, 5, 5, 24, 23, r + 2, sprite(1739), xm = 2)
            text(r + 5, 62, 0, 62 + 34, 33, r, fonts.b12, "Reward ${i + 1}", ORANGE, wm = 1)
            graphic(r + 6, 10, 0, 42, 33, r, ICON_EMPTY)
            graphic(r + 7, 5, 5, 24, 23, r, sprite(1738), xm = 2)
        }
        layer(DETAIL, 17, 45, 454, 205, WINDOW, hidden = true)
        graphic(DETAIL + 1, 0, 0, 0, 0, DETAIL, sprite(1040), 1, 1, 1, 1, tiling = true)
        layer(DETAIL_CLOSE, 5, 5, 24, 23, DETAIL, xm = 2, ops = listOf("Close"), over = swap(DETAIL + 3, DETAIL + 4), leave = swap(DETAIL + 4, DETAIL + 3))
        graphic(DETAIL + 3, 0, 0, 24, 23, DETAIL_CLOSE, sprite(1740))
        out += C(DETAIL + 4, 5, 0, 0, 24, 23, DETAIL_CLOSE, 0, 0, 0, 0, true, sprite = sprite(1741))
        text(DETAIL_TITLE, 52, 5, 52 + 34, 33, DETAIL, fonts.b12, "Reward 1", ORANGE, wm = 1)
        graphic(DETAIL_ICON, 5, 5, 42, 33, DETAIL, ICON_EMPTY)
        text(DETAIL_TEXT, 5, 5, 225, 160, DETAIL, fonts.p12, "", WHITE, wm = 1, ym = 2, alignX = 1, lineHeight = 14)
        graphic(DETAIL_PICTURE, 5, 5, 210, 160, DETAIL, PICTURE_EMPTY, xm = 2, ym = 2)
        text(DETAIL_PICTURE_TEXT, 5, 5, 210, 160, DETAIL, fonts.p12, "Picture of the reward", PICTURE_GREY, xm = 2, ym = 2, alignX = 1)
        // 275:5 in 275:4 (35 px high at the bottom of the content), centred by 2559.
        layer(UPGRADE, 0, 15, 222, 35, WINDOW, xm = 1, ym = 2, ops = listOf("Upgrade Now"), over = swap(UPGRADE_NORMAL, UPGRADE_HOVER),
            leave = swap(UPGRADE_HOVER, UPGRADE_NORMAL))
        layer(UPGRADE_NORMAL, 0, 0, 0, 0, UPGRADE, 1, 1)
        stone(UPGRADE_NORMAL + 1, UPGRADE_NORMAL, 1040, 929)
        layer(UPGRADE_HOVER, 0, 0, 0, 0, UPGRADE, 1, 1, hidden = true)
        stone(UPGRADE_HOVER + 1, UPGRADE_HOVER, 897, 921)
        text(UPGRADE_TEXT, 0, 0, 0, 0, UPGRADE, fonts.p12, "Upgrade Now", ORANGE, 1, 1, 1, 1, alignX = 1)
        require(out.map { it.id } == (0 until COMPONENT_COUNT).toList()) { "component ids must be 0..${COMPONENT_COUNT - 1} in order" }
        return out
    }

    /** OSRS sprite -> local id: [OSRS_SPRITES], else the id an earlier OsrsInterfacePortTool run gave it (data/cfg/osrsui/interfaces.tsv). */
    fun spriteMap(): (Int) -> Int {
        val earlier = File(RspsPaths.data("cfg/osrsui/interfaces.tsv")).readLines().map { it.split('\t') }
            .filter { it[0] == "sprite" }.associate { it[1].toInt() to it[2].trim().toInt() }
        return { osrs -> OSRS_SPRITES[osrs] ?: earlier[osrs] ?: error("OSRS sprite $osrs has no local id") }
    }

    fun mutations(library: CacheLibrary, source: ModernCacheReader): List<CacheMutation> {
        val interfaces = BottomTabRowTool.INDEX_INTERFACES
        val sprites = BottomTabRowTool.INDEX_SPRITES
        val out = ArrayList<CacheMutation>()
        fun sha(b: ByteArray?) = b?.let { CacheItemProbeTool.sha1(it) }
        val script = DmmStartLocationInterfaceImportTool.HOVER_SCRIPT
        check(library.data(BottomTabRowTool.INDEX_SCRIPTS, script, 0)?.contentEquals(DmmStartLocationInterfaceImportTool.hoverScript()) == true) {
            "clientscript $script is not the hide / show script"
        }
        fun sprite(id: Int, bytes: ByteArray, label: String) {
            val have = library.data(sprites, id, 0)
            check(have == null || have.contentEquals(bytes)) { "sprite $id is already something else" }
            if (have == null) out += CacheMutation(sprites, id, 0, bytes, "sprite $label -> $id", expectedCurrentSha1 = null)
        }
        OSRS_SPRITES.forEach { (osrs, id) -> sprite(id, source.file(sprites, osrs, 0) ?: error("OSRS sprite $osrs missing"), "osrs:$osrs") }
        ART.forEach { (id, name) -> sprite(id, StoreArtTool.encode(ImageIO.read(File(RspsPaths.data("art/member-benefits/$name")))), name) }
        val fonts = LootKeyInterfaceImportTool.fonts(library)
        val have = library.index(interfaces).archive(INTERFACE_ID)?.fileIds()?.toList().orEmpty()
        check(have.isEmpty() || have.size == COMPONENT_COUNT) { "interface $INTERFACE_ID already holds ${have.size} other components" }
        components(fonts, spriteMap()).forEach { c ->
            val bytes = OsrsInterfacePortTool.encode(c, INTERFACE_ID)
            val now = library.data(interfaces, INTERFACE_ID, c.id)
            if (now == null || !now.contentEquals(bytes)) {
                out += CacheMutation(interfaces, INTERFACE_ID, c.id, bytes, "interface $INTERFACE_ID:${c.id} type=${c.type}", expectedCurrentSha1 = sha(now))
            }
        }
        // Account Management: the Bond Pouch button becomes View Benefits.
        val group = AccountLogoutInterfaces.group()
        val iface = AccountLogoutInterfaces.ACCOUNT
        val before = AccountLogoutInterfaces.account(fonts, BottomTabRowTool::sprite, group, benefits = false).associateBy { it.id }
        val after = AccountLogoutInterfaces.account(fonts, BottomTabRowTool::sprite, group).associateBy { it.id }
        AccountLogoutInterfaces.BENEFITS_PARTS.forEach { comp ->
            val now = library.data(interfaces, iface, comp) ?: error("$iface:$comp missing")
            val next = OsrsInterfacePortTool.encode(after.getValue(comp), iface)
            if (now.contentEquals(next)) return@forEach
            check(now.contentEquals(OsrsInterfacePortTool.encode(before.getValue(comp), iface))) { "$iface:$comp is not the Bond Pouch button any more - look before you write" }
            out += CacheMutation(interfaces, iface, comp, next, "$iface:$comp View Benefits", expectedCurrentSha1 = sha(now))
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val mutations =
            try {
                ModernCacheReader(File(LootKeyInterfaceImportTool.SOURCE_CACHE)).use { mutations(library, it) }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: 78 Member Benefits is already in place")
            return
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) {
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
