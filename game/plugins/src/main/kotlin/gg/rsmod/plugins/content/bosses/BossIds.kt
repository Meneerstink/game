package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.RspsPaths
import java.io.File

/**
 * OSRS -> local ids of everything imported for the donor bosses (DONOR-2312-BAZEN-KLEIN), read from data/cfg/bosses/ids.tsv
 * (kind, osrs, local, note), which is written from the import logs - same pattern as CoxIds. Boss code names OSRS ids only.
 *
 * There is no "same id in both caches" fallback for sequences, spotanims, npcs and locs: OSRS filled unused old ids with new content
 * (Zulrah's 5069-5073), so an id that was never imported would silently show something else. A boss stays closed until [ready].
 */
object BossIds {
    private val table: Map<String, Int> by lazy {
        val file = File(RspsPaths.data("cfg/bosses/ids.tsv"))
        if (!file.isFile) emptyMap() else parse(file.readLines())
    }

    internal fun parse(lines: List<String>): Map<String, Int> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
            val f = line.split('\t')
            val local = f.getOrNull(2)?.trim()?.toIntOrNull() ?: return@mapNotNull null
            "${f[0]}:${f[1]}" to local
        }.toMap()

    fun npc(osrs: Int): Int? = table["npc:$osrs"]
    fun seq(osrs: Int): Int? = table["seq:$osrs"]
    fun spot(osrs: Int): Int? = table["spotanim:$osrs"]
    fun loc(osrs: Int): Int? = table["loc:$osrs"]
    fun item(osrs: Int): Int? = table["item:$osrs"]
    fun region(osrs: Int): Int? = table["region:$osrs"]
    /** Sounds of 2007 (below 3800) are the same in both caches, see OsrsFxImportTool. */
    fun synth(osrs: Int): Int? = table["synth:$osrs"] ?: osrs.takeIf { it < 3800 }

    fun ready(npcs: Collection<Int> = emptyList(), regions: Collection<Int> = emptyList(), locs: Collection<Int> = emptyList(),
              seqs: Collection<Int> = emptyList(), spots: Collection<Int> = emptyList()): Boolean =
        npcs.all { npc(it) != null } && regions.all { region(it) != null } && locs.all { loc(it) != null } &&
            seqs.all { seq(it) != null } && spots.all { spot(it) != null }
}
