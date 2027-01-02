package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.FollowerDetailsWidgets as W
import java.io.File
import javax.imageio.ImageIO

/**
 * SPELER-20270102-16 (owner 2-1-2027 'akkoord !', screens/GOEDGEKEURD-KIST-SUMTAB-0201-D.png and -E.png) - layout v5: round orbs stand on the two
 * bars and the blue bar is the special. What is below is layout v4, on which it stands.
 *
 * FOLLOWER-DETAILS-TAB-2612 - layout v4 of interface 662 (Follower Details), EXACTLY the owner's approved design of 26-12
 * (register/naslag/GOEDGEKEURDE-ONTWERPEN.txt FOLLOWER-DETAILS-TAB-2612, register/bugs/FOLLOWER-DETAILS-TAB-notities/
 * ONTWERP-GOEDGEKEURD-2612.png), 'dit is origineel zo wil ik t precies met alleen die 2 balkjes':
 *  (A) the original 662 of the clean 667 cache, components 0-75; the ones this server changed since ship in resources/follower662_old;
 *  (B) added: two upright bars, HP and combat level, with the heart / wolf icon above and the number below;
 *  (C) to make room the four stone buttons stand at x 13 and 55 (was 23 and 76) and the divider 8 px to the right. Nothing else moves.
 * The time (43) keeps its place, font and colour but is a plain text the server writes: the original countdown knows half minutes only.
 */
object FollowerDetailsLayoutTool {
    private const val PANEL = 662
    private const val SPECIAL_SCRIPT = 606
    private const val SMALL = 494
    private const val VALUE = 0xffb746 // the numbers under the bars
    private const val ORIGINAL_TEXT = 0xc4b074 // the original tab's time and points
    private const val FRAME = 0x211810

    const val EMPTY_BAR = 19
    const val LEFT_X = 13
    const val RIGHT_X = 55
    const val HP_CENTRE = 107
    const val SPECIAL_CENTRE = 131
    const val BAR_Y = 191

    /** The pictures of the orbs (data/art/follower-tab) and their sprites. */
    private const val INDEX_SPRITES = 8
    val ART = linkedMapOf(18430 to "orb_hp", 18431 to "orb_special", 18432 to "orb_ready", 18433 to "tick")
    private val sprites = ART.entries.associate { it.value to it.key }

    private fun sprite(name: String): Int = sprites.getValue(name)

    fun art(id: Int): ByteArray = CharacterCreatorInterfaceTool.encodeExact(ImageIO.read(File(RspsPaths.data("art/follower-tab/${ART.getValue(id)}.png"))))

    /** The original 662 component [id], or null where this server never changed it. */
    fun old(id: Int): ByteArray? = javaClass.getResourceAsStream("/follower662_old/$id.bin")?.use { it.readBytes() }

    fun oldScript(): ByteArray = requireNotNull(javaClass.getResourceAsStream("/follower662_old/script606.bin")).use { it.readBytes() }

    fun components(current: Map<Int, ByteArray>): Map<Int, ByteArray> {
        val base = (0..75).associateWith { id -> old(id) ?: current.getValue(id) }
        val edited = linkedMapOf<Int, ByteArray>()
        // Every original component goes back first; the edits below overwrite some of them.
        base.forEach { (id, bytes) -> if (current[id]?.contentEquals(bytes) != true) edited[id] = bytes }

        fun put(
            id: Int, type: Int, x: Int, y: Int, w: Int, h: Int, parent: Int,
            sprite: Int = -1, colour: Int = 0, hidden: Boolean = false,
        ) {
            edited[id] = OsrsInterfacePortTool.encode(
                OsrsInterfacePortTool.C(
                    id, type, x, y, w, h, parent, 0, 0, 0, 0, hidden,
                    sprite = sprite, font = SMALL, alignX = 1, alignY = 1, shadow = true, colour = colour, filled = type == 3,
                ),
            )
        }

        fun shift(id: Int, dx: Int) {
            val b = edited[id] ?: base.getValue(id)
            check(InterfaceGeometryTool.modes(b).all { it == 0 }) { "Relative geometry on $PANEL:$id" }
            edited[id] = InterfaceGeometryTool.patch(b, InterfaceGeometryTool.Box(InterfaceGeometryTool.read(b).toList()[0] + dx, null, null, null))
        }

        fun hide(id: Int) {
            val b = (edited[id] ?: base.getValue(id)).copyOf()
            val flags = InterfaceGeometryTool.geometryOffset(b) + 14
            b[flags] = (b[flags].toInt() or 1).toByte()
            edited[id] = b
        }

        // (C) room for the bars: Take BoB / Call, Renew / Dismiss (each with its icon) and the divider.
        for (id in listOf(67, 68, 49, 50)) shift(id, LEFT_X - 23)
        for (id in listOf(69, 70, 51, 52)) shift(id, RIGHT_X - 76)
        for (id in listOf(13, 14)) shift(id, 8)
        // The 2011 growth / hunger icons lie on the hourglass and the points; a pet here neither grows nor eats.
        for (id in listOf(44, 47)) hide(id)
        // The empty part of the SPECIAL MOVE bar is dark, as the empty part of the bars below; it was a light grey model.
        put(EMPTY_BAR, 3, 2, 0, 144, 13, 17, colour = 0x261e16)
        put(W.TIME, 4, 146, 196, 32, 15, W.FAMILIAR_LAYER, colour = ORIGINAL_TEXT)

        // (B) the bars: 8 px wide = 2 px frame + a 4 px clip layer whose fill the server moves down.
        put(W.METRICS, 0, 0, 0, 190, 261, W.FAMILIAR_LAYER, hidden = true)

        fun bar(frame: Int, clip: Int, fill: Int, text: Int, centre: Int, colour: Int) {
            put(frame, 3, centre - 4, BAR_Y, 8, W.V5_BAR_HEIGHT + 6, W.METRICS, colour = FRAME) // its top is under the orb
            put(clip, 0, centre - 2, BAR_Y + 4, 4, W.V5_BAR_HEIGHT, W.METRICS)
            put(fill, 3, 0, W.V5_BAR_HEIGHT, 4, W.V5_BAR_HEIGHT, clip, colour = colour)
            put(text, 4, centre - 20, 240, 40, 15, W.METRICS, colour = VALUE)
        }
        bar(82, 83, W.HP_FILL, W.HP, HP_CENTRE, 0xb9130b)
        bar(84, 85, W.SPECIAL_FILL, W.COMBAT_LEVEL, SPECIAL_CENTRE, 0x1f8fd0)
        put(W.READY_FILL, 3, 0, W.V5_BAR_HEIGHT, 4, W.V5_BAR_HEIGHT, 85, colour = 0x3cc8ff, hidden = true)
        put(W.ORB_HP, 5, HP_CENTRE - 11, 171, 22, 22, W.METRICS, sprite = sprite("orb_hp"))
        put(W.ORB_SPECIAL, 5, SPECIAL_CENTRE - 11, 171, 22, 22, W.METRICS, sprite = sprite("orb_special"))
        put(W.ORB_READY, 5, SPECIAL_CENTRE - 18, 164, 36, 36, W.METRICS, sprite = sprite("orb_ready"), hidden = true) // the gold light is round it
        put(W.TICK, 5, SPECIAL_CENTRE - 6, 243, 13, 12, W.METRICS, sprite = sprite("tick"), hidden = true)

        // What v3 and v4 added and v5 does not use (corner art, dark layers, the two small icons); V5 itself is the layout's marker.
        for (id in listOf(W.SPECIAL_POINTS, 80, 81, 87, 89) + (W.READY_FILL + 1..W.V5)) put(id, 3, 0, 0, 0, 0, W.METRICS, hidden = true)
        return edited
    }

    /** 606 builds both special targets; the tab is the original one, so the original script (panel child 36 high) stays. */
    fun specialScript(): ByteArray = oldScript()

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" || it.startsWith("--dump=") }) { "Usage: FollowerDetailsLayoutTool [--dump=<dir>] [--apply]" }
        val targets = OsrsItemImportTool.TARGETS
        val cache = CacheLibrary(targets.first())
        val changes = try {
            val current = cache.index(3).archive(PANEL)!!.fileIds().associateWith { requireNotNull(cache.data(3, PANEL, it)) }
            val wanted = components(current)
            args.firstOrNull { it.startsWith("--dump=") }?.substringAfter('=')?.let { dir ->
                File(dir).mkdirs()
                (current + wanted).forEach { (id, b) -> File(dir, "$id.bin").writeBytes(b) }
                println("DUMPED ${current.size + (wanted.keys - current.keys).size} files to $dir")
            }
            val edits = wanted.filter { (id, b) -> current[id]?.contentEquals(b) != true }.map { (id, bytes) ->
                CacheMutation(3, PANEL, id, bytes, "Follower Details v5 $PANEL:$id", current[id]?.let(CacheItemProbeTool::sha1))
            }
            val script = requireNotNull(cache.data(12, SPECIAL_SCRIPT, 0))
            val pictures = ART.keys.mapNotNull { id ->
                val old = cache.index(INDEX_SPRITES).archive(id)?.let { cache.data(INDEX_SPRITES, id, 0) }
                val bytes = art(id)
                if (old?.contentEquals(bytes) == true) null else CacheMutation(INDEX_SPRITES, id, 0, bytes, "Follower Details ${ART[id]}", old?.let(CacheItemProbeTool::sha1))
            }
            pictures + edits + if (script.contentEquals(specialScript())) emptyList() else listOf(
                CacheMutation(12, SPECIAL_SCRIPT, 0, specialScript(), "Follower Details special target (old)", CacheItemProbeTool.sha1(script)),
            )
        } finally {
            cache.close()
        }
        val transaction = CacheTransaction(targets, changes)
        val preflight = transaction.preflight()
        preflight.forEach { println(it) }
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) {
            println("DRY_RUN_OK ${changes.size} changes, no cache writes")
            return
        }
        val result = transaction.apply(preflight)
        check(transaction.verify().isEmpty()) { "verify failed: ${transaction.journalDir}" }
        println("APPLIED ${result.applied} skipped=${result.skipped} journal=${transaction.journalDir}")
    }
}
