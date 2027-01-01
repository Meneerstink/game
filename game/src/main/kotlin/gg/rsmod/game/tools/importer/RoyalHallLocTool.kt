package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * Raised copies of two roof locs for the Grand Exchange Royal Hall's tall hip roof (owner 2026-09-25: "het gebouw ziet er
 * niet echt uit als een paleis", "please dont stop untill its perfet").
 *
 * The Legends' Guild slate roof piece 41409 rises 70 (old model units) across one tile, and the client stacks roof rings
 * on higher levels, but a map square has only four. The hall's roof needs five slate rings, so rings 2-5 are copies of
 * 41409 whose vertical offset (loc opcode 71) lifts them onto the ring below: all five stand on level 3 (the hall has two
 * upper storeys since 2026-09-27), ring 2 lifted [RING2_LIFT], ring k another 70 * (k - 2). The small glass lantern on top is a copy of the glass roof piece 47841 lifted onto ring 5.
 * Nothing else about the definitions changes (models, shapes, recolours, no options), so they look and behave like the
 * originals. The hall's fountain is a byte-exact copy of the Grand Exchange fountain 47150 (owner 2026-09-25: the hall
 * moved onto the exchange's centre, where the owner's own world edit removes 47150 from that tile). Appended as new loc
 * ids after the last one in the cache; one [CacheTransaction] over both production caches, idempotent.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.RoyalHallLocTool plan|apply`
 */
object RoyalHallLocTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private const val LOC_INDEX = 16

    const val SLATE = 41409
    const val GLASS = 47841
    const val FOUNTAIN = 47150

    /** The slate piece's own opcode-71 value; the rings above add their lift to it. */
    private const val SLATE_BASE_OFFSET = -6
    private const val SLATE_RISE = 70

    /**
     * The roof stands on level 3 since the hall's second upper storey (owner 2026-09-27: "bouw een extra verdieping"; level 2
     * is that storey now). Ring 1 is 62773 itself on level 3; ring 2 used to be 62773 one level higher, on level 3's 72-unit
     * step above level 2 (RoyalHallMapTool.STOREY_STEPS then 30, 30, 9). With every storey 240 high there is no such step
     * left, so ring 2 is a copy lifted by that step and every ring above it lifts by it as well: the roof keeps its shape.
     */
    private const val RING2_LIFT = 72

    /** Glass slope faces start 16 above the loc; the lantern's base meets the top of ring 5 (216 + 70 above ring 2). */
    private const val GLASS_OFFSET = -(3 * SLATE_RISE + SLATE_RISE - SLATE_BASE_OFFSET - 16) - RING2_LIFT

    /** Ring 2 of the roof: the royal slate lifted by [RING2_LIFT] onto ring 1 (both on level 3). */
    const val ROOF_RING2 = 62900

    /** A copy of [source]; [offset] replaces its vertical offset (opcode 71), null keeps the definition byte-exact. */
    class Copy(val id: Int, val source: Int, val offset: Int?, val label: String)

    val COPIES =
        listOf(
            Copy(ROOF_RING2, SLATE, SLATE_BASE_OFFSET - RING2_LIFT, "Royal Hall roof ring 2 (slate 41409 raised 72, on level 3)"),
            Copy(62754, SLATE, SLATE_BASE_OFFSET - RING2_LIFT - SLATE_RISE, "Royal Hall roof ring 3 (slate 41409 raised 72 + 70)"),
            Copy(62755, SLATE, SLATE_BASE_OFFSET - RING2_LIFT - 2 * SLATE_RISE, "Royal Hall roof ring 4 (slate 41409 raised 72 + 140)"),
            Copy(62756, SLATE, SLATE_BASE_OFFSET - RING2_LIFT - 3 * SLATE_RISE, "Royal Hall roof ring 5 (slate 41409 raised 72 + 210)"),
            Copy(62757, GLASS, GLASS_OFFSET, "Royal Hall glass lantern (glass roof 47841 raised onto ring 5)"),
            Copy(62758, FOUNTAIN, null, "Royal Hall fountain (exact copy of the Grand Exchange fountain 47150)"),
        )

    /** A copy of loc [source] as [id], its definition bytes changed by [edit] (models and everything else kept). */
    class Variant(val id: Int, val source: Int, val label: String, val edit: (ByteArray) -> ByteArray)

    /** The gold "Large door" leaves 22435/22437 stand open in the hall's south doorway as scenery: their "Open" option goes. */
    /** [def] without its menu option(s) 30-34 wherever they stand (scenery doors that are never opened). */
    internal fun withoutOptions(def: ByteArray): ByteArray {
        var out = def
        for (op in 30..34) {
            // Options come early in these definitions; a tail opcode this walker cannot size means there are no more.
            val at = runCatching { opcodePosition(0, out, op) }.getOrDefault(-1)
            if (at < 0) continue
            var end = at + 1
            while (out[end] != 0.toByte()) end++
            out = out.copyOfRange(0, at) + out.copyOfRange(end + 1, out.size)
        }
        return out
    }

    private fun withoutLeadingOption(def: ByteArray): ByteArray {
        check(def[0] == 30.toByte()) { "expected the definition to start with option 1" }
        val end = def.indexOf(0.toByte())
        return def.copyOfRange(end + 1, def.size)
    }

    /** The white marble counter 37169 is 2 x 1; the hall's stall counters are 1 x 1, the same model at half length. */
    private fun halfCounter(def: ByteArray): ByteArray {
        check(def[0] == 14.toByte() && def[1] == 2.toByte()) { "expected sizeX 2 first" }
        return byteArrayOf(14, 1, 65, 0, 64) + def.copyOfRange(2, def.size)
    }

    /**
     * The Falador castle turret at 1.375x (model scale opcodes 65-67, 128 = 1x) for the hall's corner turrets. Since
     * 2026-09-26 the closed variant 43731 (model 47453): 43730 is open on one side where Falador's walls run into it, and
     * no rotation hides that at a corner, so the hall's towers could be seen through (owner: "the castle turrets can be see
     * through"). 43731 is round all the way, with a solid buttress on its east side (rotation 0) that runs along a wall.
     */
    const val TURRET_LOC = 43731

    /** The stone tones (hue 6) of the turret model 47453. */
    private val TURRET_STONE =
        listOf(0x1890, 0x1892, 0x1898, 0x1899, 0x189d, 0x189f, 0x18a1, 0x18a5, 0x18a8, 0x18a9, 0x18ab, 0x18ad, 0x18ae, 0x18b1, 0x18b2,
            0x18b3, 0x18b5, 0x18b8, 0x18bb, 0x18bd, 0x18bf, 0x18c1, 0x18c3, 0x18c7, 0x18cc, 0x18cd, 0x18cf, 0x18d4, 0x1923, 0x1a12)

    private fun grandTurret(def: ByteArray): ByteArray {
        check(listOf(65, 66, 67).none { opcodePosition(TURRET_LOC, def, it) >= 0 }) { "turret already scaled" }
        // 1.375 wide and 2.25 high: the owner chose towers that rise from the ground (C:/RSPS/foto/tower_designs.png, 3), in
        // dark granite (tower_colours.png e): every stone tone (hue 6) greyed at 0.55 of its lightness. At 1.75 high the
        // crown ended level with the parapet (plane 2, 480 + 129) and the roof edge ran across it (owner 2026-09-26: "de 4
        // towers lopen niet smooth door op het dak"); at 2.25 (453 x 2.25 = 1019) the parapet meets the shaft and the
        // crown stands clear above the roof's eaves. Owner 2026-09-27 ("hoektorens lopen door"): the hall has a second upper
        // storey and the parapet moved up 240 to level 3, so the towers are 2.75 high (1246): the same clearance above it.
        // Owner 2026-09-29 (option C of C:/RSPS/foto/mansion_verdieping2_hoogte.png): the second upper storey is 120 taller
        // (RoyalHallMapTool.STOREY_STEPS), so the towers rise 120 more: 386/128 x 453 = 1366. Owner 2026-10-02 ("het plafond van de
        // hele mansion is veel te laag ... behalve de bovenste"): the ground floor and the first upper storey are 360 high too,
        // so the parapet stands 240 higher again: 454/128 x 453 = 1606.
        val recolour = java.io.ByteArrayOutputStream()
        recolour.write(40)
        recolour.write(TURRET_STONE.size)
        TURRET_STONE.forEach { c ->
            val granite = (c and 0x7F) * 55 / 100
            recolour.write(byteArrayOf((c shr 8).toByte(), c.toByte(), (granite shr 8).toByte(), granite.toByte()))
        }
        return withModel(TURRET_LOC, byteArrayOf(65, 0, 176.toByte(), 66, 1, 198.toByte(), 67, 0, 176.toByte()) + recolour.toByteArray() + def, TURRET_MODEL, TURRET_MODEL_CLEAN)
    }

    /**
     * The Royal Hall's minimap and world-map icon: a 15 x 15 badge in the style of the game's own (black outline, round
     * ring) - a gold crown with red and pearl gems on 78 purple inside a gold ring. [ICON_ELEMENT] is a copy of the
     * Grand Exchange's MapElementType 637 showing [ICON_SPRITE]; [ICON_LOC] a copy of its invisible marker loc 27990
     * carrying [ICON_ELEMENT], placed on the hall's centre by RoyalHallMapTool.
     */
    const val ICON_SPRITE = 8193
    const val ICON_ELEMENT = 1107
    const val ICON_LOC = 62767
    private const val WORLD_MAP_INDEX = 23
    private const val STATIC_ELEMENTS = "main_staticelements"
    /** The Grand Exchange ring's centre on the world map (owner 2026-09-27 foto www.png: at 3164 the icon sat a tile west of it). */
    private const val ICON_TILE_X = 3165
    private const val ICON_TILE_Z = 3491
    private const val GE_ELEMENT = 637
    private const val GE_MARKER = 27990
    private const val SPRITE_INDEX = 8
    private const val CONFIG_INDEX = 2
    private const val MAP_ELEMENT_GROUP = 36

    private val ICON_ROWS =
        listOf(
            ".....KKKKK.....",
            "...KKGGGGGKK...",
            "..KGGPPPPPGGK..",
            ".KGPPPPPPPPPGK.",
            ".KGPPPPHPPPPGK.",
            "KGPPHPPGPPHPPGK",
            "KGPPGPGGGPGPPGK",
            "KGPPGGGGGGGPPGK",
            "KGPPGRGWGRGPPGK",
            "KGPPGGGGGGGPPGK",
            ".KGPDDDDDDDPGK.",
            ".KGPPPPPPPPPGK.",
            "..KGGPPPPPGGK..",
            "...KKGGGGGKK...",
            ".....KKKKK.....",
        )
    private val ICON_COLOURS =
        mapOf('K' to 0x0A0A0A, 'G' to 0xE8B830, 'H' to 0xFFE680, 'D' to 0x9C6B12, 'P' to 0x4E1F74, 'R' to 0xD0202A, 'W' to 0xF4F0E8)

    fun iconImage(): java.awt.image.BufferedImage {
        val image = java.awt.image.BufferedImage(15, 15, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        ICON_ROWS.forEachIndexed { y, row -> row.forEachIndexed { x, c -> ICON_COLOURS[c]?.let { image.setRGB(x, y, it or (0xFF shl 24)) } } }
        return image
    }

    /** [def] (a MapElementType, op 1 = u16 sprite first) showing [sprite]. */
    private fun withSprite(def: ByteArray, sprite: Int): ByteArray {
        check(def[0] == 1.toByte()) { "expected the sprite first" }
        return def.copyOf().also {
            it[1] = (sprite shr 8).toByte()
            it[2] = sprite.toByte()
        }
    }

    /** [def] (a marker LocType, op 107 = u16 map element first) carrying [element]. */
    private fun withElement(def: ByteArray, element: Int): ByteArray {
        check(def[0] == 107.toByte()) { "expected the map element first" }
        return def.copyOf().also {
            it[1] = (element shr 8).toByte()
            it[2] = element.toByte()
        }
    }

    /**
     * The 78 carpet: a sprite texture in the house colours replacing the Varrock Palace carpet's procedural gold texture
     * 106. Alternating royal purple diamonds framed by a gold lattice with dark-gold edges and a thin inner gold line, gold
     * studs where the lines cross and a four-pointed gold star in every diamond; 128 px with a 64 px period, so it tiles seamlessly. Its metrics are 106's
     * (same tiling, lighting and low-detail fallback) as a full-size, still texture with a purple average colour.
     */
    const val CARPET_SPRITE = 8194
    const val CARPET_TEXTURE = 1416
    private const val VARROCK_CARPET_TEXTURE = 106
    private const val SPRITE_TEXTURE_TEMPLATE = 40
    private const val TEXTURE_INDEX = 9
    private const val MATERIALS_INDEX = 26

    /** HSL16 royal purple (hue 48 of 64, saturation 4, lightness 36), the carpet's colour on low detail and far away. */
    private const val CARPET_AVERAGE_HSL = (48 shl 10) or (4 shl 7) or 36

    fun carpetImage(): java.awt.image.BufferedImage {
        val size = 128
        val period = 64
        val purple = 0x4A1C6E
        val purpleDeep = 0x3A1458
        val gold = 0xE0B040
        val goldLight = 0xF6D877
        val goldDark = 0x8C5E12
        val image = java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until size) for (x in 0 until size) {
            // Diagonal coordinates: lattice lines are x + y = k * period and x - y = k * period.
            val a = Math.floorMod(x + y, period)
            val b = Math.floorMod(x - y, period)
            val la = minOf(a, period - a)
            val lb = minOf(b, period - b)
            val line = minOf(la, lb)
            // Alternating diamonds (checkerboard in diagonal space).
            val parity = Math.floorMod(Math.floorDiv(x + y, period) + Math.floorDiv(x - y, period), 2)
            var rgb = if (parity == 0) purple else purpleDeep
            // Thin inner gold outline in every diamond.
            if (line in 10..11) rgb = goldDark
            // Lattice band: light core, gold, dark-gold rim.
            rgb = when {
                line <= 1 -> goldLight
                line <= 4 -> gold
                line <= 6 -> goldDark
                else -> rgb
            }
            // Studs where two lines cross.
            val cross = kotlin.math.hypot(la.toDouble(), lb.toDouble()) / Math.sqrt(2.0)
            if (cross <= 6.5) rgb = if (cross <= 4.5) (if (cross <= 2.0) goldLight else gold) else goldDark
            // Four-pointed star (points up, down, left and right) in each diamond's centre.
            val da = a - period / 2
            val db = b - period / 2
            val dx = kotlin.math.abs(da + db) / 2
            val dy = kotlin.math.abs(da - db) / 2
            if (dx + dy <= 13 && dx * dy <= 4) rgb = if (dx + dy <= 4) goldLight else gold
            image.setRGB(x, y, rgb or (0xFF shl 24))
        }
        return image
    }

    /**
     * [def] with the Varrock carpet texture replaced by the 78 carpet (loc opcode 41, texture pairs). The Varrock carpet's
     * texture is grey and its recolour (opcode 40) tints it gold; the 78 texture carries its own colours, so every recolour
     * target becomes a neutral grey 1.8x as light (the border stays relatively darker) and the texture shows true.
     */
    private fun with78Carpet(def: ByteArray): ByteArray {
        check(opcodePosition(15550, def, 41) < 0) { "carpet already retextured" }
        val out = def.copyOf()
        val at = opcodePosition(15550, out, 40)
        check(at >= 0) { "carpet has no recolour" }
        val pairs = out[at + 1].toInt() and 0xFF
        for (i in 0 until pairs) {
            val p = at + 2 + i * 4 + 2
            val hsl = ((out[p].toInt() and 0xFF) shl 8) or (out[p + 1].toInt() and 0xFF)
            val neutral = minOf(127, (hsl and 0x7F) * 9 / 5)
            out[p] = 0
            out[p + 1] = neutral.toByte()
        }
        return byteArrayOf(41, 1, 0, VARROCK_CARPET_TEXTURE.toByte(), (CARPET_TEXTURE shr 8).toByte(), CARPET_TEXTURE.toByte()) + out
    }

    /**
     * The royal roof: the Legends' Guild slate 41409 recoloured to deep royal-blue slate (its four slate tints, same
     * lightness) with gilded ridge beams (the wood faces 1710/1714/1718 tinted gold). Rings 3-5 ([COPIES]) derive from it.
     */
    // Hue 40 of 64, saturation 2, the slate's lightness x0.8: a deep, muted slate blue (hue 43 / saturation 3 came out
    // lavender in game, owner 2026-09-25 foto roof).
    // Owner 2026-09-26 chose the ivory roof (hue 8, saturation 1, lightness 100-76) from C:/RSPS/foto/roof_options.png.
    private val ROYAL_SLATE_TINTS = mapOf(0x201c to 0x20E4, 0x2014 to 0x20DC, 0x200c to 0x20D4, 0x2008 to 0x20CC)
    private val GILDED_RIDGE = listOf(0x1710 to 0x2396, 0x1714 to 0x239C, 0x1718 to 0x23A2)

    fun royalSlate(def: ByteArray): ByteArray = slateWith(def, ROYAL_SLATE_TINTS, GILDED_RIDGE)

    /** The slate [def] with its four slate tints mapped by [tints] and the ridge beams recoloured by [ridge]. */
    fun slateWith(def: ByteArray, tints: Map<Int, Int>, ridge: List<Pair<Int, Int>>): ByteArray {
        val at = opcodePosition(SLATE, def, 40)
        check(at >= 0) { "slate has no recolour" }
        val pairs = def[at + 1].toInt() and 0xFF
        val out = java.io.ByteArrayOutputStream()
        out.write(def, 0, at)
        out.write(40)
        out.write(pairs + ridge.size)
        for (i in 0 until pairs) {
            val p = at + 2 + i * 4
            val dst = ((def[p + 2].toInt() and 0xFF) shl 8) or (def[p + 3].toInt() and 0xFF)
            val royal = tints[dst] ?: error("unexpected slate tint ${dst.toString(16)}")
            out.write(def, p, 2)
            out.write(royal shr 8)
            out.write(royal and 0xFF)
        }
        ridge.forEach { (src, dst) ->
            out.write(src shr 8)
            out.write(src and 0xFF)
            out.write(dst shr 8)
            out.write(dst and 0xFF)
        }
        val rest = at + 2 + pairs * 4
        out.write(def, rest, def.size - rest)
        return out.toByteArray()
    }

    /**
     * The premium stall counter: the gold-trimmed counter 45238 at half length (1 x 1, model scale x 0.5) in white marble
     * and gold - its wood (63) and panel (73, 102) textures become the speckled white marble 254, the panel tints gold and
     * everything else near-white. It stays see-through (opcode 18), so npcs are talked to across it.
     */
    private val COUNTER_TINTS = listOf(0x238a to 0x23B2, 0x2123 to 0x23A8, 0x2196 to 0x0074, 0x219a to 0x0072, 0x219f to 0x0074, 0x2212 to 0x006E)

    private fun premiumCounter(def: ByteArray): ByteArray {
        check(def[2] == 14.toByte() && def[3] == 2.toByte()) { "expected sizeX 2 after the first opcode" }
        val out = java.io.ByteArrayOutputStream()
        out.write(byteArrayOf(65, 0, 64))
        out.write(byteArrayOf(41, 3, 0, 63, 0, 254.toByte(), 0, 73, 0, 254.toByte(), 0, 102, 0, 254.toByte()))
        out.write(40)
        out.write(COUNTER_TINTS.size)
        COUNTER_TINTS.forEach { (src, dst) -> out.write(byteArrayOf((src shr 8).toByte(), src.toByte(), (dst shr 8).toByte(), dst.toByte())) }
        out.write(def, 0, 3)
        out.write(1) // sizeX 1
        out.write(def, 4, def.size - 4)
        return out.toByteArray()
    }

    /**
     * The hall's fountain: the gold-rimmed Fountain of Heroes 36695 widened to 4 x 4 (x/z scale 1.75, height unchanged,
     * 220 units), so the upper floor (240 up) closes over it; the Grand Exchange fountain (611 high) would stick through it.
     */
    private fun grandFountain(def: ByteArray): ByteArray {
        val at = (0 until def.size - 3).first { def[it] == 14.toByte() && def[it + 1] == 2.toByte() && def[it + 2] == 15.toByte() && def[it + 3] == 2.toByte() }
        val out = def.copyOf()
        out[at + 1] = 4
        out[at + 3] = 4
        return byteArrayOf(65, 0, 224.toByte(), 66, 0, 128.toByte(), 67, 0, 224.toByte()) + out
    }

    /**
     * The corner turret's model (closed Falador castle turret 47453; 65427 was the open 47452) without the little guard
     * standing on its top platform: every
     * face within 45 units of the centre at or above the platform (height 320) except the flagpole (texture 91), its flag
     * (480) and the platform floor (505) is collapsed to a point. Owner 2026-09-25: "on the round corner things i see a
     * minitaure npcs".
     */
    const val TURRET_MODEL = 47453
    const val TURRET_MODEL_CLEAN = 65426

    /**
     * The mesh uses complex texture mappings, which [Rev667ModelEncoder] cannot write, so only its vertex section is
     * rebuilt (client `Mesh.decodeNew` layout): every vertex used only by guard faces moves onto one point on the platform,
     * collapsing those faces, and all other bytes (faces, colours, textures, labels, mappings) are copied unchanged.
     * Returns the new mesh and the number of guard faces.
     */
    fun turretWithoutGuard(data: ByteArray): Pair<ByteArray, Int> {
        fun u8(p: Int) = data[p].toInt() and 0xFF
        fun u16(p: Int) = (u8(p) shl 8) or u8(p + 1)
        val t = data.size - 23
        val vertexCount = u16(t)
        val faceCount = u16(t + 2)
        val texSpaceCount = u8(t + 4)
        val flags = u8(t + 5)
        check(flags and 0x1 == 0 && flags and 0x8 == 0) { "unexpected mesh flags $flags" }
        val priorityFlag = u8(t + 6)
        val faceAlphaFlag = u8(t + 7)
        val faceGroupFlag = u8(t + 8)
        val faceTextureFlag = u8(t + 9)
        val vertexLabelFlag = u8(t + 10)
        val lenX = u16(t + 11)
        val lenY = u16(t + 13)
        val lenZ = u16(t + 15)
        val faceDataSize = u16(t + 17)
        val texSpaceSize = u16(t + 19)
        var ptr = texSpaceCount
        val vertexFlagsPtr = ptr
        ptr += vertexCount
        val faceTypePtr = ptr
        ptr += faceCount
        if (priorityFlag == 255) ptr += faceCount
        if (faceGroupFlag == 1) ptr += faceCount
        if (vertexLabelFlag == 1) ptr += vertexCount
        if (faceAlphaFlag == 1) ptr += faceCount
        val faceDataPtr = ptr
        ptr += faceDataSize
        val faceTexturePtr = ptr
        if (faceTextureFlag == 1) ptr += faceCount * 2
        ptr += texSpaceSize
        ptr += faceCount * 2
        val vertexXPtr = ptr
        val restPtr = vertexXPtr + lenX + lenY + lenZ

        class Reader(var p: Int) {
            fun smart(): Int {
                val v = u8(p)
                return if (v < 128) { p++; v - 64 } else { val r = u16(p) - 49152; p += 2; r }
            }
        }
        val xs = IntArray(vertexCount)
        val ys = IntArray(vertexCount)
        val zs = IntArray(vertexCount)
        val rx = Reader(vertexXPtr)
        val ry = Reader(vertexXPtr + lenX)
        val rz = Reader(vertexXPtr + lenX + lenY)
        var cx = 0
        var cy = 0
        var cz = 0
        for (i in 0 until vertexCount) {
            val mask = u8(vertexFlagsPtr + i)
            if (mask and 1 != 0) cx += rx.smart()
            if (mask and 2 != 0) cy += ry.smart()
            if (mask and 4 != 0) cz += rz.smart()
            xs[i] = cx
            ys[i] = cy
            zs[i] = cz
        }
        check(rx.p == vertexXPtr + lenX && ry.p == vertexXPtr + lenX + lenY && rz.p == restPtr) { "vertex streams did not line up" }

        val fr = Reader(faceDataPtr)
        val faces = Array(faceCount) { IntArray(3) }
        var a = 0
        var b = 0
        var c = 0
        var last = 0
        for (i in 0 until faceCount) {
            when (u8(faceTypePtr + i)) {
                1 -> { a = fr.smart() + last; b = fr.smart() + a; c = fr.smart() + b; last = c }
                2 -> { b = c; c = fr.smart() + last; last = c }
                3 -> { a = c; c = fr.smart() + last; last = c }
                4 -> { val pa = a; a = b; b = pa; c = fr.smart() + last; last = c }
                else -> error("face type")
            }
            faces[i][0] = a
            faces[i][1] = b
            faces[i][2] = c
        }
        val keep = setOf(91, 480, 505)
        val guard = BooleanArray(faceCount)
        for (f in 0 until faceCount) {
            val (fa, fb, fc) = faces[f].let { Triple(it[0], it[1], it[2]) }
            val y = -(ys[fa] + ys[fb] + ys[fc]) / 3.0
            val x = (xs[fa] + xs[fb] + xs[fc]) / 3.0
            val z = (zs[fa] + zs[fb] + zs[fc]) / 3.0
            val tex = if (faceTextureFlag == 1) u16(faceTexturePtr + f * 2) - 1 else -1
            guard[f] = kotlin.math.hypot(x, z) < 45 && y >= 320 && tex !in keep
        }
        val usedByKept = BooleanArray(vertexCount)
        val usedByGuard = BooleanArray(vertexCount)
        for (f in 0 until faceCount) faces[f].forEach { if (guard[f]) usedByGuard[it] = true else usedByKept[it] = true }
        val shared = (0 until vertexCount).count { usedByGuard[it] && usedByKept[it] }
        check(shared == 0) { "$shared guard vertices are shared with the tower; collapsing them would tear it" }
        for (v in 0 until vertexCount) if (usedByGuard[v]) { xs[v] = 0; ys[v] = -321; zs[v] = 0 }

        val flagsOut = ByteArray(vertexCount)
        val sx = java.io.ByteArrayOutputStream()
        val sy = java.io.ByteArrayOutputStream()
        val sz = java.io.ByteArrayOutputStream()
        fun smart(out: java.io.ByteArrayOutputStream, v: Int) {
            if (v in -64..63) out.write(v + 64) else { check(v in -16384..16383); val w = v + 49152; out.write(w shr 8); out.write(w and 0xFF) }
        }
        var px = 0
        var py = 0
        var pz = 0
        for (i in 0 until vertexCount) {
            var mask = 0
            if (xs[i] != px) { mask = mask or 1; smart(sx, xs[i] - px) }
            if (ys[i] != py) { mask = mask or 2; smart(sy, ys[i] - py) }
            if (zs[i] != pz) { mask = mask or 4; smart(sz, zs[i] - pz) }
            flagsOut[i] = mask.toByte()
            px = xs[i]
            py = ys[i]
            pz = zs[i]
        }
        val out = java.io.ByteArrayOutputStream()
        out.write(data, 0, vertexFlagsPtr)
        out.write(flagsOut)
        out.write(data, vertexFlagsPtr + vertexCount, vertexXPtr - (vertexFlagsPtr + vertexCount))
        out.write(sx.toByteArray())
        out.write(sy.toByteArray())
        out.write(sz.toByteArray())
        out.write(data, restPtr, t - restPtr)
        val trailer = data.copyOfRange(t, data.size)
        fun put16(at: Int, v: Int) { trailer[at] = (v shr 8).toByte(); trailer[at + 1] = v.toByte() }
        put16(11, sx.size())
        put16(13, sy.size())
        put16(15, sz.size())
        out.write(trailer)
        return out.toByteArray() to guard.count { it }
    }

    /**
     * The corner turret cut into storey pieces (owner 2026-10-09, Q2 = A: "the parts above you hide like Lumbridge castle's
     * towers"). Jagex builds Lumbridge castle's towers per storey - one loc per level - so the client's roof flood (Static409)
     * hides every piece above the player's level with the floors and walls there; the hall's turret was one model from the
     * ground to the crown on level 0 and stayed full height. Piece s stands on level s ([TURRET_STOREY_LOCS], placed by
     * home_decor.txt) and is lowered 360 per level (opcode 71), so all four meet exactly where the whole turret stood.
     */
    val TURRET_STOREY_LOCS = intArrayOf(62766, 62774, 62775, 62777)

    /** The pieces' meshes: proven-free model ids of [ModelNamespaceCensusTool] (census 2026-10-09, both caches). */
    val TURRET_STOREY_MODELS = intArrayOf(4898, 4899, 4900, 4901)

    /**
     * Where the pieces meet, in turret model units. A storey is 360 high (RoyalHallMapTool.STOREY_STEPS) and the model is
     * drawn 454/128 high ([grandTurret]), so the floors lie at 101.5, 203 and 304.5. 101 cuts the plain shaft; the second
     * cut is the inner edge (213) of the ledge on top of the toothed corbel band 193-213 instead of 203 inside the band,
     * whose cap came out jagged along the teeth (screens/roof-2026-10-09/v1-4lr2, w1-4lr2): the first-floor piece keeps the
     * whole band with its ledge and its cap only closes the narrow shaft's round opening. 304 is the mesh's own ring under
     * the crown. Every piece is drawn exactly where the whole turret stood (the opcode-71 offset cancels the level's
     * height), so neighbours meet without a slit.
     */
    private val TURRET_CUTS = intArrayOf(101, 213, 304)
    private const val STOREY_HEIGHT = 360

    /** The turret shaft's stone texture, which the caps over the cuts wear too. */
    private const val CAP_TEXTURE = 96

    /**
     * Piece [storey] of the turret [mesh] (the guardless [TURRET_MODEL_CLEAN] mesh): the faces that overlap its height band,
     * every vertex of them outside the band clamped onto the band's edge, so a wall face crossing a storey boundary is cut
     * exactly there. A clamped vertex is a new copy appended to the vertex list - the originals stay where they are, because
     * the texture spaces (planar, cylindrical and cube mappings) are anchored on them. Like [turretWithoutGuard] the mesh is
     * rebuilt section by section in client `Mesh.decodeNew` order; texture mapping blocks are copied unchanged.
     * Every piece below the top is closed by a flat stone cap at its upper edge (a fan from the turret's axis over the
     * outermost cut vertices, in the shaft's own stone texture and colour): the shell has no inside faces, so from above an
     * open cut showed only the near half of the ring (screens/roof-2026-10-09/t0-2r3).
     */
    fun turretStorey(data: ByteArray, storey: Int): ByteArray {
        val lo = if (storey == 0) Int.MIN_VALUE else TURRET_CUTS[storey - 1]
        val hi = if (storey == TURRET_CUTS.size) Int.MAX_VALUE else TURRET_CUTS[storey]
        fun u8(p: Int) = data[p].toInt() and 0xFF
        fun u16(p: Int) = (u8(p) shl 8) or u8(p + 1)
        val t = data.size - 23
        val vertexCount = u16(t)
        val faceCount = u16(t + 2)
        val texSpaceCount = u8(t + 4)
        val flags = u8(t + 5)
        check(flags and 0xE == 0) { "particles, billboards or a version block are not handled (flags $flags)" }
        val flat = flags and 0x1 != 0
        val priorityFlag = u8(t + 6)
        val faceAlphaFlag = u8(t + 7)
        val faceGroupFlag = u8(t + 8)
        val faceTextureFlag = u8(t + 9)
        val vertexLabelFlag = u8(t + 10)
        val lenX = u16(t + 11)
        val lenY = u16(t + 13)
        val lenZ = u16(t + 15)
        val faceDataSize = u16(t + 17)
        val texSpaceSize = u16(t + 19)
        var ptr = texSpaceCount
        val vertexFlagsPtr = ptr
        ptr += vertexCount
        val smoothingPtr = ptr
        if (flat) ptr += faceCount
        val faceTypePtr = ptr
        ptr += faceCount
        val priorityPtr = ptr
        if (priorityFlag == 255) ptr += faceCount
        val groupPtr = ptr
        if (faceGroupFlag == 1) ptr += faceCount
        val labelPtr = ptr
        if (vertexLabelFlag == 1) ptr += vertexCount
        val alphaPtr = ptr
        if (faceAlphaFlag == 1) ptr += faceCount
        val faceDataPtr = ptr
        ptr += faceDataSize
        val faceTexturePtr = ptr
        if (faceTextureFlag == 1) ptr += faceCount * 2
        val texSpacePtr = ptr
        ptr += texSpaceSize
        val colourPtr = ptr
        ptr += faceCount * 2
        val vertexXPtr = ptr
        val restPtr = vertexXPtr + lenX + lenY + lenZ

        class Reader(var p: Int) {
            fun smart(): Int {
                val v = u8(p)
                return if (v < 128) { p++; v - 64 } else { val r = u16(p) - 49152; p += 2; r }
            }
        }
        val xs = ArrayList<Int>()
        val ys = ArrayList<Int>()
        val zs = ArrayList<Int>()
        val rx = Reader(vertexXPtr)
        val ry = Reader(vertexXPtr + lenX)
        val rz = Reader(vertexXPtr + lenX + lenY)
        var cx = 0
        var cy = 0
        var cz = 0
        for (i in 0 until vertexCount) {
            val mask = u8(vertexFlagsPtr + i)
            if (mask and 1 != 0) cx += rx.smart()
            if (mask and 2 != 0) cy += ry.smart()
            if (mask and 4 != 0) cz += rz.smart()
            xs += cx
            ys += cy
            zs += cz
        }
        check(rx.p == vertexXPtr + lenX && ry.p == vertexXPtr + lenX + lenY && rz.p == restPtr) { "vertex streams did not line up" }
        val fr = Reader(faceDataPtr)
        val faces = Array(faceCount) { IntArray(3) }
        var a = 0
        var b = 0
        var c = 0
        var last = 0
        for (i in 0 until faceCount) {
            when (u8(faceTypePtr + i)) {
                1 -> { a = fr.smart() + last; b = fr.smart() + a; c = fr.smart() + b; last = c }
                2 -> { b = c; c = fr.smart() + last; last = c }
                3 -> { a = c; c = fr.smart() + last; last = c }
                4 -> { val pa = a; a = b; b = pa; c = fr.smart() + last; last = c }
                else -> error("face type")
            }
            faces[i][0] = a
            faces[i][1] = b
            faces[i][2] = c
        }
        check(fr.p == faceDataPtr + faceDataSize) { "face stream did not line up" }

        // The winding of an upward-facing face: the top platform's floor (texture 505), flat.
        fun area(p: Int, q: Int, r: Int) = (xs[q] - xs[p]).toLong() * (zs[r] - zs[p]) - (zs[q] - zs[p]).toLong() * (xs[r] - xs[p])
        val upSign = (0 until faceCount).first { f ->
            faceTextureFlag == 1 && u16(faceTexturePtr + f * 2) - 1 == 505 && faces[f].map { ys[it] }.distinct().size == 1 && area(faces[f][0], faces[f][1], faces[f][2]) != 0L
        }.let { f -> java.lang.Long.signum(area(faces[f][0], faces[f][1], faces[f][2])) }
        // The cap is shaft stone: texture 96 with the shaft's own texture space (a cube mapping, so it projects onto a
        // horizontal face as well), and the shaft's commonest colour (a TURRET_STONE tone, greyed to granite) and priority.
        check(faceTextureFlag == 1 && texSpaceCount > 0) { "the turret mesh has no texture spaces" }
        val shaft = (0 until faceCount).filter { u16(faceTexturePtr + it * 2) - 1 == CAP_TEXTURE }
        val capColour = shaft.groupingBy { u16(colourPtr + it * 2) }.eachCount().maxByOrNull { it.value }!!.key
        check(capColour in TURRET_STONE) { "cap colour $capColour is not a stone tone" }
        val capPriority = if (priorityFlag == 255) shaft.groupingBy { u8(priorityPtr + it) }.eachCount().maxByOrNull { it.value }!!.key else 0
        val textured = (0 until faceCount).filter { u16(faceTexturePtr + it * 2) != 0 }
        val shaftSpaces = textured.withIndex().filter { u16(faceTexturePtr + it.value * 2) - 1 == CAP_TEXTURE }.map { u8(texSpacePtr + it.index) }.distinct()
        check(shaftSpaces.size == 1) { "the shaft uses texture spaces $shaftSpaces" }
        val capSpace = shaftSpaces.single()

        // Heights are -y (the client's y points down).
        val keep = BooleanArray(faceCount) { f ->
            val h = faces[f].map { -ys[it] }
            val min = h.minOrNull()!!
            val max = h.maxOrNull()!!
            if (min == max) min >= lo && min < hi else max > lo && min < hi
        }
        val labels = if (vertexLabelFlag == 1) (0 until vertexCount).mapTo(ArrayList()) { u8(labelPtr + it) } else null
        val copies = HashMap<Long, Int>()
        for (f in 0 until faceCount) {
            if (!keep[f]) continue
            for (k in 0..2) {
                val v = faces[f][k]
                val h = -ys[v]
                val clamped = h.coerceIn(lo, hi)
                if (clamped == h) continue
                faces[f][k] = copies.getOrPut((v.toLong() shl 32) or (clamped.toLong() and 0xFFFFFFFFL)) {
                    xs += xs[v]
                    ys += -clamped
                    zs += zs[v]
                    labels?.add(labels[v])
                    xs.size - 1
                }
            }
        }
        val kept = (0 until faceCount).filter { keep[it] }
        // The cap over the cut: the outermost vertex per direction round the axis at the piece's upper edge, fanned from a
        // new vertex on the axis, wound like the upward platform floor.
        val caps = ArrayList<IntArray>()
        if (storey < TURRET_CUTS.size) {
            val edge = kept.flatMap { f -> faces[f].toList() }.distinct().filter { -ys[it] == hi }
            val outermost = edge.groupBy { Math.round(Math.toDegrees(Math.atan2(zs[it].toDouble(), xs[it].toDouble())) * 4) }
                .toSortedMap().values.map { group -> group.maxByOrNull { xs[it].toLong() * xs[it] + zs[it].toLong() * zs[it] }!! }
            check(outermost.size >= 8) { "storey $storey: only ${outermost.size} cut vertices for the cap" }
            // Own copies of the rim, so the cap's vertex normals point straight up (shared with the shaft, the rim shaded the
            // cap like an umbrella: screens/roof-2026-10-09/u0-2r3).
            val rim = outermost.map { v ->
                xs += xs[v]
                ys += ys[v]
                zs += zs[v]
                labels?.add(labels[v])
                xs.size - 1
            }
            xs += 0
            ys += -hi
            zs += 0
            labels?.add(labels[outermost[0]])
            val centre = xs.size - 1
            for (i in rim.indices) {
                val p = rim[i]
                val q = rim[(i + 1) % rim.size]
                val fan = if (java.lang.Long.signum(area(centre, p, q)) == upSign) intArrayOf(centre, p, q) else intArrayOf(centre, q, p)
                if (area(fan[0], fan[1], fan[2]) != 0L) caps += fan
            }
        }
        val newVertexCount = xs.size
        val newFaceCount = kept.size + caps.size

        fun smart(out: java.io.ByteArrayOutputStream, v: Int) {
            if (v in -64..63) out.write(v + 64) else { check(v in -16384..16383) { "smart $v out of range" }; val w = v + 49152; out.write(w shr 8); out.write(w and 0xFF) }
        }
        val vertexFlags = java.io.ByteArrayOutputStream()
        val sx = java.io.ByteArrayOutputStream()
        val sy = java.io.ByteArrayOutputStream()
        val sz = java.io.ByteArrayOutputStream()
        var px = 0
        var py = 0
        var pz = 0
        for (i in 0 until newVertexCount) {
            var mask = 0
            if (xs[i] != px) { mask = mask or 1; smart(sx, xs[i] - px) }
            if (ys[i] != py) { mask = mask or 2; smart(sy, ys[i] - py) }
            if (zs[i] != pz) { mask = mask or 4; smart(sz, zs[i] - pz) }
            vertexFlags.write(mask)
            px = xs[i]
            py = ys[i]
            pz = zs[i]
        }
        val faceData = java.io.ByteArrayOutputStream()
        last = 0
        for (f in kept) {
            smart(faceData, faces[f][0] - last)
            smart(faceData, faces[f][1] - faces[f][0])
            smart(faceData, faces[f][2] - faces[f][1])
            last = faces[f][2]
        }
        for (cap in caps) {
            smart(faceData, cap[0] - last)
            smart(faceData, cap[1] - cap[0])
            smart(faceData, cap[2] - cap[1])
            last = cap[2]
        }
        /** The kept faces' entries of a per-face stream, then [capEntry] for every cap face. */
        fun perFace(at: Int, width: Int, capEntry: Int = 0) = java.io.ByteArrayOutputStream().also { o ->
            kept.forEach { f -> o.write(data, at + f * width, width) }
            caps.forEach { _ -> if (width == 2) o.write(capEntry shr 8) ; o.write(capEntry and 0xFF) }
        }.toByteArray()
        // One texture-space byte per textured face, in face order.
        val texSpace = java.io.ByteArrayOutputStream()
        if (faceTextureFlag == 1 && texSpaceCount > 0) {
            var p = texSpacePtr
            for (f in 0 until faceCount) {
                if (u16(faceTexturePtr + f * 2) == 0) continue
                if (keep[f]) texSpace.write(data[p].toInt())
                p++
            }
            check(p == texSpacePtr + texSpaceSize) { "texture-space stream did not line up" }
            caps.forEach { texSpace.write(capSpace) }
        } else {
            check(texSpaceSize == 0) { "texture-space bytes without textured faces" }
        }

        val out = java.io.ByteArrayOutputStream()
        out.write(data, 0, texSpaceCount)
        out.write(vertexFlags.toByteArray())
        if (flat) out.write(perFace(smoothingPtr, 1))
        out.write(ByteArray(newFaceCount) { 1 })
        if (priorityFlag == 255) out.write(perFace(priorityPtr, 1, capPriority))
        if (faceGroupFlag == 1) out.write(perFace(groupPtr, 1))
        labels?.forEach { out.write(it) }
        if (faceAlphaFlag == 1) out.write(perFace(alphaPtr, 1))
        out.write(faceData.toByteArray())
        if (faceTextureFlag == 1) out.write(perFace(faceTexturePtr, 2, CAP_TEXTURE + 1))
        out.write(texSpace.toByteArray())
        out.write(perFace(colourPtr, 2, capColour))
        out.write(sx.toByteArray())
        out.write(sy.toByteArray())
        out.write(sz.toByteArray())
        out.write(data, restPtr, t - restPtr)
        val trailer = data.copyOfRange(t, data.size)
        fun put16(at: Int, v: Int) { check(v in 0..0xFFFF); trailer[at] = (v shr 8).toByte(); trailer[at + 1] = v.toByte() }
        put16(0, newVertexCount)
        put16(2, newFaceCount)
        put16(11, sx.size())
        put16(13, sy.size())
        put16(15, sz.size())
        put16(17, faceData.size())
        put16(19, texSpace.size())
        out.write(trailer)
        return out.toByteArray()
    }

    /** Loc [TURRET_STOREY_LOCS] of [storey]: the scaled, granite turret showing that piece, lowered 360 per level. */
    private fun turretStoreyLoc(def: ByteArray, storey: Int): ByteArray {
        val piece = withModel(TURRET_LOC, grandTurret(def), TURRET_MODEL_CLEAN, TURRET_STOREY_MODELS[storey])
        return if (storey == 0) piece else withOffset(TURRET_LOC, piece, STOREY_HEIGHT * storey)
    }
    /**
     * The premium spiral staircase: the stone spiral 34872 (bottom) / 34873 (top) in white marble with gilded rails - its
     * stone textures (70, 377, 67, 105) become the white marble 254 tinted near-white, its wooden rails (the recoloured
     * 1510-1520 faces) are tinted gold. Options (Climb-up / Climb-down) are kept; GeHomeHall routes them.
     */
    private val STAIR_STONE = listOf(0x201e to 0x0070, 0x2022 to 0x0072, 0x2032 to 0x0074, 0x2037 to 0x0076)
    private val STAIR_RAIL_GOLD = mapOf(0x1d10 to 0x23A0, 0x1d18 to 0x23A8, 0x1d1c to 0x23AC, 0x1d20 to 0x23B0)

    /**
     * The bottom staircase leads up only (owner 2026-09-27: the two marble stairs offered "Climb-down" on the ground floor):
     * its Climb / Climb-up / Climb-down become the single option "Climb-up".
     */
    private fun premiumStairsBottom(def: ByteArray): ByteArray {
        val stairs = withoutOptions(premiumStairs(def))
        return stairs.copyOfRange(0, stairs.size - 1) + byteArrayOf(30) + "Climb-up".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0)
    }

    private fun premiumStairs(def: ByteArray): ByteArray {
        val at = opcodePosition(34872, def, 40)
        check(at >= 0) { "stairs have no recolour" }
        val pairs = def[at + 1].toInt() and 0xFF
        check(listOf(65, 66, 67).none { opcodePosition(34872, def, it) >= 0 }) { "stairs already scaled" }
        val out = java.io.ByteArrayOutputStream()
        // 1.5x high (opcode 66, 192): every storey is 360 high since 2026-10-02 (RoyalHallMapTool.STOREY_STEPS), the 240-high
        // spiral would end 120 under the next floor.
        out.write(byteArrayOf(66, 0, 192.toByte()))
        out.write(byteArrayOf(41, 4, 0, 70, 0, 254.toByte(), 1, 121, 0, 254.toByte(), 0, 67, 0, 254.toByte(), 0, 105, 0, 254.toByte()))
        out.write(def, 0, at)
        out.write(40)
        out.write(pairs + STAIR_STONE.size)
        for (i in 0 until pairs) {
            val p = at + 2 + i * 4
            val dst = ((def[p + 2].toInt() and 0xFF) shl 8) or (def[p + 3].toInt() and 0xFF)
            val gold = STAIR_RAIL_GOLD[dst] ?: error("unexpected rail tint ${dst.toString(16)}")
            out.write(def, p, 2)
            out.write(gold shr 8)
            out.write(gold and 0xFF)
        }
        STAIR_STONE.forEach { (src, dst) -> out.write(byteArrayOf((src shr 8).toByte(), src.toByte(), (dst shr 8).toByte(), dst.toByte())) }
        val rest = at + 2 + pairs * 4
        out.write(def, rest, def.size - rest)
        return out.toByteArray()
    }

    /**
     * The middle staircase (level 1) between the bottom (level 0) and the top (level 2) since the hall's second upper storey:
     * 34872 (the set's middle piece, flights up and down) in the hall's marble and gold, with exactly "Climb-up" and
     * "Climb-down".
     */
    private fun premiumStairsMiddle(def: ByteArray): ByteArray {
        val stairs = withoutOptions(premiumStairs(def))
        val latin = Charsets.ISO_8859_1
        return stairs.copyOfRange(0, stairs.size - 1) + byteArrayOf(30) + "Climb-up".toByteArray(latin) + byteArrayOf(0, 31) +
            "Climb-down".toByteArray(latin) + byteArrayOf(0, 0)
    }

    /**
     * The upper balconies' parapet (owner 2026-09-27, option C of C:/RSPS/foto/mansion_level2_options.png): the Falador
     * castle's crenellated parapet 11831 - the roof's own parapet - in white marble (its cream tones near-white).
     */
    private fun marbleParapet(def: ByteArray): ByteArray {
        // 11831 already recolours its two darker creams (14ca, 18cc) to the model's own 20d6 / 20ce: that recolour is
        // replaced by one that turns all four tones near-white.
        val at = opcodePosition(11831, def, 40)
        check(at >= 0 && def[at + 1] == 2.toByte()) { "parapet recolour is not the expected two pairs" }
        val pairs = listOf(0x14ca to 0x0074, 0x18cc to 0x0076, 0x20ce to 0x0078, 0x20d6 to 0x007C)
        val out = java.io.ByteArrayOutputStream()
        out.write(def, 0, at)
        out.write(40)
        out.write(pairs.size)
        pairs.forEach { (s, d) -> out.write(byteArrayOf((s shr 8).toByte(), s.toByte(), (d shr 8).toByte(), d.toByte())) }
        val rest = at + 2 + 2 * 4
        out.write(def, rest, def.size - rest)
        return out.toByteArray()
    }

    const val STAIRS_MIDDLE = 62901
    const val BALCONY_PARAPET = 62902

    /**
     * The storey walls, 1.5x high (360 instead of 240): copies of the plain wall 33868 and the window wall 33877 with model
     * scale y 192 (opcode 66). First the second upper storey only (owner 2026-09-29: "het plafond te laag", option C of
     * C:/RSPS/foto/mansion_verdieping2_hoogte.png); since 2026-10-02 every storey ("het plafond van de hele mansion is veel te
     * laag ... op alle verdiepingen behalve de bovenste", foto/mansion2.png), each 360 above the one below
     * (RoyalHallMapTool.STOREY_STEPS).
     */
    const val TALL_WALL = 62903
    const val TALL_WINDOW_WALL = 62904

    /**
     * [TALL_WALL]'s end pieces beside a doorway (owner 2026-10-09 20:09: "tussen de muren kijken" - the straight wall 33868 has
     * no end faces, so at every doorway you looked between its two faces). Jagex closes 33868 walls with 33873 (end face at
     * model z0) and 33874 (at z1) on both sides of Lumbridge castle's courtyard entrance (3217,3217 / 3217,3220 and on level 2);
     * these are those, 1.5x high like [TALL_WALL]. Model z0 is the wall's south end at rot 0, west at 1, north at 2, east at 3.
     */
    const val TALL_WALL_END_Z0 = 62914
    const val TALL_WALL_END_Z1 = 62915

    /**
     * The casino's chandeliers (owner 2026-10-09: the top storey a gambling room): Jagex's Varrock chandelier 23933 at half
     * size (it stands 60-499 high, more than the 360 storey), lifted so it hangs from the ceiling over a card table.
     */
    const val CASINO_CHANDELIER = 62919
    private const val CHANDELIER_SCALE = 64
    private const val CHANDELIER_LIFT = -100

    /**
     * The upper balcony parapet as a straight wall decoration (shape 4), on the wall-ring tile either side of a level-2
     * doorway, whose wall slot holds the storey wall - so the parapet runs on to the building like the gilded railing 62786
     * of the balconies below (owner 2026-09-29: "de balkon sluit niet goed aan" - the ring tile beside the doorway was an
     * open edge between the parapet's corner and the wall).
     */
    const val BALCONY_PARAPET_SIDE = 62905

    /**
     * The facade of a balcony's wall-ring row as seen from inside a lower storey (owner 2026-09-29: from inside no balcony and
     * no hole). That row hides with its balcony (RoyalHallMapTool.BELOW_BUILDING), so GeHomeHallCurtains sends these to a
     * player inside below it, on level 0 (never hidden by the roof flood): the plain storey wall 33868 (same model and
     * rotation as the wall; shape per storey: [CURTAIN_1_SHAPE], [CURTAIN_2_SHAPE]), lifted to its storey and 1.5x high like [TALL_WALL] ([CURTAIN_1] 360,
     * [CURTAIN_2] 720 since every storey is 360 high, 2026-10-02), not solid and not in the way of route finding - the doorway
     * under it stays walkable.
     */
    const val CURTAIN_1 = 62906
    const val CURTAIN_2 = 62907

    /**
     * The shape each facade piece is sent as. The client keeps ONE changed loc per tile and loc layer
     * (client Static553.changeLocation: walls 0-3, wall decoration 4-8, scenery 9-21, ground decoration 22), and the two
     * storeys' rows share the four doorway tiles of every side on the ground. Until 2026-10-04 both were centrepieces (10):
     * the level-2 piece replaced the level-1 piece on those tiles (from the ground floor the level-1 facade over every
     * doorway was a hole), and deleting the level-1 pieces on the way up deleted the level-2 ones (from level 1 the level-2
     * facade was a hole) - owner B5/C5/E15/E20/F11 "balkon als gat". Storey 1 stays a centrepiece: its row's end tiles hold
     * the ground floor's own wall in the wall layer. Storey 2 is a wall (shape 0): its row is only doorway tiles, whose
     * wall layer is empty on the ground floor. GeHomeHallCollisionTests guards both.
     */
    const val CURTAIN_1_SHAPE = 10
    const val CURTAIN_2_SHAPE = 0

    private fun curtain(def: ByteArray, lift: Int, scaleY: Int, shape: Int): ByteArray {
        check(listOf(65, 66, 67, 70, 71, 72).none { opcodePosition(33868, def, it) >= 0 }) { "wall already scaled or offset" }
        val out = def.copyOf()
        val at = opcodePosition(33868, out, 1)
        check(at >= 0 && out[at + 2] == 0.toByte()) { "wall models do not start with shape 0" }
        out[at + 2] = shape.toByte()
        check(out.last() == 0.toByte()) { "definition does not end with opcode 0" }
        val y = -lift / 4
        val prefix = byteArrayOf(71, (y shr 8).toByte(), y.toByte()) + (if (scaleY != 128) byteArrayOf(66, (scaleY shr 8).toByte(), scaleY.toByte()) else ByteArray(0))
        // Not solid (17) and ignored by route finding (74), written last so they win over the wall's own blocking opcodes.
        return prefix + out.copyOfRange(0, out.size - 1) + byteArrayOf(17, 74, 0)
    }

    private fun tallDoor(id: Int, def: ByteArray): ByteArray {
        // The door definitions carry opcodes this walker cannot size (170 and up) after their model opcodes; a scale opcode
        // would come before them, so a walk that stops there has seen every place one could be.
        check(listOf(65, 66, 67).none { runCatching { opcodePosition(id, def, it) }.getOrDefault(-1) >= 0 }) { "door $id already scaled" }
        return byteArrayOf(66, 0, 192.toByte()) + withoutOcclusion(id, def)
    }

    private fun casinoChandelier(def: ByteArray): ByteArray {
        check(listOf(65, 66, 67).none { opcodePosition(23933, def, it) >= 0 }) { "chandelier already scaled" }
        val s = CHANDELIER_SCALE.toByte()
        return withOffset(23933, byteArrayOf(65, 0, s, 66, 0, s, 67, 0, s) + def, CHANDELIER_LIFT)
    }

    private fun tallWall(id: Int, def: ByteArray): ByteArray {
        check(listOf(65, 66, 67).none { opcodePosition(id, def, it) >= 0 }) { "wall $id already scaled" }
        return byteArrayOf(66, 0, 192.toByte()) + withoutOcclusion(id, def)
    }

    /**
     * [def] without loc opcode 23 ("occludes everything": the client adds a 960-high occluder plane on the wall's line,
     * LocType.occlusionHeight default, and culls whatever lies fully behind it). The Lumbridge wall 33868 and the Large
     * door leaves carry it; the window wall 33877, the crenellation 33504 and the parapet 11831 do not. In the hall the
     * same wall stands on three storeys on one line, and the client only drops occluders ABOVE the player's storey when
     * his roof is hidden (Static494.method6601: level >= player level + 1), so the planes of the storeys below culled
     * the walls above them - from inside the top floor the plain outer walls vanished while every window wall (no
     * opcode 23) stayed (owner 2026-10-06, fotos o.png / r.png / ss.png; reproduced screens/mansion-2026-10-06/e12-e14).
     * Like Jagex's upper-floor pieces, the hall's walls and door leaves occlude nothing.
     */
    internal fun withoutOcclusion(id: Int, def: ByteArray): ByteArray {
        // Doors: 23 comes before the unsized opcode 170, so the walk reaches it; a walk that fails has seen none.
        val at = runCatching { opcodePosition(id, def, 23) }.getOrDefault(-1)
        if (at < 0) return def
        return def.copyOfRange(0, at) + def.copyOfRange(at + 1, def.size)
    }

    private fun marbleParapetDecor(def: ByteArray): ByteArray {
        val out = marbleParapet(def)
        val at = opcodePosition(11831, out, 1)
        check(at >= 0 && out[at + 2] == 0.toByte() && out[at + 3] == 1.toByte()) { "parapet models do not start with one shape-0 model" }
        // Only the straight piece is used; the other shapes (corners 1-3, 9) stay listed, unused, like the source's.
        out[at + 2] = 4
        return out
    }

    /** [def] with [pairs] (source colour to target colour) as its only recolour, inserted before everything else. */
    private fun recoloured(def: ByteArray, pairs: List<Pair<Int, Int>>, prefix: ByteArray = ByteArray(0)): ByteArray {
        check(opcodePosition(0, def, 40) < 0) { "already recoloured" }
        val out = java.io.ByteArrayOutputStream()
        out.write(prefix)
        out.write(40)
        out.write(pairs.size)
        pairs.forEach { (s, d) -> out.write(byteArrayOf((s shr 8).toByte(), s.toByte(), (d shr 8).toByte(), d.toByte())) }
        out.write(def)
        return out.toByteArray()
    }

    /**
     * The balcony railing: the wrought-iron railing 15602 gilded (its iron 0031/0039 in bright gold) on white marble
     * plinths (the stone 2812-281a near-white). Owner 2026-09-26: "balcony rails" can be better.
     */
    private fun gildedRailing(def: ByteArray) =
        recoloured(def, listOf(0x0031 to 0x23BC, 0x0039 to 0x23C6, 0x2812 to 0x0074, 0x2816 to 0x0078, 0x281a to 0x007C))

    /**
     * The gilded railing as a straight wall decoration (shape 4): the balcony's side railing on the wall-ring tile beside
     * an upper doorway, whose wall slot holds the storey's wall. Same model and colours, listed under shape 4 instead of 0
     * (opcode 1: shape count, shape, model count, model), so the balcony's sides run on to the building (owner 2026-09-26:
     * "the balconys are not connecting visible to the building").
     */
    private fun gildedRailingDecor(def: ByteArray): ByteArray {
        val out = gildedRailing(def)
        val at = opcodePosition(15602, out, 1)
        check(at >= 0 && out[at + 1] == 1.toByte() && out[at + 2] == 0.toByte()) { "railing models are not one shape-0 list" }
        out[at + 2] = 4
        return out
    }

    /**
     * The portico pillar: the Grand Exchange pillar 47169 in bright white ("a white bright color instead of champagne")
     * at 0.95 of the storey height, so its top stays under the balcony floor (level 1) instead of showing through it: 0.95 x 1.5
     * (182) since every storey is 360 high (owner 2026-10-02), 0.95 (122) when the ground floor was 240.
     */
    private fun brightPillar(def: ByteArray) =
        recoloured(
            def,
            listOf(0x802c to 0x0076, 0x8030 to 0x0078, 0x8031 to 0x0078, 0x8036 to 0x007A, 0x803b to 0x007C, 0x8040 to 0x007E, 0x8044 to 0x007F,
                // the base in gold (owner 2026-09-26: "white gold base pilars", C:/RSPS/foto/pillar_options.png option 3)
                0x8066 to 0x23B2, 0x806a to 0x23B8, 0x806e to 0x23BE, 0x8075 to 0x23C0),
            prefix = byteArrayOf(66, 0, 182.toByte()),
        )

    /**
     * The stall counter: the opulent table 35454 (cream marble with gold) at half length (1 x 1, z scale 0.5) and
     * see-through (opcode 18), so npcs are talked to across it. The retextured counter kept its wooden planks in game.
     */
    private fun opulentCounter(def: ByteArray): ByteArray {
        val at = (0 until def.size - 1).first { def[it] == 15.toByte() && def[it + 1] == 2.toByte() }
        val out = def.copyOf()
        out[at + 1] = 1
        return byteArrayOf(18, 67, 0, 64) + out
    }

    /** The gilded sign the Skilling Basement also uses (option-less, animated). */
    const val SIGN = 14869

    /**
     * The casino's one minimap icon: MapElementType 635 (sprite 1377, the gold activity star - CasinoMinimapIconTool) on an
     * invisible marker loc that RoyalHallMapTool lays on the upper floor at [CASINO_MARKER_X], [CASINO_MARKER_Z]. The
     * minimap draws map-file loc icons of the player's level and the one above, so the star shows from both floors.
     */
    const val CASINO_MARKER = 62899
    const val CASINO_ELEMENT = 635
    const val CASINO_MARKER_X = 3164
    const val CASINO_MARKER_Z = 3485

    /**
     * The casino moved to the top storey (owner 2026-09-27), and its minimap star belongs there only (owner 2026-10-09). The
     * client draws a level's loc icons only while you stand on that level (Minimap / Static696.isTileVisibleFrom); the star
     * stands on the top storey's south doorway, a tile without the casino carpet (both ground decorations).
     */
    const val CASINO_MARKER_PLANE = 2

    /** Casino signs Blackjack, Dice, Flower Poker, Mines (copies of [SIGN] under their game's name). */
    val CASINO_SIGNS = listOf(62895, 62896, 62897, 62898)

    /** [def] with [name] as its name: opcode 2 written again before the terminator, the later one wins. */
    private fun named(def: ByteArray, name: String): ByteArray {
        check(def.last() == 0.toByte()) { "definition does not end with opcode 0" }
        return def.copyOfRange(0, def.size - 1) + byteArrayOf(2) + name.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0)
    }

    /**
     * [def] with opcode 73 (client LocType.forcedecor): a walk-through, non-interactive ground decoration from the map file is
     * then drawn even while "Ground decoration" is off (client MapRegion / Static213 skip it otherwise).
     */
    /** True when loc [id]'s definition carries opcode [opcode] (e.g. 73 = forcedecor). */
    fun hasOpcode(id: Int, def: ByteArray, opcode: Int): Boolean = opcodePosition(id, def, opcode) >= 0

    /** The Varrock carpet in another colour: its gold tints (opcode 40) get [hue], [saturation] and [lightness], each as much lighter or darker as it was; the dark pattern stays. */
    fun carpetColour(def: ByteArray, hue: Int, saturation: Int, lightness: Int): ByteArray {
        val at = opcodePosition(15550, def, 40)
        check(at >= 0) { "carpet has no recolour" }
        val out = def.copyOf()
        repeat(out[at + 1].toInt() and 0xFF) { i ->
            val p = at + 2 + i * 4 + 2
            val gold = ((out[p].toInt() and 0xFF) shl 8) or (out[p + 1].toInt() and 0xFF)
            if ((gold shr 7) and 0x7 == 0) return@repeat
            val tint = (hue shl 10) or (saturation shl 7) or (lightness + (gold and 0x7F) - GOLD_LIGHTNESS).coerceIn(6, 120)
            out[p] = (tint shr 8).toByte()
            out[p + 1] = tint.toByte()
        }
        return out
    }

    private const val GOLD_LIGHTNESS = 47

    private fun withForceDecor(def: ByteArray): ByteArray {
        check(opcodePosition(0, def, 73) < 0) { "already forcedecor" }
        check(def.last() == 0.toByte()) { "definition does not end with opcode 0" }
        return def.copyOf(def.size - 1) + byteArrayOf(73, 0)
    }

    /** Variants that keep their menu options (the staircases). */
    val WITH_OPTIONS = setOf(62779, 62780, STAIRS_MIDDLE)

    /** [def] made see-through for projectiles (opcode 18), so npcs behind it are talked to across it like a bank booth. */
    private fun counterReach(def: ByteArray): ByteArray {
        check(opcodePosition(0, def, 18) < 0) { "already see-through" }
        return byteArrayOf(18) + def
    }

    val VARIANTS =
        listOf(
            Variant(62771, 43953, "Royal Hall stall counter: carved mahogany desk 43953 (3x1), see-through", ::counterReach),
            Variant(62772, 41215, "Royal Hall stall counter: mahogany corner desk 41215 (1x1), see-through", ::counterReach),
            Variant(62773, SLATE, "Royal Hall royal-blue slate roof with gilded ridges (41409 recoloured)", ::royalSlate),
            Variant(62776, 45238, "Royal Hall premium stall counter: white marble and gold (45238 at half length)", ::premiumCounter),
            Variant(62778, 36695, "Royal Hall fountain: the Fountain of Heroes widened to 4x4", ::grandFountain),
            Variant(62781, 35454, "Royal Hall stall counter: the opulent table at half length, see-through", ::opulentCounter),
            Variant(62782, 47169, "Royal Hall portico pillar: the GE pillar in bright white, 0.95 of the 360 storey", ::brightPillar),
            Variant(62783, 15602, "Royal Hall balcony railing: gilded on white marble plinths", ::gildedRailing),
            Variant(62786, 15602, "Royal Hall balcony railing as a wall decoration (beside the upper doorways)", ::gildedRailingDecor),
            // 34871 is the set's real bottom piece (model 36515, "Climb-up"); the middle piece 34872 it was copied from before
            // carries the flight down, whose steps poked through the hall's floor (owner 2026-09-27, foto mansion_bug4).
            Variant(62779, 34871, "Royal Hall spiral staircase (bottom): white marble, gilded rails, Climb-up only", ::premiumStairsBottom),
            Variant(STAIRS_MIDDLE, 34872, "Royal Hall spiral staircase (middle, level 1): white marble, gilded rails, Climb-up / Climb-down", ::premiumStairsMiddle),
            Variant(62780, 34873, "Royal Hall spiral staircase (top): white marble, gilded rails", ::premiumStairs),
            Variant(BALCONY_PARAPET, 11831, "Royal Hall upper balcony parapet: the crenellated parapet 11831 in white marble", ::marbleParapet),
            Variant(BALCONY_PARAPET_SIDE, 11831, "Royal Hall upper balcony parapet as a wall decoration (beside the level-2 doorways)", ::marbleParapetDecor),
            Variant(TALL_WALL, 33868, "Royal Hall storey wall: 33868 at 1.5x height (360), no occlusion") { tallWall(33868, it) },
            Variant(CURTAIN_1, 33868, "Royal Hall facade over a level-1 balcony row, seen from inside the ground floor (not solid, lifted 360, 1.5x high)") { curtain(it, 360, 192, CURTAIN_1_SHAPE) },
            Variant(CURTAIN_2, 33868, "Royal Hall facade over a level-2 balcony row, seen from inside below (wall shape, not solid, lifted 720, 1.5x high)") { curtain(it, 720, 192, CURTAIN_2_SHAPE) },
            Variant(TALL_WALL_END_Z0, 33873, "Royal Hall storey wall end piece (end face at z0): 33873 at 1.5x height (360), no occlusion") { tallWall(33873, it) },
            Variant(TALL_WALL_END_Z1, 33874, "Royal Hall storey wall end piece (end face at z1): 33874 at 1.5x height (360), no occlusion") { tallWall(33874, it) },
            Variant(CASINO_CHANDELIER, 23933, "Royal Hall casino chandelier: Varrock chandelier 23933 at half size, hanging from the 360 ceiling", ::casinoChandelier),
            Variant(TALL_WINDOW_WALL, 33877, "Royal Hall storey window wall: 33877 at 1.5x height (360)") { tallWall(33877, it) },
            Variant(62768, 15548, "78 carpet corner (Varrock carpet 15548 with the 78 texture)", ::with78Carpet),
            Variant(62769, 15549, "78 carpet edge (Varrock carpet 15549 with the 78 texture)", ::with78Carpet),
            Variant(62770, 15550, "78 carpet middle (Varrock carpet 15550 with the 78 texture)", ::with78Carpet),
            // The corner turret per storey (owner 2026-10-09, Q2 = A): ground floor, first, second floor and the top with the crown.
            Variant(TURRET_STOREY_LOCS[0], TURRET_LOC, "Royal Hall corner turret, ground-floor piece (closed Falador castle turret 43731 at 1.375x)") { turretStoreyLoc(it, 0) },
            Variant(TURRET_STOREY_LOCS[1], TURRET_LOC, "Royal Hall corner turret, first-floor piece (level 1, lowered 360)") { turretStoreyLoc(it, 1) },
            Variant(TURRET_STOREY_LOCS[2], TURRET_LOC, "Royal Hall corner turret, second-floor piece (level 2, lowered 720)") { turretStoreyLoc(it, 2) },
            Variant(TURRET_STOREY_LOCS[3], TURRET_LOC, "Royal Hall corner turret, top piece with the crown (level 3, lowered 1080)") { turretStoreyLoc(it, 3) },
            Variant(ICON_LOC, GE_MARKER, "Royal Hall map marker (27990 carrying map element $ICON_ELEMENT)") { withElement(it, ICON_ELEMENT) },
            Variant(62763, 22435, "Royal Hall open gold door, west leaf (22435 without its option, no occlusion)") { withoutOcclusion(22435, withoutLeadingOption(it)) },
            Variant(62764, 22437, "Royal Hall open gold door, east leaf (22437 without its option, no occlusion)") { withoutOcclusion(22437, withoutLeadingOption(it)) },
            // 1.5x high like the 360-high storeys (2026-10-02): the doorways are open up to the floor above.
            Variant(62784, 1506, "Royal Hall open door, west leaf: white with gold studs (1506 without its option, 1.5x high, no occlusion)") { tallDoor(1506, withoutOptions(it)) },
            Variant(62785, 1508, "Royal Hall open door, east leaf: white with gold studs (1508 without its option, 1.5x high, no occlusion)") { tallDoor(1508, withoutOptions(it)) },
            Variant(62765, 37169, "Royal Hall 1x1 white marble stall counter (37169 at half length)", ::halfCounter),
            // The casino upstairs (owner 2026-09-27): one gilded sign (14869, as in the Skilling Basement) named after the game
            // beside each card table.
            Variant(CASINO_MARKER, GE_MARKER, "Royal Hall casino map marker (27990 carrying map element $CASINO_ELEMENT)") { withElement(it, CASINO_ELEMENT) },
            Variant(CASINO_SIGNS[0], SIGN, "Royal Hall casino sign 'Blackjack'") { named(it, "Blackjack") },
            Variant(CASINO_SIGNS[1], SIGN, "Royal Hall casino sign 'Dice'") { named(it, "Dice") },
            Variant(CASINO_SIGNS[2], SIGN, "Royal Hall casino sign 'Flower Poker'") { named(it, "Flower Poker") },
            Variant(CASINO_SIGNS[3], SIGN, "Royal Hall casino sign 'Mines'") { named(it, "Mines") },
            // The carpet baked into the map file (RoyalHallDecorBakeTool, owner 2026-10-09): forcedecor, so the low preset (Ground
            // decoration off) still draws it like the dynamic carpet it replaces.
            *gg.rsmod.game.model.decor.HomeDecorBake.FORCEDECOR_CARPETS.map { (source, id) ->
                val silver = source in gg.rsmod.game.model.decor.HomeDecorBake.FIRST_FLOOR_CARPETS // not the casino's rug
                Variant(id, source, "Royal Hall carpet $source with forcedecor, for the map file" + if (silver) ", silver grey" else "") { if (silver) carpetColour(withForceDecor(it), 0, 0, 70) else withForceDecor(it) }
            }.toTypedArray(),
            *gg.rsmod.game.model.decor.HomeDecorBake.FIRST_FLOOR_CARPETS.map { (source, id) ->
                Variant(id, source, "Royal Hall first-floor carpet $source with forcedecor, burgundy") { carpetColour(withForceDecor(it), 62, 5, 22) }
            }.toTypedArray(),
        )

    /**
     * The Grand Exchange's visible paving in the centre is four 10 x 10 models (the plane-1 floor there is an invisible
     * walk surface, overlay 124). The hall's floor is cut out of copies of them: [newModel] is [model] with every face
     * whose centre lies on the hall's floor collapsed to a point, and loc [id] is [source] showing [newModel].
     * RoyalHallMapTool puts the copies in place of the originals at ([x], [z]).
     */
    class Cut(val id: Int, val source: Int, val model: Int, val newModel: Int, val x: Int, val z: Int)

    val CUTS =
        listOf(
            Cut(62759, 47606, 19802, 65428, 3155, 3492),
            Cut(62760, 47607, 19805, 65429, 3165, 3492),
            Cut(62761, 47909, 19817, 65430, 3155, 3482),
            Cut(62762, 47911, 19860, 65431, 3165, 3482),
        )
    private const val CUT_SIZE = 10
    private const val MODEL_INDEX = 7

    /**
     * [data] (a rev-667 mesh with the version byte, footer -1 -1) with the faces over the hall floor collapsed; returns
     * the new mesh and the number of faces cut. Version 13+ meshes use 512 units per tile (the client scales them by
     * 1/4), centred on the loc's footprint; +z is north.
     */
    fun cutModel(data: ByteArray, locX: Int, locZ: Int): Pair<ByteArray, Int> {
        val version = data[data.size - 24].toInt() and 0xFF
        check(data[data.size - 23 + 5].toInt() and 0x8 != 0 && version >= 13) { "expected a version-13+ mesh" }
        val model = Rev667ModelDecoder.decode(data)
        val unitsPerTile = 512.0
        var cut = 0
        for (f in 0 until model.faceCount) {
            val a = model.faceA[f]
            val b = model.faceB[f]
            val c = model.faceC[f]
            val cx = locX + CUT_SIZE / 2.0 + (model.vertexX[a] + model.vertexX[b] + model.vertexX[c]) / 3.0 / unitsPerTile
            val cz = locZ + CUT_SIZE / 2.0 + (model.vertexZ[a] + model.vertexZ[b] + model.vertexZ[c]) / 3.0 / unitsPerTile
            val onFloor =
                cx >= RoyalHallMapTool.FLOOR_MIN_X && cx < RoyalHallMapTool.FLOOR_MAX_X + 1 &&
                    cz >= RoyalHallMapTool.FLOOR_MIN_Z && cz < RoyalHallMapTool.FLOOR_MAX_Z + 1
            if (onFloor) {
                model.faceB[f] = a
                model.faceC[f] = a
                cut++
            }
        }
        // The encoder writes a version-12 trailer; put the version byte back in front of it and flag it (bit 3). Since
        // 2026-09-29 the decoder keeps the mesh's version and the encoder only writes 12/13 itself, so encode as 12 here.
        model.version = 12
        val encoded = Rev667ModelEncoder.encode(model)
        val body = encoded.copyOf(encoded.size - 23)
        val trailer = encoded.copyOfRange(encoded.size - 23, encoded.size)
        trailer[5] = (trailer[5].toInt() or 0x8).toByte()
        return (body + byteArrayOf(version.toByte()) + trailer) to cut
    }

    /** [def] with every opcode-1 model id [from] replaced by [to]. */
    fun withModel(id: Int, def: ByteArray, from: Int, to: Int): ByteArray {
        val at = opcodePosition(id, def, 1)
        check(at >= 0) { "loc $id has no opcode 1" }
        val out = def.copyOf()
        var p = at + 1
        var replaced = 0
        repeat(out[p++].toInt() and 0xFF) {
            p++ // shape
            repeat(out[p++].toInt() and 0xFF) {
                val model = ((out[p].toInt() and 0xFF) shl 8) or (out[p + 1].toInt() and 0xFF)
                if (model == from) {
                    out[p] = (to shr 8).toByte()
                    out[p + 1] = to.toByte()
                    replaced++
                }
                p += 2
            }
        }
        check(replaced > 0) { "loc $id does not use model $from" }
        return out
    }

    /** Returns [def] with its opcode-71 (vertical offset) set to [offset], inserted before the terminator when absent. */
    fun withOffset(id: Int, def: ByteArray, offset: Int): ByteArray {
        val at = opcodePosition(id, def, 71)
        val value = byteArrayOf((offset shr 8).toByte(), offset.toByte())
        return if (at >= 0) {
            def.copyOf().also {
                it[at + 1] = value[0]
                it[at + 2] = value[1]
            }
        } else {
            check(def.last() == 0.toByte()) { "loc $id does not end with the opcode-0 terminator" }
            def.copyOf(def.size - 1) + byteArrayOf(71) + value + byteArrayOf(0)
        }
    }

    /**
     * Position of [wanted] in the opcode stream of a loc definition, or -1. Walks the stream with [Rev667LocType.decode]'s
     * operand sizes by decoding growing prefixes: the first prefix that ends right before an opcode byte equal to [wanted]
     * and decodes cleanly with that opcode's two operand bytes is the match.
     */
    internal fun opcodePosition(id: Int, def: ByteArray, wanted: Int): Int {
        var pos = 0
        while (pos < def.size) {
            val op = def[pos].toInt() and 0xFF
            if (op == 0) return -1
            if (op == wanted) return pos
            pos += 1 + operandSize(id, def, pos)
        }
        return -1
    }

    private fun operandSize(id: Int, def: ByteArray, pos: Int): Int {
        val op = def[pos].toInt() and 0xFF
        fun u8(i: Int) = def[pos + 1 + i].toInt() and 0xFF
        return when (op) {
            1, 5 -> {
                var p = 0
                repeat(if (op == 5) 2 else 1) {
                    val shapes = u8(p)
                    p++
                    repeat(shapes) {
                        p++ // shape
                        val models = u8(p)
                        p += 1 + models * 2
                    }
                }
                p
            }
            2, in 30..34, in 150..154 -> {
                var p = 0
                while (def[pos + 1 + p] != 0.toByte()) p++
                p + 1
            }
            14, 15, 19, 28, 29, 39, 69, 75, 81, 101, 104, 162, 178 -> 1
            17, 18, 21, 22, 23, 27, 62, 64, 73, 74, 82, 88, 89, 90, 91, 94, 96, 97, 98, 103, 105, 168, 169, 177, 189 -> 0
            24, 65, 66, 67, 70, 71, 72, 93, 95, 102, 107, 164, 165, 166, 167 -> 2
            40, 41 -> 1 + u8(0) * 4
            42 -> 1 + u8(0)
            78 -> 3
            99, 100 -> 3
            163 -> 4
            // client LocType: occlusionHeight / occlusionOffset = gsmart (1 byte below 128, else 2)
            170, 171 -> if (u8(0) < 128) 1 else 2
            173 -> 4
            77, 92 -> { // multiloc: varbit, varp, (92: fallback,) count, count + 1 ids
                val head = if (op == 92) 6 else 4
                head + 1 + (u8(head) + 1) * 2
            }
            79 -> 6 + u8(5) * 2
            106 -> 1 + u8(0) * 3
            160 -> 1 + u8(0) * 2
            249 -> {
                var p = 1
                repeat(u8(0)) {
                    val text = u8(p) == 1
                    p += 4
                    if (text) { while (u8(p) != 0) p++; p++ } else p += 4
                }
                p
            }
            ModelArchive.LOC_WIDE_MODELS -> {
                var p = 1
                repeat(u8(0)) { p += 2 + u8(p + 1) * 4 }
                p
            }
            ModelArchive.LOC_WIDE_TRANSFORMS -> 9 + (u8(8) + 1) * 4
            else -> error("loc $id: opcode $op at $pos is not handled by RoyalHallLocTool")
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.getOrNull(0) ?: "plan"
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply" }
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(GAME_CACHE)
        try {
            COPIES.forEach { copy ->
                val source = library.data(LOC_INDEX, copy.source ushr 8, copy.source and 0xFF) ?: error("loc ${copy.source} missing")
                // The lifted slate rings share the royal roof's colours.
                val base = if (copy.source == SLATE) royalSlate(source) else source
                val wanted = copy.offset?.let { withOffset(copy.source, base, it) } ?: base.copyOf()
                val before = Rev667LocType.decode(copy.source, source)
                val after = Rev667LocType.decode(copy.id, wanted)
                check(after.allModels == before.allModels && after.modelsByShape.keys == before.modelsByShape.keys) { "copy ${copy.id} changed its models" }
                val current = library.data(LOC_INDEX, copy.id ushr 8, copy.id and 0xFF)
                when {
                    current == null -> println("CREATE loc ${copy.id} from ${copy.source} offset ${copy.offset}: ${copy.label}")
                    current.contentEquals(wanted) -> return@forEach println("LOC ${copy.id} already in place")
                    else -> println("REPLACE loc ${copy.id} (Royal Hall copy redefined): ${copy.label}")
                }
                mutations += CacheMutation(LOC_INDEX, copy.id ushr 8, copy.id and 0xFF, wanted, copy.label, current?.let { CacheItemProbeTool.sha1(it) })
            }
            // The world map draws its icons from its own prebuilt data, not the landscape: the icon joins the main area's
            // static elements (index 23, group "main_staticelements": one file per icon = u32 packed coord, u16 element,
            // u8 members), on the fountain beside the Grand Exchange label.
            val staticGroup = library.index(WORLD_MAP_INDEX).archive(STATIC_ELEMENTS) ?: error("$STATIC_ELEMENTS missing")
            val coord = (ICON_TILE_X shl 14) or ICON_TILE_Z
            val staticEntry = byteArrayOf((coord ushr 24).toByte(), (coord ushr 16).toByte(), (coord ushr 8).toByte(), coord.toByte(), (ICON_ELEMENT shr 8).toByte(), ICON_ELEMENT.toByte(), 0)
            val existing = staticGroup.fileIds().firstOrNull { library.data(WORLD_MAP_INDEX, staticGroup.id, it)?.contentEquals(staticEntry) == true }
            // An earlier placement of this icon (same element, other tile) is moved, never duplicated.
            val moved =
                staticGroup.fileIds().firstOrNull { f ->
                    val d = library.data(WORLD_MAP_INDEX, staticGroup.id, f)
                    d != null && d.size == staticEntry.size && d[4] == staticEntry[4] && d[5] == staticEntry[5] && !d.contentEquals(staticEntry)
                }
            if (existing != null) {
                println("WORLD MAP icon already in place (file $existing)")
            } else if (moved != null) {
                println("MOVE world map icon: $STATIC_ELEMENTS file $moved to $ICON_TILE_X,$ICON_TILE_Z")
                mutations += CacheMutation(WORLD_MAP_INDEX, staticGroup.id, moved, staticEntry, "Royal Hall world map icon (moved)", CacheItemProbeTool.sha1(library.data(WORLD_MAP_INDEX, staticGroup.id, moved)!!))
            } else {
                val file = staticGroup.fileIds().maxOrNull()!! + 1
                println("CREATE world map icon: $STATIC_ELEMENTS file $file, element $ICON_ELEMENT at $ICON_TILE_X,$ICON_TILE_Z")
                mutations += CacheMutation(WORLD_MAP_INDEX, staticGroup.id, file, staticEntry, "Royal Hall world map icon", null)
            }
            val sprite = StoreArtTool.encode(iconImage())
            val currentSprite = library.data(SPRITE_INDEX, ICON_SPRITE, 0)
            when {
                currentSprite == null -> println("CREATE sprite $ICON_SPRITE (Royal Hall map icon)")
                currentSprite.contentEquals(sprite) -> println("SPRITE $ICON_SPRITE already in place")
                else -> println("REPLACE sprite $ICON_SPRITE (Royal Hall map icon redrawn)")
            }
            if (currentSprite == null || !currentSprite.contentEquals(sprite)) {
                mutations += CacheMutation(SPRITE_INDEX, ICON_SPRITE, 0, sprite, "Royal Hall map icon sprite", currentSprite?.let { CacheItemProbeTool.sha1(it) })
            }
            // Its own "Mansion" category since 2026-10-09 (MansionMapIconTool: the world map hover said "Grand Exchange").
            val element =
                MansionMapIconTool.withCategory(
                    withSprite(library.data(CONFIG_INDEX, MAP_ELEMENT_GROUP, GE_ELEMENT) ?: error("map element $GE_ELEMENT missing"), ICON_SPRITE),
                    MansionMapIconTool.categoryOf(ICON_ELEMENT)!!,
                )
            val currentElement = library.data(CONFIG_INDEX, MAP_ELEMENT_GROUP, ICON_ELEMENT)
            when {
                currentElement == null -> {
                    println("CREATE map element $ICON_ELEMENT (637 with sprite $ICON_SPRITE)")
                    mutations += CacheMutation(CONFIG_INDEX, MAP_ELEMENT_GROUP, ICON_ELEMENT, element, "Royal Hall map element", null)
                }
                currentElement.contentEquals(element) -> println("MAP ELEMENT $ICON_ELEMENT already in place")
                else -> error("map element $ICON_ELEMENT already exists with other content; refusing to overwrite it")
            }
            val carpetSprite = OsrsTextureImportTool.opaqueSprite(carpetImage())
            val currentCarpetSprite = library.data(SPRITE_INDEX, CARPET_SPRITE, 0)
            if (currentCarpetSprite == null || !currentCarpetSprite.contentEquals(carpetSprite)) {
                println("${if (currentCarpetSprite == null) "CREATE" else "REPLACE"} sprite $CARPET_SPRITE (78 carpet texture image)")
                mutations += CacheMutation(SPRITE_INDEX, CARPET_SPRITE, 0, carpetSprite, "78 carpet texture sprite", currentCarpetSprite?.let { CacheItemProbeTool.sha1(it) })
            }
            val template = library.data(TEXTURE_INDEX, SPRITE_TEXTURE_TEMPLATE, 0) ?: error("texture $SPRITE_TEXTURE_TEMPLATE missing")
            val at = OsrsTextureImportTool.spriteParamOffset(template)
            val program = template.copyOf().also { it[at] = (CARPET_SPRITE ushr 8).toByte(); it[at + 1] = CARPET_SPRITE.toByte() }
            val currentProgram = library.data(TEXTURE_INDEX, CARPET_TEXTURE, 0)
            when {
                currentProgram == null -> {
                    println("CREATE texture $CARPET_TEXTURE (sprite $CARPET_SPRITE)")
                    mutations += CacheMutation(TEXTURE_INDEX, CARPET_TEXTURE, 0, program, "78 carpet texture program", null)
                }
                currentProgram.contentEquals(program) -> println("TEXTURE $CARPET_TEXTURE already in place")
                else -> error("texture $CARPET_TEXTURE already exists with other content; refusing to overwrite it")
            }
            val materialsBytes = library.data(MATERIALS_INDEX, 0, 0) ?: error("materials table missing")
            val materials = OsrsTextureImportTool.Materials.decode(materialsBytes)
            val row = Array(OsrsTextureImportTool.MATERIAL_COLUMNS.size) { materials.rows[VARROCK_CARPET_TEXTURE]!![it].copyOf() }
            row[1][0] = 0 // small = false: a 128 px sprite
            row[7][0] = (CARPET_AVERAGE_HSL shr 8).toByte() // low-detail colour: royal purple
            row[7][1] = CARPET_AVERAGE_HSL.toByte()
            row[OsrsTextureImportTool.COL_SPEED_U][0] = 0
            row[OsrsTextureImportTool.COL_SPEED_V][0] = 0
            when {
                materials.present.size == CARPET_TEXTURE -> {
                    println("APPEND material row $CARPET_TEXTURE")
                    val updated = OsrsTextureImportTool.Materials(materials.present + true, materials.rows + arrayOf(row)).encode()
                    mutations += CacheMutation(MATERIALS_INDEX, 0, 0, updated, "materials + 78 carpet texture $CARPET_TEXTURE", CacheItemProbeTool.sha1(materialsBytes))
                }
                materials.rows.getOrNull(CARPET_TEXTURE)?.let { r -> r.indices.all { r[it].contentEquals(row[it]) } } == true -> println("MATERIAL $CARPET_TEXTURE already in place")
                else -> error("materials table has ${materials.present.size} rows; texture $CARPET_TEXTURE is taken by something else")
            }
            // The corner turret without its little guard (TURRET_MODEL_CLEAN, used by 62766).
            val turretSource = ModelArchive.read(library, TURRET_MODEL) ?: error("turret model missing")
            val (turretMesh, turretCut) = turretWithoutGuard(turretSource)
            val currentTurret = ModelArchive.read(library, TURRET_MODEL_CLEAN)
            println("MODEL $TURRET_MODEL_CLEAN = $TURRET_MODEL without its guard ($turretCut faces) ${if (currentTurret == null) "create" else if (currentTurret.contentEquals(turretMesh)) "in place" else "REPLACE"}")
            if (currentTurret == null || !currentTurret.contentEquals(turretMesh)) {
                mutations += CacheMutation(MODEL_INDEX, TURRET_MODEL_CLEAN, 0, turretMesh, "Royal Hall turret without the guard", currentTurret?.let { CacheItemProbeTool.sha1(it) })
            }
            // Its storey pieces. A piece's model id must be free or already shown by that piece's loc (never someone else's).
            TURRET_STOREY_MODELS.forEachIndexed { storey, model ->
                val piece = turretStorey(turretMesh, storey)
                val decoded = Rev667ModelDecoder.decode(piece, geometryOnly = true)
                val current = ModelArchive.read(library, model)
                if (current != null && !current.contentEquals(piece)) {
                    val loc = TURRET_STOREY_LOCS[storey]
                    val owner = library.data(LOC_INDEX, loc ushr 8, loc and 0xFF)?.let { Rev667LocType.decode(loc, it).allModels }
                    check(owner?.contains(model) == true) { "model $model is taken by something else; pick another proven-free id" }
                }
                println("MODEL $model = turret storey $storey (${decoded.vertexCount} vertices, ${decoded.faceCount} faces) ${if (current == null) "create" else if (current.contentEquals(piece)) "in place" else "REPLACE"}")
                if (current == null || !current.contentEquals(piece)) {
                    mutations += CacheMutation(MODEL_INDEX, model, 0, piece, "Royal Hall corner turret, storey $storey piece", current?.let { CacheItemProbeTool.sha1(it) })
                }
            }
            VARIANTS.forEach { v ->
                val source = library.data(LOC_INDEX, v.source ushr 8, v.source and 0xFF) ?: error("loc ${v.source} missing")
                val wanted = v.edit(source)
                val before = Rev667LocType.decode(v.source, source)
                val after = Rev667LocType.decode(v.id, wanted)
                val turretModel = TURRET_STOREY_LOCS.indexOf(v.id).let { if (it >= 0) TURRET_STOREY_MODELS[it] else TURRET_MODEL_CLEAN }
                val expectedModels = before.allModels.map { if (it == TURRET_MODEL && v.source == TURRET_LOC) turretModel else it }
                check(after.allModels == expectedModels && (v.id in WITH_OPTIONS || after.options.all { it == null || it.equals("hidden", true) })) { "variant ${v.id} is wrong" }
                check(v.id != 62779 || after.options.toList() == listOf("Climb-up", null, null, null, null)) { "bottom staircase options ${after.options.toList()}" }
                check(v.id != STAIRS_MIDDLE || after.options.toList() == listOf("Climb-up", "Climb-down", null, null, null)) { "middle staircase options ${after.options.toList()}" }
                val current = library.data(LOC_INDEX, v.id ushr 8, v.id and 0xFF)
                when {
                    current == null -> println("CREATE loc ${v.id} from ${v.source}: ${v.label} (size ${after.sizeX}x${after.sizeZ})")
                    current.contentEquals(wanted) -> return@forEach println("LOC ${v.id} already in place")
                    else -> println("REPLACE loc ${v.id} (Royal Hall variant redefined): ${v.label}")
                }
                mutations += CacheMutation(LOC_INDEX, v.id ushr 8, v.id and 0xFF, wanted, v.label, current?.let { CacheItemProbeTool.sha1(it) })
            }
            CUTS.forEach { cut ->
                val source = ModelArchive.read(library, cut.model) ?: error("model ${cut.model} missing")
                val (mesh, faces) = cutModel(source, cut.x, cut.z)
                val back = Rev667ModelDecoder.decode(mesh)
                val orig = Rev667ModelDecoder.decode(source)
                check(back.vertexCount == orig.vertexCount && back.faceCount == orig.faceCount) { "model ${cut.newModel} changed its size" }
                val currentMesh = ModelArchive.read(library, cut.newModel)
                println("MODEL ${cut.newModel} = ${cut.model} with $faces of ${orig.faceCount} faces cut (${if (currentMesh == null) "create" else if (currentMesh.contentEquals(mesh)) "in place" else "REPLACE"})")
                if (currentMesh == null || !currentMesh.contentEquals(mesh)) {
                    mutations += CacheMutation(MODEL_INDEX, cut.newModel, 0, mesh, "Royal Hall floor cut from GE paving model ${cut.model}", currentMesh?.let { CacheItemProbeTool.sha1(it) })
                }
                val def = library.data(LOC_INDEX, cut.source ushr 8, cut.source and 0xFF) ?: error("loc ${cut.source} missing")
                val wanted = withModel(cut.source, def, cut.model, cut.newModel)
                val current = library.data(LOC_INDEX, cut.id ushr 8, cut.id and 0xFF)
                when {
                    current == null -> println("CREATE loc ${cut.id} = ${cut.source} showing model ${cut.newModel}")
                    current.contentEquals(wanted) -> return@forEach println("LOC ${cut.id} already in place")
                    else -> error("loc ${cut.id} already exists with other content; refusing to overwrite it")
                }
                mutations += CacheMutation(LOC_INDEX, cut.id ushr 8, cut.id and 0xFF, wanted, "Royal Hall paving ${cut.id} (${cut.source} without the hall floor)", null)
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val tx = CacheTransaction(listOf(GAME_CACHE, FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (mode == "plan") {
            println("PLAN_ONLY transaction=${tx.id} mutations=${mutations.size} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }
}
