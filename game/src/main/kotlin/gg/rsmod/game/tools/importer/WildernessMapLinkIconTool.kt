package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * WILDY-BAZEN-1512/08 (Escape Caves world map): OSRS draws its map links ('Open Map') as the round OSRS icons of AreaDefinitions
 * 13 (surface, sprite 1534) and 14 (Wilderness Dungeons, sprite 1535) - OpenRS2 2686 index 2 group 35, read 18-12-2026:
 *   area 13 = 13 0426 01 05fe 0a "Open" 08 00 07 03 11 "Map" 00 00   (category 1062, sprite 1534, no second sprite)
 *   area 14 = 13 0427 01 05ff 0a "Open" 08 00 11 "Map" 00 00         (category 1063, sprite 1535)
 * The 667 copies made by [WildernessMapOsrsTool] (templates 1044 / 66) still carried the green 667 arrows 1772/1774 and 1773/1775.
 * This tool copies the two OSRS sprites raw into the 667 sprite index (same encoding; 15x15, no alpha) and points op1 AND op2
 * (the 667 hover sprite; OSRS has none, so hover keeps the same icon) of every Wilderness link element at them. Only the elements
 * in [WildernessMapOsrsTool.LINKS] change; the 667 templates elsewhere on the map (element 66 etc.) keep their own arrows.
 *
 * Usage: java -cp <game libs> gg.rsmod.game.tools.importer.WildernessMapLinkIconTool [--apply]
 */
object WildernessMapLinkIconTool {
    const val SPRITE_INDEX = 8
    const val OSRS_SURFACE_SPRITE = 1534
    const val OSRS_DUNGEON_SPRITE = 1535

    /** Fixed 667 ids above the last used group (17949, 18-12-2026), with a gap so parallel imports that take 'first free' do not collide. */
    const val SURFACE_SPRITE = 17970
    const val DUNGEON_SPRITE = 17971

    /** The element with op1 (sprite) and op2 (hover sprite) set to [sprite]; the 667 link layout is `01 hi lo 02 hi lo ...`. */
    fun patched(element: ByteArray, sprite: Int): ByteArray {
        require(element.size > 6 && element[0].toInt() == 1 && element[3].toInt() == 2) { "unexpected map element layout" }
        val out = element.copyOf()
        out[1] = (sprite ushr 8).toByte()
        out[2] = sprite.toByte()
        out[4] = (sprite ushr 8).toByte()
        out[5] = sprite.toByte()
        return out
    }

    fun spriteFor(up: Boolean) = if (up) SURFACE_SPRITE else DUNGEON_SPRITE

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
                listOf(OSRS_SURFACE_SPRITE to SURFACE_SPRITE, OSRS_DUNGEON_SPRITE to DUNGEON_SPRITE).forEach { (osrs, local) ->
                    val bytes = source.file(SPRITE_INDEX, osrs, 0) ?: error("OSRS sprite $osrs missing from ${OsrsItemImportTool.SOURCE_CACHE}")
                    val current = library.data(SPRITE_INDEX, local, 0)
                    when {
                        current == null -> {
                            println("CREATE sprite osrs:$osrs -> 667:$local (${bytes.size} bytes)")
                            mutations += CacheMutation(SPRITE_INDEX, local, 0, bytes, "sprite osrs:$osrs -> 667:$local")
                        }
                        current.contentEquals(bytes) -> println("IN PLACE sprite $local")
                        else -> error("667 sprite $local is taken by something else - pick other ids")
                    }
                }
            }
            WildernessMapOsrsTool.LINKS.forEach { l ->
                val current = library.data(WildernessMapOsrsTool.CONFIG_INDEX, WildernessMapOsrsTool.MAP_ELEMENT_GROUP, l.element)
                    ?: error("element ${l.element} missing - run WildernessMapOsrsTool first")
                val wanted = patched(current, spriteFor(l.up))
                if (current.contentEquals(wanted)) {
                    println("IN PLACE element ${l.element}")
                } else {
                    println("REPLACE element ${l.element} -> sprite ${spriteFor(l.up)} (${l.note})")
                    mutations += CacheMutation(
                        WildernessMapOsrsTool.CONFIG_INDEX, WildernessMapOsrsTool.MAP_ELEMENT_GROUP, l.element, wanted,
                        "element ${l.element} OSRS Open Map icon ${spriteFor(l.up)}", CacheItemProbeTool.sha1(current),
                    )
                }
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY_RUN transaction=${transaction.id} mutations=${mutations.size} (pass --apply)")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} skipped=${applied.skipped} VERIFY_OK")
    }
}
