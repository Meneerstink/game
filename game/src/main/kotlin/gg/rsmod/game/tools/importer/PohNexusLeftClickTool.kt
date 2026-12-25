package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.VarbitDef
import io.netty.buffer.Unpooled
import java.io.ByteArrayOutputStream

/**
 * SPELER-20261225-2 (owner 25-12: 'portal nexus configuration doet niks ik heb lumby gedaan als moet ik em zien op de nexus op left
 * click'). The choice was stored and the left click used it, but the nexus kept saying "Teleport" (as OSRS 33410 does), so nothing
 * showed it. ADAPTED on the owner's word, with the jewellery box's technique ([JewelleryBoxLastTool], OSRS 37520..): the nexus
 * (loc 62925, ops [Teleport, Teleport Menu, Configuration]) becomes a multiloc over one appended private varp:
 *  - child 0 = the nexus as it is (no left-click teleport: "Teleport" opens the menu);
 *  - child n = the nexus with op1 = the n-th name of [NAMES], e.g. "Lumbridge";
 *  - the nexus itself keeps its ops (the server binds them on the base id).
 * The server finds varp + children from the cache itself (PohNexusLeftClick.sync).
 *
 * Usage (zetlive klaar-regel 'cache: PohNexusLeftClickTool'): no argument = plan, `--apply` = CacheTransaction on both caches.
 * Running it again after the apply is a no-op (the nexus already has opcode 242).
 */
object PohNexusLeftClickTool {
    const val NEXUS = 62925
    const val OP1 = 30
    val OPTIONS = listOf("Teleport", "Teleport Menu", "Configuration", null, null)

    /** The distinct names of the nexus rows (PohTeleportUi.NEXUS_ROWS; test PohNexusLeftClickTests keeps them equal); varp value = index + 1. */
    val NAMES =
        listOf(
            "Varrock", "Mobilising Armies", "Lumbridge", "Falador", "Camelot", "Ardougne", "Watchtower", "Trollheim", "Ape Atoll",
            "Paddewwa", "Senntisten", "Kharyrll", "Lassar", "Dareeyak", "Carrallangar", "Annakarl", "Ghorrock",
            "Moonclan", "Ourania", "Waterbirth", "Barbarian", "Khazard", "Fishing Guild", "Catherby", "Ice Plateau", "South Falador", "North Ardougne",
            "Edgeville", "Karamja", "Draynor Village", "Al Kharid",
            "Burthorpe", "Barbarian Outpost", "Gamers' Grotto", "Corporeal Beast",
            "Duel Arena", "Castle Wars", "Ferox Enclave",
            "Mining Guild", "Crafting Guild", "Cooking Guild",
            "Warriors' Guild", "Champions' Guild", "Monastery", "Ranging Guild",
            "Miscellania", "Grand Exchange",
            "Sumona", "Slayer Tower", "Fremennik Slayer Dungeon", "Tarn's Lair",
            "Home", "Rimmington", "Taverley", "Pollnivneach", "Rellekka", "Brimhaven", "Yanille",
            "Digsite", "Feldip Hills", "Pest Control", "Piscatoris", "Lumberyard",
        )

    /** [bytes] (a rev-667 LocType) with op1 replaced by [name]. */
    fun withOp1(id: Int, bytes: ByteArray, name: String): ByteArray {
        val def = Rev667LocType.decode(id, bytes)
        val at = def.opcodes.indexOf(OP1)
        check(at >= 0) { "loc $id has no op1" }
        val start = def.opcodeOffsets[at]
        val end = def.opcodeOffsets.getOrNull(at + 1) ?: (bytes.size - 1)
        val record = ByteArrayOutputStream().use { out ->
            out.write(OP1)
            name.forEach { out.write(it.code) }
            out.write(0)
            out.toByteArray()
        }
        return bytes.copyOfRange(0, start) + record + bytes.copyOfRange(end, bytes.size)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = args.any { it == "--apply" || it == "apply" }
        val libraries = OsrsItemImportTool.TARGETS.map { CacheLibrary(it) }
        val mutations = mutableListOf<CacheMutation>()
        try {
            val current = libraries[0].data(JewelleryBoxLastTool.LOC_INDEX, NEXUS ushr 8, NEXUS and 255) ?: error("loc $NEXUS absent")
            val before = Rev667LocType.decode(NEXUS, current)
            println("CURRENT loc $NEXUS '${before.name}' options=${before.options.toList()} bytes=${current.size}")
            if (242 in before.opcodes || 77 in before.opcodes || 92 in before.opcodes) {
                println("ALREADY loc $NEXUS is a multiloc - nothing to do")
                return
            }
            check(before.name == "Portal Nexus" && before.options.toList() == OPTIONS) {
                "loc $NEXUS is '${before.name}' ${before.options.toList()} - expected the Portal Nexus $OPTIONS; refusing"
            }
            libraries.drop(1).forEach { other ->
                check(other.data(JewelleryBoxLastTool.LOC_INDEX, NEXUS ushr 8, NEXUS and 255)?.contentEquals(current) == true) { "loc $NEXUS differs between the two caches; refusing" }
            }
            fun highestLoc(cache: CacheLibrary): Int = cache.index(JewelleryBoxLastTool.LOC_INDEX).archiveIds().maxOf { group ->
                cache.index(JewelleryBoxLastTool.LOC_INDEX).archive(group)!!.fileIds().maxOfOrNull { (group shl 8) or it } ?: -1
            }
            val firstChild = libraries.maxOf(::highestLoc) + 1
            var varp = libraries.maxOf { it.index(2).archive(16)!!.fileIds().maxOrNull() ?: -1 } + 1
            libraries.forEach { cache -> cache.index(22).archiveIds().forEach { group ->
                val archive = cache.index(22).archive(group)!!
                archive.fileIds().forEach { file ->
                    val bytes = archive.file(file)!!.data ?: return@forEach
                    val def = VarbitDef((group shl 10) or file).also { it.decode(Unpooled.wrappedBuffer(bytes)) }
                    varp = maxOf(varp, def.varp + 1)
                }
            } }
            check(varp < 10000) { "no append-only varp below 10000" }
            val names = NAMES
            check(names.isNotEmpty() && names.distinct().size == names.size) { "destinations missing or duplicated: $names" }
            val children = (listOf<String?>(null) + names).mapIndexed { i, name ->
                val id = firstChild + i
                val bytes = if (name == null) current else withOp1(NEXUS, current, name)
                val decoded = Rev667LocType.decode(id, bytes)
                check(decoded.options.toList() == listOf(name ?: "Teleport") + OPTIONS.drop(1) && decoded.allModels == before.allModels &&
                    decoded.name == before.name && decoded.sizeX == before.sizeX && decoded.sizeZ == before.sizeZ) { "child $id '$name' re-decode mismatch" }
                libraries.forEach { check(it.data(JewelleryBoxLastTool.LOC_INDEX, id ushr 8, id and 255) == null) { "loc $id already exists; refusing" } }
                mutations += CacheMutation(JewelleryBoxLastTool.LOC_INDEX, id ushr 8, id and 255, bytes, "portal nexus child $id = ${name ?: "(none set)"} (SPELER-20261225-2)")
                id
            }
            val box = JewelleryBoxLastTool.append(current, JewelleryBoxLastTool.multiloc(varp, children))
            val after = Rev667LocType.decode(NEXUS, box)
            check(after.options.toList() == before.options.toList() && after.allModels == before.allModels) { "nexus re-decode mismatch" }
            val serverDef = gg.rsmod.game.fs.def.ObjectDef(NEXUS).also { it.decode(Unpooled.wrappedBuffer(box)) }
            check(serverDef.varp == varp && serverDef.varbit == -1 && serverDef.transforms?.toList()?.take(children.size) == children) {
                "server ObjectDef reads varp=${serverDef.varp} varbit=${serverDef.varbit} transforms=${serverDef.transforms?.toList()}"
            }
            libraries.forEach { check(it.data(2, 16, varp) == null) { "varp $varp already exists; refusing" } }
            mutations += CacheMutation(2, 16, varp, byteArrayOf(0), "portal nexus left-click varp $varp (SPELER-20261225-2)")
            mutations += CacheMutation(JewelleryBoxLastTool.LOC_INDEX, NEXUS ushr 8, NEXUS and 255, box, "portal nexus $NEXUS multiloc over varp $varp (SPELER-20261225-2)",
                CacheItemProbeTool.sha1(current))
            println("INTENDED varp=$varp children=${children.first()}..${children.last()} (${children.size}) destinations=${names.size}")
            val tx = CacheTransaction(OsrsItemImportTool.TARGETS, mutations)
            val preflight = tx.preflight()
            preflight.forEach { println("PREFLIGHT $it") }
            val blocking = tx.blockingErrors(preflight)
            blocking.forEach { println("BLOCKING: $it") }
            if (!apply) {
                println("PLAN_ONLY transaction=${tx.id} (nothing written)")
                return
            }
            check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
            val result = tx.apply(preflight)
            println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
            val verify = tx.verify()
            verify.forEach { println("VERIFY_ERROR: $it") }
            if (verify.isNotEmpty()) { tx.rollback(); error("verify failed and rolled back; journal ${tx.journalDir}") }
            println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
        } finally {
            libraries.forEach { it.close() }
        }
    }
}
