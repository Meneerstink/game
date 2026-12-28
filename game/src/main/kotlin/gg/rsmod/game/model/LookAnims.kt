package gg.rsmod.game.model

import gg.rsmod.game.RspsPaths
import gg.rsmod.game.fs.def.AnimDef
import java.io.File

/**
 * UITERLIJK-667 (owner 28-12-2026: "alleen de uiterlijken ... de combat stats van monsters blijven allemaal t zelfde"): an imported OSRS
 * monster that wears its rev-667 model needs the rev-667 movements, because an OSRS sequence moves another skeleton. The combat code keeps
 * its OSRS sequence ids (they carry the attack timing and the sounds); only the sequence that is SENT to the clients is translated here.
 *
 * `data/cfg/look667/anims.tsv`: npc, OSRS sequence (local id), sequence that is shown, remark. Written by `plan_npcs.py` together with
 * the npc looks ([gg.rsmod.game.tools.importer.Look667Tool]). An empty or missing file = every monster moves as before.
 */
object LookAnims {
    private val table: Map<Long, Int> by lazy { read(File(RspsPaths.data("cfg/look667/anims.tsv"))) }

    fun read(file: File): Map<Long, Int> =
        if (!file.exists()) emptyMap()
        else file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.associate { key(it[0].toInt(), it[1].toInt()) to it[2].toInt() }

    /** `newnpcs.tsv`: npc -> its copy with the rev-667 look (columns: copy, npc, name). */
    fun copies(): Map<Int, Int> =
        File(RspsPaths.data("cfg/look667/newnpcs.tsv")).let { f -> if (f.exists()) f.readLines() else emptyList() }
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.associate { it[1].toInt() to it[0].toInt() }

    private fun key(npc: Int, anim: Int) = (npc.toLong() shl 32) or anim.toLong()

    /** The sequence npc [npc] shows for sequence [anim]: its rev-667 one, or [anim] itself. */
    fun of(npc: Int, anim: Int): Int = if (anim < 0) anim else table[key(npc, anim)] ?: anim

    /**
     * How an npc's death is shown: the ticks until it is gone and the ticks its body stays in sight. [timer] is the time the OSRS sequence
     * takes; a rev-667 death that plays longer gets the time it needs, a shorter one is hidden when it ends (the client would draw the npc
     * standing again).
     */
    fun deathTicks(timer: Int, shown: AnimDef): Pair<Int, Int> {
        val needed = ((shown.playedFrameLength + 29) / 30).coerceAtLeast(1)
        val drawn = if (shown.loopOffset > 0) Int.MAX_VALUE else (shown.frameLength / 30).coerceAtLeast(1)
        val total = maxOf(timer, minOf(needed, drawn))
        return total to minOf(total, drawn)
    }
}
