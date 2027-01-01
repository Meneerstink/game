package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.NpcDef
import io.netty.buffer.Unpooled
import java.io.File

/**
 * HANDIG-0101 (owner 2027-01-01), the two things the client reads from the cache:
 * - Slayer Rewards, Buy: the Herb sack and the Ash sanctifier are in the two free places, Hexcrest and Focus sight in two new ones behind all
 *   other parts of the window. Menus and places are baked; the server sets the item and the price itself.
 * - "Metamorphosis" on every 667 pet that has more than one form ([PetForms667]), its Upgraded copy included.
 * What is already there is skipped; anything unexpected stops the tool before it writes.
 * Usage: UsefulItemsCacheTool [--apply] (bare = plan; --apply only with the servers on 50015/50016 stopped, as zetlive.sh does).
 */
object UsefulItemsCacheTool {
    private val T = SlayerRewardsInterfaceImportTool
    private val D = DeathsOfficeInterfaceImportTool
    const val UPGRADES = "./data/cfg/pets/pet_upgrades.tsv"

    /** The menu slots to try, in the OSRS order: most OSRS pets have Metamorphosis fourth. */
    private val FREE_SLOTS = intArrayOf(3, 2, 4)

    /** [current] gives a component's bytes, null where the window has none yet. */
    fun shopMutations(
        fonts: LootKeyInterfaceImportTool.Fonts,
        current: (Int) -> ByteArray?,
    ): List<CacheMutation> =
        (0 until T.BUY_SLOTS).flatMap { slot ->
            val item = T.BUY.getOrNull(slot)
            listOf(T.buyPicture(slot, item) to T.buyPicture(slot, null), T.buyPrice(slot, fonts).let { it to it }).mapNotNull { (wanted, empty) ->
                val bytes = D.encode(wanted)
                val now = current(wanted.id)
                if (now != null && now.contentEquals(bytes)) return@mapNotNull null
                if (slot < T.BUY_OLD_SLOTS) {
                    check(now != null && now.contentEquals(D.encode(empty))) { "interface ${T.INTERFACE_ID}:${wanted.id} is neither the empty place nor ${item?.name}" }
                } else {
                    check(now == null) { "interface ${T.INTERFACE_ID}:${wanted.id} is already something else" }
                }
                CacheMutation(D.INDEX_INTERFACES, T.INTERFACE_ID, wanted.id, bytes, "Slayer Rewards Buy $slot: ${item?.name}", now?.let { CacheItemProbeTool.sha1(it) })
            }
        }

    /** The npcs of every form and of their Upgraded copies. */
    fun petNpcs(
        forms: List<List<PetForms667.Form>> = PetForms667.load(),
        upgrades: File = File(UPGRADES),
    ): List<Int> {
        val upgraded = upgrades.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.associate { it[0].toInt() to it[1].toInt() }
        return forms.flatten().flatMap { listOfNotNull(it.npc, upgraded[it.npc]) }.distinct()
    }

    fun petMutations(
        npcs: List<Int>,
        current: (Int) -> ByteArray?,
    ): List<CacheMutation> =
        npcs.mapNotNull { id ->
            val now = current(id) ?: error("npc $id missing")
            val def = NpcDef(id).also { it.decode(Unpooled.wrappedBuffer(now)) }
            val options = Array<String?>(5) { def.options.getOrNull(it)?.takeIf { o -> o.isNotEmpty() } }
            if (PetForms667.OPTION in options) return@mapNotNull null
            check(options.any { it.equals("Pick-up", ignoreCase = true) }) { "npc $id '${def.name}' is no pet: ${options.toList()}" }
            val slot = FREE_SLOTS.firstOrNull { options[it] == null } ?: error("npc $id '${def.name}' has no free option: ${options.toList()}")
            options[slot] = PetForms667.OPTION
            val patched = NpcOptionsTool.withOptions(now, options)
            val after = NpcDef(id).also { it.decode(Unpooled.wrappedBuffer(patched)) }
            check(after.name == def.name && after.size == def.size && after.basId == def.basId && after.options.take(5).map { it?.ifEmpty { null } } == options.toList()) {
                "npc $id re-encode mismatch"
            }
            CacheMutation(NpcOptionsTool.INDEX_NPC, id ushr 7, id and 0x7F, patched, "npc $id '${def.name}' ${options.toList()}", CacheItemProbeTool.sha1(now))
        }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                shopMutations(LootKeyInterfaceImportTool.fonts(library)) { library.data(D.INDEX_INTERFACES, T.INTERFACE_ID, it) } +
                    petMutations(petNpcs()) { library.data(NpcOptionsTool.INDEX_NPC, it ushr 7, it and 0x7F) }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        mutations.forEach { println("PLAN ${it.label}") }
        val tx = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = tx.preflight()
        val blocking = tx.blockingErrors(plan)
        blocking.forEach { println("BLOCKING: $it") }
        check(blocking.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) return println("PLAN_ONLY transaction=${tx.id} mutations=${mutations.size} (nothing written)")
        val result = tx.apply(plan)
        val problems = tx.verify()
        if (problems.isNotEmpty()) {
            println("ROLLED_BACK ${tx.rollback()}")
            error("verify failed: $problems")
        }
        println("VERIFY_OK transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
    }
}
