package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.File
import javax.imageio.ImageIO

/**
 * SUMMARY-TAB-2412 (owner 24-12 'onze drops en collection logg tab wordt vervangen met die van osrs', 'dat hele tab overnemen op de
 * plek van achievments completed komt de dropviewer', 'bij de 3 osrs tabs volgen ze allemaal het zelfde design', design
 * screens/SUMMARY-TAB-ontwerp-2412-v4.png 'akkkoord'): the OSRS Character Summary tab on our Drops & Collection Log tab, and the four
 * pages of the quest tab with the same background and title strip. Writes ONLY:
 *  - eleven sprites from data/art/summary-tab (made by work/summary-2412/art.py out of the OSRS 2686 sprites): the four boxes (OSRS
 *    tabs_etched_corner 3382-3385 + settings_tabs 2835-2839 put together as the OSRS client scales them), the icons account_icons
 *    3386-3390 on their 18 x 18 canvas, the Drop Viewer's looting bag (item 11941) in 18 x 18 and the tab icon
 *    achievement_diary_icons,9 (2276);
 *  - the three n108 backgrounds zz_ql_bg / zz_dm_main / zz_dm_points, 184 x 238 now with the same flat page colour around the frames;
 *  - interface 1182 exactly as [N108InterfaceImportTool.summary] (the old Drops & Collection Log components go);
 *  - the changed components of 1171 (tab tooltip + icon), 1173 (Quest List), 1172 (Deadman) and 1242 (Achievement Diaries).
 *
 * Usage: `CharacterSummaryTabCacheTool [--apply]` - both caches, one transaction pinned on the current bytes; a re-run with
 * everything in place is a no-op.
 */
object CharacterSummaryTabCacheTool {
    /** Free in both caches on 24-12 (highest sprite group 18376, the Deadman Points window); checked again by [main]. */
    const val SPRITE_BASE = 18400
    const val BOX_HALF_40 = SPRITE_BASE
    const val BOX_HALF_52 = SPRITE_BASE + 1
    const val BOX_FULL_26 = SPRITE_BASE + 2
    const val BOX_FULL_24 = SPRITE_BASE + 3
    const val TAB_ICON = SPRITE_BASE + 10

    val SPRITES = linkedMapOf(
        BOX_HALF_40 to "sum_box_half40", BOX_HALF_52 to "sum_box_half52", BOX_FULL_26 to "sum_box_full26", BOX_FULL_24 to "sum_box_full24",
        SPRITE_BASE + 4 to "sum_ic_combat", SPRITE_BASE + 5 to "sum_ic_total", SPRITE_BASE + 6 to "sum_ic_xp", SPRITE_BASE + 7 to "sum_ic_tasks",
        SPRITE_BASE + 8 to "sum_ic_log", SPRITE_BASE + 9 to "sum_ic_drops", TAB_ICON to "sum_ic_tab",
    )

    /** Expected sizes (a box draws 2 px past its OSRS height; the component boxes are exactly these). */
    val SIZES = mapOf(BOX_HALF_40 to (91 to 42), BOX_HALF_52 to (91 to 54), BOX_FULL_26 to (184 to 28), BOX_FULL_24 to (184 to 26))

    /** The n108 backgrounds this tool re-draws at their own ids. */
    val BACKGROUNDS = listOf("zz_ql_bg", "zz_dm_main", "zz_dm_points")

    /** SPELER-20261224-39: the Quest List frame behind the Achievement Diaries list (an n108 extra sprite, new in the cache). */
    const val DIARY_FRAME = "zz_ad_bg"

    val ART_DIR get() = RspsPaths.data("art/summary-tab")

    fun sprite(name: String): Int = SPRITES.entries.firstOrNull { it.value == name }?.key ?: error("sprite '$name' is not in the summary-tab art")

    fun box(full: Boolean, height: Int): Int =
        when {
            !full && height == 40 -> BOX_HALF_40
            !full && height == 52 -> BOX_HALF_52
            full && height == 26 -> BOX_FULL_26
            full && height == 24 -> BOX_FULL_24
            else -> error("no summary box ${if (full) "full" else "half"} x $height")
        }

    private const val SPRITE_INDEX = 8
    private const val INTERFACE_INDEX = 3
    private const val SCRIPT_INDEX = 12

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" }) { "Usage: CharacterSummaryTabCacheTool [--apply]" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val sha = { b: ByteArray? -> b?.let { CacheItemProbeTool.sha1(it) } }
        targets.forEach { path ->
            val cache = CacheLibrary(path)
            try {
                check(sha(cache.data(SCRIPT_INDEX, QuestGuideInterfaceImportTool.HOVER_SCRIPT, 0)) == CacheItemProbeTool.sha1(QuestGuideInterfaceImportTool.hoverScript())) {
                    "clientscript ${QuestGuideInterfaceImportTool.HOVER_SCRIPT} is not the hover script in $path"
                }
            } finally {
                cache.close()
            }
        }
        val n108 = N108InterfaceImportTool
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(targets.first())
        try {
            SPRITES.forEach { (id, name) ->
                val img = ImageIO.read(File("$ART_DIR/$name.png")) ?: error("missing $ART_DIR/$name.png")
                val want = SIZES[id] ?: (18 to 18)
                check(img.width to img.height == want) { "$name is ${img.width}x${img.height}, expected $want" }
                val bytes = StoreArtTool.encode(img)
                val now = library.data(SPRITE_INDEX, id, 0)
                if (now == null || !now.contentEquals(bytes)) {
                    check(now == null) { "sprite $id is already something else - pick new ids" }
                    mutations += CacheMutation(SPRITE_INDEX, id, 0, bytes, "sprite $name -> $id", expectedCurrentSha1 = null)
                }
            }
            BACKGROUNDS.forEach { name ->
                val id = n108.spriteId(name)
                val img = ImageIO.read(File("${n108.ART_DIR}/$name.png")) ?: error("missing ${n108.ART_DIR}/$name.png")
                check(img.width == n108.PAGE_W && img.height == n108.PAGE_H) { "$name is ${img.width}x${img.height}, expected ${n108.PAGE_W}x${n108.PAGE_H}" }
                check(n108.size(name).toList() == listOf(n108.PAGE_W, n108.PAGE_H)) { "manifest.json size of $name is not ${n108.PAGE_W}x${n108.PAGE_H}" }
                val bytes = StoreArtTool.encode(img)
                val now = requireNotNull(library.data(SPRITE_INDEX, id, 0)) { "n108 sprite $name ($id) missing" }
                if (!now.contentEquals(bytes)) mutations += CacheMutation(SPRITE_INDEX, id, 0, bytes, "n108 sprite $name -> $id (page background)", expectedCurrentSha1 = sha(now))
            }
            DIARY_FRAME.let { name ->
                val id = n108.spriteId(name)
                val img = ImageIO.read(File("${n108.EXTRA_DIR}/$name.png")) ?: error("missing ${n108.EXTRA_DIR}/$name.png")
                check(img.width == n108.PAGE_W && img.height == n108.PAGE_H) { "$name is ${img.width}x${img.height}, expected ${n108.PAGE_W}x${n108.PAGE_H}" }
                val bytes = StoreArtTool.encode(img)
                val now = library.data(SPRITE_INDEX, id, 0)
                if (now == null || !now.contentEquals(bytes)) {
                    check(now == null) { "sprite $id is already something else - pick a new id for $name" }
                    mutations += CacheMutation(SPRITE_INDEX, id, 0, bytes, "n108 extra sprite $name -> $id (Achievement Diaries frame)", expectedCurrentSha1 = null)
                }
            }
            val fonts = LootKeyInterfaceImportTool.fonts(library)
            // interface -> its components and whether components past the new layout are removed (only the replaced Summary panel).
            val screens = listOf(
                Triple(n108.CONTAINER, n108.container(fonts), false),
                Triple(n108.DROPS_LOG, n108.summary(fonts), true),
                Triple(n108.QUESTS, n108.quests(fonts), false),
                Triple(n108.DEADMAN, n108.deadman(fonts), false),
                Triple(n108.DIARIES, n108.diaries(fonts), false),
            )
            screens.forEach { (id, comps, shrink) ->
                val files = library.index(INTERFACE_INDEX).archive(id)?.fileIds()?.toList() ?: emptyList()
                check(files.isNotEmpty()) { "interface $id missing" }
                val extra = files.filter { it >= comps.size }
                check(shrink || extra.isEmpty()) { "interface $id has ${extra.size} components past this layout (${extra.take(5)}..): another tool changed it" }
                comps.forEach { c ->
                    val now = library.data(INTERFACE_INDEX, id, c.id)
                    val next = DeathsOfficeInterfaceImportTool.encode(c)
                    if (now == null || !now.contentEquals(next)) {
                        mutations += CacheMutation(INTERFACE_INDEX, id, c.id, next, "interface $id:${c.id} type=${c.type}", expectedCurrentSha1 = sha(now))
                    }
                }
                extra.forEach { f ->
                    mutations += CacheMutation(INTERFACE_INDEX, id, f, null, "interface $id:$f (old layout)", expectedCurrentSha1 = sha(library.data(INTERFACE_INDEX, id, f)))
                }
            }
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the Character Summary tab is already in place")
            return
        }
        val transaction = CacheTransaction(targets, mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("VERIFY_OK transaction=${result.transactionId} applied=${result.applied} journal=${result.journalDir}")
    }
}
