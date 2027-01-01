package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * STORE-INHOUD-2912 (owner 28-12/29-12: "CHESTS GEKOZEN 1 en 2"): the two chests the keys of the 78 Store open. Both are OSRS's "Deadman chest"
 * (loc 27290, model 29746) in the colours of his plate: black and red with a white skull, and gold and black with a golden skull.
 * Usage: `StoreKeyChestTool [--apply]`, both caches, one transaction; a second run writes the same locs again.
 */
object StoreKeyChestTool {
    const val OSRS_LOC = 27290

    class Chest(val name: String, val record: String, val gold: Boolean)

    val CHESTS = listOf(Chest("Deadman Chest", "store_deadman_chest", false), Chest("Fortune Chest", "store_fortune_chest", true))

    /** [colour] of the OSRS model in the colours of his plate (kistplaat.py, c1): eyes, the chest itself (7,4), its bands (6,*), the skull. */
    fun recolour(
        colour: Int,
        gold: Boolean,
    ): Int {
        val hue = colour shr 10
        val saturation = colour shr 7 and 7
        val light = colour and 127

        fun hsl(
            h: Int,
            s: Int,
            l: Double,
        ) = h shl 10 or (s shl 7) or l.coerceIn(2.0, 122.0).toInt()
        return when {
            light == 0 -> hsl(0, 7, 48.0)
            hue == 7 && saturation == 4 -> if (gold) hsl(7, 6, light + 16.0) else hsl(0, 0, light * 0.42 + 2)
            hue == 6 -> if (gold) hsl(0, 0, light * 0.5 + 3) else hsl(0, 7, light + 2.0)
            else -> if (gold) hsl(7, 6, light * 0.62) else hsl(10, 0, light.toDouble())
        }
    }

    private fun IntArray?.orNone(): List<Int> = this?.toList().orEmpty()

    @JvmStatic
    fun main(args: Array<String>) {
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val known = OsrsFxImportTool.existingFx(assetMap)
        val records = ArrayList<Triple<String, Int, Int>>()
        val mutations = ArrayList<CacheMutation>()
        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { modern ->
            val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
            try {
                val source = modern.files(ModernCacheReader.INDEX_CONFIG, 6)[OSRS_LOC] ?: error("OSRS loc $OSRS_LOC missing")
                val osrsModel = ModernObjectDef.decode(OSRS_LOC, source).models.single()
                val model = ModernModelDecoder.decode(modern.file(FeroxImportTool.MODEL_INDEX, osrsModel, 0) ?: error("model $osrsModel missing"))
                val localModel =
                    known["osrs_loc_model:$osrsModel"] ?: run {
                        val census = ModelNamespaceCensusTool.census(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE, assetMap)
                        val id = (census.provenFreeHoles.asSequence() + census.safeFreeRange.asSequence()).first()
                        mutations += CacheMutation(FeroxImportTool.MODEL_INDEX, id, 0, Rev667ModelEncoder.encode(model), "osrs loc model $osrsModel -> $id")
                        records += Triple("osrs_loc_model", osrsModel, id)
                        id
                    }
                val colours = (0 until model.faceCount).map { model.faceColour[it].toInt() and 0xFFFF }.distinct().sorted()
                var next = (Rev667RegionProbeTool.locTypes(library).keys.maxOrNull() ?: -1) + 1
                CHESTS.forEach { chest ->
                    val def = ModernObjectDef.decode(OSRS_LOC, source)
                    // The OSRS loc recolours its model already; his plate starts from what that looks like.
                    val osrs = def.recolourFind.orNone().zip(def.recolourReplace.orNone()).associate { (a, b) -> (a and 0xFFFF) to (b and 0xFFFF) }
                    def.name = chest.name
                    def.options[0] = "Open"
                    def.options[1] = "Rewards"
                    for (i in 2 until def.options.size) def.options[i] = null
                    def.recolourFind = colours.toIntArray()
                    def.recolourReplace = colours.map { recolour(osrs[it] ?: it, chest.gold) }.toIntArray()
                    val previous = known["${chest.record}:$OSRS_LOC"]
                    val id = previous ?: next++
                    val bytes = Rev667LocType.encodeFromModern(def, { localModel }, ArrayList())
                    val current = previous?.let { library.data(FeroxImportTool.LOC_INDEX, it ushr 8, it and 0xFF) }
                    mutations +=
                        CacheMutation(
                            FeroxImportTool.LOC_INDEX, id ushr 8, id and 0xFF, bytes, "${chest.name} -> $id",
                            expectedCurrentSha1 = current?.let { CacheItemProbeTool.sha1(it) },
                        )
                    if (previous == null) records += Triple(chest.record, OSRS_LOC, id)
                    println("PLAN ${chest.name} loc $id model $osrsModel -> $localModel size ${def.sizeX}x${def.sizeY} colours ${colours.size}")
                }
            } finally {
                library.close()
            }
        }
        val transaction = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = transaction.preflight()
        check(transaction.blockingErrors(preflight).isEmpty()) { transaction.blockingErrors(preflight).joinToString("\n") }
        println("PREFLIGHT_OK transaction=${transaction.id} writes=${mutations.size}")
        if ("--apply" !in args) return println("DRY_RUN")
        val result = transaction.apply(preflight)
        check(transaction.verify().isEmpty()) { "verify failed ${transaction.id}: ${transaction.rollback()}" }
        if (records.isNotEmpty()) {
            val text = assetMap.readText().let { if (it.endsWith("\n")) it else "$it\n" }
            assetMap.writeText(
                text + records.joinToString("") { (kind, upstream, local) ->
                    "  - fx_kind: $kind\n    upstream_fx_id: $upstream\n    local_fx_id: $local\n    status: IMPORTED_BY_STORE_KEY_CHEST_TOOL\n    transaction: ${transaction.id}\n"
                },
            )
        }
        println("VERIFY_OK applied=${result.applied} skipped=${result.skipped}")
    }
}
