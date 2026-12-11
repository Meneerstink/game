package gg.rsmod.game.tools.importer

import gg.rsmod.game.RspsPaths
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/**
 * INTRO-NIEUW/18 (BOUW-3 stap 4b): writes the Character Creator v3.1 window - interface [INTERFACE_ID] (765x503, the whole
 * fixed game frame, GOEDGEKEURDE-ONTWERPEN blok CHARACTER-CREATOR-V31 (A)) and its sprites [SPRITE_BASE].. - into both
 * caches through [CacheTransaction].
 *
 * Everything the window draws was baked from the owner's approved design script itself (register/bugs/INTRO-NIEUW-notities/
 * BOUW3-ONDERZOEK: bake_creator_static.py, bake_creator_sprites.py, export_tiles.py; compose_check.py rebuilds all six
 * design screens from those parts 100% pixel-equal). gen_layout.py turns that into `bake/layout.tsv` (one line per
 * component: id, parent, kind, x, y, w, h, hidden, key=value;...) and the server's `CharacterCreatorUi.kt`; this tool only
 * encodes: the sprite pieces of `bake/export` (export.tsv order, each <= 255 colours, so the palette is EXACT - no
 * quantising and no dithering, unlike [StoreArtTool.encode]) and the components the way this revision's `Component.decode`
 * reads a legacy (version 255) component.
 *
 * Usage: `./gradlew :game:runCharacterCreatorInterfaceTool --args="[--apply] [--replace-from-journal=<tx>] [--dir=<bake>]"`
 */
object CharacterCreatorInterfaceTool {
    const val INTERFACE_ID = 1244
    const val SPRITE_BASE = 9584
    const val SPRITE_LAST = 9922

    /** INTRO-NIEUW/33: the 22x22 head icon on Account Management 1286:46/47 (was the envelope [ENVELOPE_SPRITE]). */
    const val HEAD_ICON_SPRITE = 9923
    const val ENVELOPE_SPRITE = 9568
    val ACCOUNT_ICON_COMPONENTS = listOf(46, 47)

    private const val TYPE_LAYER = 0
    private const val TYPE_RECTANGLE = 3
    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5
    private const val TYPE_MODEL = 6

    val DEFAULT_DIR = RspsPaths.root("register/bugs/INTRO-NIEUW-notities/BOUW3-ONDERZOEK/bake")

    class Row(
        val id: Int,
        val parent: Int,
        val kind: String,
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val hidden: Boolean,
        val extra: Map<String, String>,
    )

    /** `text=` is always the last key and may itself contain ';' or '='. */
    fun parseExtra(s: String): Map<String, String> {
        if (s.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        var rest = s
        while (rest.isNotEmpty()) {
            if (rest.startsWith("text=")) {
                out["text"] = rest.substring(5)
                break
            }
            val end = rest.indexOf(';').let { if (it < 0) rest.length else it }
            val kv = rest.substring(0, end)
            out[kv.substringBefore('=')] = kv.substringAfter('=')
            rest = if (end >= rest.length) "" else rest.substring(end + 1)
        }
        return out
    }

    fun readLayout(dir: File): List<Row> =
        File(dir, "layout.tsv").readLines(Charsets.UTF_8).filter { it.isNotBlank() }.map { line ->
            val f = line.split('\t', limit = 9)
            Row(f[0].toInt(), f[1].toInt(), f[2], f[3].toInt(), f[4].toInt(), f[5].toInt(), f[6].toInt(), f[7] == "1", parseExtra(f.getOrElse(8) { "" }))
        }.also { rows ->
            require(rows.map { it.id } == rows.indices.toList()) { "layout ids must be 0..${rows.size - 1} in order" }
        }

    /** export.tsv order -> sprite id SPRITE_BASE + index; returns id -> PNG file. */
    fun readSprites(dir: File): Map<Int, File> {
        val export = File(dir, "export")
        val lines = File(export, "export.tsv").readLines(Charsets.UTF_8).filter { it.isNotBlank() }
        require(SPRITE_BASE + lines.size - 1 <= SPRITE_LAST) { "${lines.size} sprites do not fit $SPRITE_BASE..$SPRITE_LAST" }
        return lines.mapIndexed { i, line -> SPRITE_BASE + i to File(export, line.substringBefore('\t') + ".png") }.toMap()
    }

    /**
     * One 667 sprite group (`IndexedImage.load`) with an EXACT palette: every visible colour of [image] gets its own entry
     * (max 255; index 0 = transparent), alpha channel kept. Black (0) is stored as 1 like [StoreArtTool.encode] (0 would
     * read as transparent in some draw paths) - one step of blue, invisible.
     */
    fun encodeExact(image: BufferedImage): ByteArray {
        val w = image.width
        val h = image.height
        val argb = image.getRGB(0, 0, w, h, null, 0, w)
        val palette = LinkedHashMap<Int, Int>()
        for (p in argb) if (p ushr 24 != 0) palette.getOrPut(p and 0xFFFFFF) { palette.size }
        require(palette.size in 1..255) { "sprite has ${palette.size} colours (1..255): split it first (export_tiles.py)" }
        val out = ByteArrayOutputStream()
        out.write(0x2) // row-major, alpha channel present
        val raster = ByteArray(w * h)
        val alpha = ByteArray(w * h)
        for (i in argb.indices) {
            val a = argb[i] ushr 24
            alpha[i] = a.toByte()
            raster[i] = if (a == 0) 0 else (palette.getValue(argb[i] and 0xFFFFFF) + 1).toByte()
        }
        out.write(raster)
        out.write(alpha)
        for (c in palette.keys) {
            val v = if (c == 0) 1 else c
            out.write((v shr 16) and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        fun p2(v: Int) {
            out.write((v shr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        p2(w)
        p2(h)
        out.write(palette.size) // palette size - 1 (entry 0 is transparent)
        p2(0)
        p2(0)
        p2(w)
        p2(h)
        p2(1)
        return out.toByteArray()
    }

    private class Out {
        val bytes = ByteArrayOutputStream()

        fun p1(v: Int) = bytes.write(v and 0xFF)

        fun p2(v: Int) {
            p1(v shr 8)
            p1(v)
        }

        fun p3(v: Int) {
            p1(v shr 16)
            p2(v)
        }

        fun p4(v: Int) {
            p2(v shr 16)
            p2(v)
        }

        fun pjstr(s: String) {
            bytes.write(s.toByteArray(Charsets.ISO_8859_1))
            p1(0)
        }
    }

    /** A legacy (version 255) component, field order of this client's `Component.decode`. */
    fun encode(r: Row, fonts: Map<String, Int>): ByteArray {
        val o = Out()
        val type =
            when (r.kind) {
                "layer" -> TYPE_LAYER
                "rect" -> TYPE_RECTANGLE
                "text" -> TYPE_TEXT
                "graphic" -> TYPE_GRAPHIC
                "model" -> TYPE_MODEL
                else -> error("component ${r.id}: unknown kind ${r.kind}")
            }
        val resize = r.extra["resize"]?.toInt() ?: 0
        val repos = r.extra["repos"]?.toInt() ?: 0
        o.p1(255)
        o.p1(type)
        o.p2(0) // clientcode
        o.p2(r.x)
        o.p2(r.y)
        o.p2(r.w)
        o.p2(r.h)
        o.p1(resize)
        o.p1(resize)
        o.p1(repos)
        o.p1(repos)
        o.p2(if (r.parent < 0) 65535 else r.parent)
        o.p1(if (r.hidden) 1 else 0)
        when (type) {
            TYPE_LAYER -> {
                o.p2(0) // scrollWidth
                o.p2(r.extra["scroll"]?.toInt() ?: 0) // scrollHeight
                o.p1(0) // click-through
            }
            TYPE_GRAPHIC -> {
                o.p4(r.extra.getValue("sprite").toInt())
                o.p2(0) // angle2d
                o.p1(0) // no tiling, alpha on
                o.p1(0) // transparency
                o.p1(0) // outline
                o.p4(0) // graphicShadow
                o.p1(0)
                o.p1(0)
                o.p4(0) // colour
            }
            TYPE_TEXT -> {
                o.p2(fonts[r.extra.getValue("font")] ?: error("component ${r.id}: font ${r.extra["font"]} unknown"))
                o.pjstr(r.extra["text"] ?: "")
                o.p1(0) // line height: font default
                o.p1(r.extra["ax"]?.toInt() ?: 0)
                o.p1(r.extra["ay"]?.toInt() ?: 0)
                o.p1(1) // shadow (the design draws every text with a 1px black shadow)
                o.p4(r.extra.getValue("col").toInt(16))
                o.p1(0) // transparency
            }
            TYPE_RECTANGLE -> {
                o.p4(r.extra.getValue("col").toInt(16))
                o.p1(1) // filled
                o.p1(0)
            }
            TYPE_MODEL -> {
                o.p2(65535) // no model: the server makes it the player's own model (IF_SETPLAYERMODEL_SELF)
                o.p1(1) // ortho2d
                o.p2(0) // origin x
                o.p2(0) // origin y
                o.p2(0) // xan
                o.p2(0) // yan
                o.p2(0) // zan
                o.p2(r.extra["zoom"]?.toInt() ?: 600)
                o.p2(65535) // no animation (server: IF_SETANIM)
            }
        }
        val ops = r.extra["ops"]?.let { listOf(it) } ?: emptyList()
        o.p3(if (ops.isEmpty()) 0 else 0x2) // op 1 baked on (IF_BUTTON1), like 729 comp 19
        o.p1(0) // no op keys
        o.pjstr("") // opBase
        o.p1(ops.size)
        ops.forEach { o.pjstr(it) }
        o.pjstr("") // pauseText
        o.p1(0)
        o.p1(0)
        o.p1(0)
        o.pjstr("") // targetVerb
        repeat(20) { o.p1(0) } // no hooks
        repeat(5) { o.p1(0) } // no transmit lists
        return o.bytes.toByteArray()
    }

    @JvmStatic
    /** 1286 component -> (old string, new string); the op of layer 44 is its right-click/left-click text */
    val ACCOUNT_STRINGS =
        mapOf(
            AccountLogoutInterfaces.INBOX_TEXT to (listOf("Inbox: 0 unread messages") to "Appearance: change your look"),
            AccountLogoutInterfaces.VIEW_INBOX to (listOf("View Inbox") to "Character customization"),
            // INTRO-NIEUW/34 (11-12): one line ran over the icons left and right of the 136 px button -> two lines
            48 to (listOf("View Inbox", "Character customization") to "Character<br>customization"),
        )

    /** Replaces the one 0-terminated cp1252 string [old] in a legacy component; idempotent (already [new] = unchanged). */
    fun replaceString(
        bytes: ByteArray,
        old: String,
        new: String,
        label: String,
    ): ByteArray = replaceString(bytes, listOf(old), new, label)

    /** As above, from whichever one of [olds] the component holds (an earlier version of the patch included). */
    fun replaceString(
        bytes: ByteArray,
        olds: List<String>,
        new: String,
        label: String,
    ): ByteArray {
        val cs = Charsets.ISO_8859_1
        fun find(s: String): List<Int> {
            val needle = s.toByteArray(cs) + 0
            return (0..bytes.size - needle.size).filter { i -> needle.indices.all { bytes[i + it] == needle[it] } }
        }
        if (find(new).size == 1 && olds.all { find(it).isEmpty() }) return bytes
        val hits = olds.map { it to find(it) }.filter { it.second.isNotEmpty() }
        check(hits.size == 1 && hits[0].second.size == 1) { "$label: ${olds.joinToString(" / ") { "'$it'" }} found ${hits.map { it.second.size }}x, expected one of them once" }
        val (old, at) = hits[0]
        val i = at[0]
        return bytes.copyOfRange(0, i) + new.toByteArray(cs) + bytes.copyOfRange(i + old.length, bytes.size)
    }

    /**
     * Points a legacy graphic component from sprite [old] to [new] (the 4-byte sprite id, found exactly once);
     * idempotent (already [new] = unchanged).
     */
    fun replaceSprite(
        bytes: ByteArray,
        old: Int,
        new: Int,
        label: String,
    ): ByteArray {
        fun be(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
        fun find(v: Int): List<Int> {
            val needle = be(v)
            return (0..bytes.size - 4).filter { i -> needle.indices.all { bytes[i + it] == needle[it] } }
        }
        if (find(new).size == 1 && find(old).isEmpty()) return bytes
        val at = find(old)
        check(at.size == 1) { "$label: sprite $old found ${at.size}x, expected once" }
        return bytes.copyOf().also { be(new).copyInto(it, at[0]) }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val dir = File(args.firstOrNull { it.startsWith("--dir=") }?.substringAfter('=') ?: DEFAULT_DIR)
        val previous =
            args.firstOrNull { it.startsWith("--replace-from-journal=") }?.substringAfter('=')
                ?.let(LootKeyInterfaceImportTool::journalIntendedSha1s) ?: emptyMap()
        val rows = readLayout(dir)
        val sprites = readSprites(dir)
        val used = rows.mapNotNull { it.extra["sprite"]?.toInt() }.toSet()
        require(used.all { it in sprites }) { "layout uses sprites that are not exported: ${used - sprites.keys}" }
        val fonts =
            com.displee.cache.CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0]).let { library ->
                try {
                    LootKeyInterfaceImportTool.fonts(library)
                } finally {
                    library.close()
                }
            }
        println("FONTS p11=${fonts.p11} p12=${fonts.p12} b12=${fonts.b12}  components=${rows.size} sprites=${sprites.size}")
        val fontIds = mapOf("p11" to fonts.p11, "p12" to fonts.p12, "b12" to fonts.b12)
        val mutations = mutableListOf<CacheMutation>()
        sprites.forEach { (id, png) ->
            val image = ImageIO.read(png) ?: error("cannot read $png")
            // getRGB straight from the PNG is exact; drawing it onto a new ARGB image first blends semi-transparent pixels
            // (SrcOver rounding) into new colours (263 > 255 on 11-12)
            mutations +=
                CacheMutation(
                    LootKeyInterfaceImportTool.INDEX_SPRITES, id, 0, encodeExact(image), "creator sprite $id ${png.name}",
                    expectedCurrentSha1 = previous["idx${LootKeyInterfaceImportTool.INDEX_SPRITES}_grp${id}_file0"],
                )
        }
        rows.forEach { r ->
            mutations +=
                CacheMutation(
                    LootKeyInterfaceImportTool.INDEX_INTERFACES, INTERFACE_ID, r.id, encode(r, fontIds), "interface $INTERFACE_ID:${r.id} ${r.kind}",
                    expectedCurrentSha1 = previous["idx${LootKeyInterfaceImportTool.INDEX_INTERFACES}_grp${INTERFACE_ID}_file${r.id}"],
                )
        }
        // INTRO-NIEUW/26: Account Management 'View Inbox' -> 'Character customization' (text 1286:43/48, op of layer 1286:44)
        com.displee.cache.CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0]).let { library ->
            try {
                ACCOUNT_STRINGS.forEach { (comp, change) ->
                    val now = requireNotNull(library.data(LootKeyInterfaceImportTool.INDEX_INTERFACES, AccountLogoutInterfaces.ACCOUNT, comp)) {
                        "${AccountLogoutInterfaces.ACCOUNT}:$comp missing"
                    }
                    val next = replaceString(now, change.first, change.second, "${AccountLogoutInterfaces.ACCOUNT}:$comp")
                    if (!next.contentEquals(now)) {
                        mutations +=
                            CacheMutation(
                                LootKeyInterfaceImportTool.INDEX_INTERFACES, AccountLogoutInterfaces.ACCOUNT, comp, next,
                                "account $comp '${change.second}'",
                                expectedCurrentSha1 =
                                    previous["idx${LootKeyInterfaceImportTool.INDEX_INTERFACES}_grp${AccountLogoutInterfaces.ACCOUNT}_file$comp"]
                                        ?: java.security.MessageDigest.getInstance("SHA-1").digest(now).joinToString("") { "%02x".format(it) },
                            )
                    }
                }
                // INTRO-NIEUW/33: own head icon instead of the envelope
                val icon = ImageIO.read(File(dir, "account_head_icon.png")) ?: error("cannot read account_head_icon.png in $dir")
                val iconBytes = encodeExact(icon)
                val iconNow = library.data(LootKeyInterfaceImportTool.INDEX_SPRITES, HEAD_ICON_SPRITE, 0)
                if (iconNow == null || !iconNow.contentEquals(iconBytes)) {
                    mutations +=
                        CacheMutation(
                            LootKeyInterfaceImportTool.INDEX_SPRITES, HEAD_ICON_SPRITE, 0, iconBytes, "account head icon $HEAD_ICON_SPRITE",
                            expectedCurrentSha1 = previous["idx${LootKeyInterfaceImportTool.INDEX_SPRITES}_grp${HEAD_ICON_SPRITE}_file0"],
                        )
                }
                ACCOUNT_ICON_COMPONENTS.forEach { comp ->
                    val now = requireNotNull(library.data(LootKeyInterfaceImportTool.INDEX_INTERFACES, AccountLogoutInterfaces.ACCOUNT, comp)) {
                        "${AccountLogoutInterfaces.ACCOUNT}:$comp missing"
                    }
                    val next = replaceSprite(now, ENVELOPE_SPRITE, HEAD_ICON_SPRITE, "${AccountLogoutInterfaces.ACCOUNT}:$comp")
                    if (!next.contentEquals(now)) {
                        mutations +=
                            CacheMutation(
                                LootKeyInterfaceImportTool.INDEX_INTERFACES, AccountLogoutInterfaces.ACCOUNT, comp, next,
                                "account $comp head icon",
                                expectedCurrentSha1 =
                                    previous["idx${LootKeyInterfaceImportTool.INDEX_INTERFACES}_grp${AccountLogoutInterfaces.ACCOUNT}_file$comp"]
                                        ?: java.security.MessageDigest.getInstance("SHA-1").digest(now).joinToString("") { "%02x".format(it) },
                            )
                    }
                }
            } finally {
                library.close()
            }
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.take(20).forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked (${errors.size}); nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID (${rows.size} components) and sprites ${sprites.keys.min()}..${sprites.keys.max()}")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        if (problems.isEmpty()) {
            println("VERIFY_OK transaction=${transaction.id}")
        } else {
            problems.forEach { println("  VERIFY_PROBLEM: $it") }
            error("verify failed")
        }
    }
}
