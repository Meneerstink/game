package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.NpcDef
import io.netty.buffer.Unpooled
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * QUEENS-2712 (owner 2026-12-27: "1 hopeless creature 2 fear reaper en de 2 queens", "pets zo eng mogelijk", "we kunnen zweefanimatie pakken van
 * wisp pet"): what the four new pets need in the cache besides [DonatorPetTool]'s follower and item.
 *
 *  - `stances`: Whisp's floating for a human body. His own frames move his own bones, so the movement is made again on the human skeleton: the
 *    stand of the weapon with the whole body going slowly up and down, and the same bent forward instead of steps. The body itself is made
 *    [QueenMeshes.LIFT] higher, so she stays off the ground in every other animation too.
 *  - `forms`: the other shapes ([FORMS]): the Hopeless creature after each of his deaths, the Ghost Queen while nothing can touch her, the three
 *    little ones that walk behind their pet, and the skeletons that crawl out of the ground. None of these has an option of its own but the
 *    shapes of the pets themselves, which keep those of the pet.
 *
 * Both write a table the server and [DonatorPetTool] read: the ids are free ones, taken when the tool runs.
 *
 * Usage: `stances [--apply] | forms [--apply]`; between the two `DonatorPetTool build --only <key>` for each pet.
 */
object QueenPetTool {
    const val STANCES_TABLE = "data/cfg/pets/pet_stances.tsv"
    const val FORMS_TABLE = "data/cfg/pets/pet_forms.tsv"
    private const val INDEX_FRAMES = 0
    private const val INDEX_BASES = 1
    private const val INDEX_SEQ = 20
    private const val INDEX_NPC = 18

    /**
     * A movement made from [source]: every frame of it ([passes] times), or its first frame [still] times, with the whole body [down] (frame
     * units, a quarter of a model's) and [bend] forward. The key is the row of the table; `<pet>_bas` rows join a pet's float and glide.
     */
    class Motion(
        val key: String,
        val source: Int,
        val passes: Int = 1,
        val still: Int = 0,
        val bend: Int = 0,
        /** The sequence's own bytes with only its frames replaced, instead of a new sequence. */
        val copies: Boolean = false,
        /** How long the last frame of a copy stays (client cycles of 20 ms), when the source's own holds it. */
        val last: Int = 0,
        val down: (Int, Int) -> Double,
    )

    /** How far she goes up and down while she floats, and bends forward when she moves. */
    private const val BOB = 9.0
    private const val BEND = 45
    private const val GROUND = QueenMeshes.LIFT / 4

    private val float = { i: Int, n: Int -> -BOB * sin(2 * PI * i / n) }

    /** What falls comes down to the ground in the first half; what rises starts below it. */
    private val fall = { i: Int, n: Int -> GROUND * minOf(1.0, 2.0 * i / n) }
    private fun rise(depth: Double) = { i: Int, n: Int -> depth * (1.0 - i.toDouble() / (n - 1)).let { it * it } }

    val MOTIONS =
        listOf(
            Motion("spooky_queen_float", 813, down = float),
            Motion("spooky_queen_glide", 813, bend = BEND, down = float),
            Motion("spooky_queen_rise", 813, still = 16, down = rise(260.0)),
            Motion("queen_fall", 836, down = fall),
            Motion("ghost_queen_float", 15416, passes = 2, down = float),
            Motion("ghost_queen_glide", 15416, passes = 2, bend = BEND, down = float),
            Motion("ghost_queen_rise", 15416, still = 16, down = rise(260.0)),
            Motion("hopeless_rise", 3822, still = 14, down = rise(85.0)),
            Motion("skeleton_rise", 5483, still = 12, down = rise(235.0)),
            // PETHD-2912 (owner 2026-12-29: "zijn voeten verdwijnen nu in de grond bij attack"): the Guard dog's movements bend legs longer than the Bulldog's. How deep
            // his lowest paw is at each frame, measured on his own body with the client's animator, is what the whole body goes up.
            grounded("scrap_bite", 6559, 0, 23, 45, 48, 39, 25, 66, 63, 54, 41, 31, 0),
            grounded("scrap_leap", 6562, 0, 11, 9, 7, 18, 17, 35, 34, 22, 20, 16, 13),
            grounded("scrap_hurt", 6557, 0, 26, 33, 48, 67, 66, 66, 67, 43, 50, 27, 0),
            grounded("scrap_fall", 6558, 0, 3, 5, 7, 14, 24, 39, 82, 119, 71, 25, 17, 25, 25, 25, 25, 25, 25, 25, 25, 25, 25, 25, 25, 25),
            // SPELER-20261229-24 (owner: "de character voeten verdwijnen soms dan onder de grond haha"): the block of the Boxing gloves goes up to 27 deeper than their
            // stance (3677).
            grounded("boxing_hurt", 3679, 0, 9, 13, 21, 27, 23, 24, 24, 24, 20, 21, 21, 21, 13, 9, 4),
            // GEKPETS-2912: Nana's blow from the sled holds its last frame for 400 seconds, and the client keeps a body where it is until its animation ends:
            // she stayed tiles behind her enemy. The same blow, with an end.
            Motion("nana_bite", 1464, copies = true, last = 14) { _, _ -> 0.0 },
        )

    /** [source] with the body lifted by [sunk] model units, frame by frame; delays, priorities and sounds stay the source's own. */
    private fun grounded(
        key: String,
        source: Int,
        vararg sunk: Int,
    ) = Motion(key, source, copies = true) { i, n ->
        require(n == sunk.size) { "$key: $n frames, ${sunk.size} measured" }
        -sunk[i].toDouble()
    }

    fun rows(path: String) = File(path).let { f -> if (!f.exists()) emptyList() else f.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') } }

    /** The BAS `stances` made for [key]. */
    fun bas(key: String): Int = rows(STANCES_TABLE).firstOrNull { it[0] == "${key}_bas" }?.get(1)?.trim()?.toInt() ?: -1

    // ---- frames --------------------------------------------------------------------------------------------------------------

    private fun smart(value: Int): ByteArray {
        if (value in -64..63) return byteArrayOf((value + 64).toByte())
        val v = value + 49152
        return byteArrayOf((v ushr 8).toByte(), v.toByte())
    }

    /** [frame] with [add] on top of the values of [slot] (x, y, z), every other byte as it is. */
    fun moved(
        frame: ByteArray,
        slot: Int,
        add: IntArray,
    ): ByteArray {
        val count = frame[3].toInt() and 0xFF
        // A frame names no slot after the last one it moves.
        if (count <= slot) return moved(frame.copyOf(3) + (slot + 1).toByte() + frame.copyOfRange(4, 4 + count) + ByteArray(slot + 1 - count) + frame.copyOfRange(4 + count, frame.size), slot, add)
        val flags = IntArray(count) { frame[4 + it].toInt() and 0xFF }
        var at = 4 + count
        fun read(): Int = if ((frame[at].toInt() and 0xFF) < 128) (frame[at++].toInt() and 0xFF) - 64 else ((((frame[at].toInt() and 0xFF) shl 8) or (frame[at + 1].toInt() and 0xFF)) - 49152).also { at += 2 }
        for (i in 0 until slot) for (bit in intArrayOf(1, 2, 4)) if (flags[i] and bit != 0) read()
        val start = at
        val own = IntArray(3) { if (flags[slot] and (1 shl it) != 0) read() else 0 }
        val next = IntArray(3) { own[it] + add[it] }
        val out = ByteArrayOutputStream()
        out.write(frame, 0, 4 + slot)
        out.write((flags[slot] and 7.inv()) or (0..2).sumOf { if (next[it] != 0) 1 shl it else 0 })
        out.write(frame, 5 + slot, start - 5 - slot)
        next.filter { it != 0 }.forEach { out.write(smart(it)) }
        out.write(frame, at, frame.size - at)
        return out.toByteArray()
    }

    /** The first slot of a skeleton that shifts (type 1) nearly every joint: the whole body. With [turns] the slot after it turns (type 2) it. */
    private fun wholeBody(
        base: ByteArray,
        turns: Boolean,
    ): Int {
        val count = base[0].toInt() and 0xFF
        fun type(slot: Int) = base[1 + slot].toInt()
        fun joints(slot: Int) = base[1 + count * 4 + slot].toInt() and 0xFF
        val shifts = (0 until count).filter { type(it) == 1 }
        val body = shifts.first { joints(it) * 10 >= shifts.maxOf(::joints) * 8 }
        check(!turns || type(body + 1) == 2) { "slot ${body + 1} does not turn the body" }
        return body
    }

    private class Seq(
        val delays: List<Int>,
        val frames: List<Pair<Int, Int>>,
    )

    /** The sequence [data] with its frames taken from frameset [group], 0 up; everything else as it is. */
    private fun withFrames(
        data: ByteArray,
        group: Int,
        last: Int,
    ): ByteArray {
        val (at, n) = framesAt(data)
        val from = at + 3 + n * 2
        return (if (last > 0) data.copyOf(from - 2) + u16(last) else data.copyOf(from)) + u16(*IntArray(n) { it }) + u16(*IntArray(n) { group }) + data.copyOfRange(from + n * 4, data.size)
    }

    /** Where opcode 1 of a sequence is, and how many frames it names. */
    private fun framesAt(data: ByteArray): Pair<Int, Int> {
        fun u8(at: Int) = data[at].toInt() and 0xFF
        var at = 0
        while (u8(at) != 1) at += when (u8(at)) { 2, 6, 7 -> 3; 5, 8, 9, 10, 11 -> 2; 14, 15, 16, 18 -> 1; else -> error("opcode ${u8(at)} before the frames") }
        return at to ((u8(at + 1) shl 8) or u8(at + 2))
    }

    /** The frames of a stand (opcode 1); the few other opcodes a stand has (priorities, where it loops) are the defaults here. */
    private fun seq(data: ByteArray): Seq {
        fun u8(at: Int) = data[at].toInt() and 0xFF
        fun u16(at: Int) = (u8(at) shl 8) or u8(at + 1)
        val (at, n) = framesAt(data)
        val from = at + 3
        return Seq((0 until n).map { u16(from + it * 2) }, (0 until n).map { u16(from + (n * 2 + it) * 2) to u16(from + (n + it) * 2) })
    }

    private fun u16(vararg values: Int) = values.flatMap { listOf((it ushr 8).toByte(), it.toByte()) }.toByteArray()

    private fun highest(
        library: CacheLibrary,
        index: Int,
    ) = library.index(index).archiveIds().max()

    /**
     * Getting up plays once (no opcode 2, where it starts again). The Hopeless creature's own fall (3827, priority 10) holds its last, see-through frame
     * for 400 seconds: only a higher priority (opcode 5) gets him up from it.
     */
    private fun ends(motion: Motion): ByteArray = if (motion.key == "hopeless_rise") byteArrayOf(5, 11) else byteArrayOf()

    /** Writes the getting up that is in the cache already once more, as [ends] says; its frames stay. */
    private fun once(apply: Boolean) {
        val ids = rows(STANCES_TABLE).associate { it[0] to it[1].trim().toInt() }
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                MOTIONS.filter { it.still > 0 }.mapNotNull { motion ->
                    val id = ids.getValue(motion.key)
                    val now = requireNotNull(library.data(INDEX_SEQ, id ushr 7, id and 0x7F))
                    val from = if (now[0].toInt() == 5) 2 else 0
                    check(now[from].toInt() == 15 && now[from + 1].toInt() == 1) { "seq $id is not one of ours" }
                    val end = from + 4 + motion.still * 6
                    val bytes = ends(motion) + now.copyOfRange(from, end) + byteArrayOf(0)
                    println("PLAN seq $id ${motion.key}: ${now.size} -> ${bytes.size} bytes")
                    if (bytes.contentEquals(now)) null else CacheMutation(INDEX_SEQ, id ushr 7, id and 0x7F, bytes, "QUEENS-2712 seq $id ${motion.key} once", CacheItemProbeTool.sha1(now))
                }
            } finally {
                library.close()
            }
        DonatorPetTool.commit(mutations, apply, "ONCE")
    }

    private fun stances(apply: Boolean) {
        val ids = rows(STANCES_TABLE).associate { it[0] to it[1].trim().toInt() }.toMutableMap()
        val todo = MOTIONS.filter { it.key !in ids }
        val mutations = ArrayList<CacheMutation>()
        val table = ArrayList<String>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            var group = highest(library, INDEX_FRAMES) + 1
            var sequence = highest(library, INDEX_SEQ).let { g -> g * 128 + library.index(INDEX_SEQ).archive(g)!!.fileIds().max() } + 1
            var stance = library.index(OsrsBasImportTool.INDEX_CONFIG).archive(OsrsBasImportTool.GROUP_BAS)!!.fileIds().max() + 1
            for (motion in todo) {
                val source = seq(requireNotNull(library.data(INDEX_SEQ, motion.source ushr 7, motion.source and 0x7F)))
                val frames = if (motion.still > 0) List(motion.still) { source.frames[0] } else List(motion.passes) { source.frames }.flatten()
                val delays = if (motion.still > 0) List(motion.still) { 3 } else List(motion.passes) { source.delays }.flatten()
                frames.forEachIndexed { i, (g, f) ->
                    val frame = requireNotNull(library.data(INDEX_FRAMES, g, f)) { "frame $g/$f missing" }
                    val base = ((frame[1].toInt() and 0xFF) shl 8) or (frame[2].toInt() and 0xFF)
                    val body = wholeBody(requireNotNull(library.data(INDEX_BASES, base, 0)), turns = motion.bend != 0)
                    val down = moved(frame, body, intArrayOf(0, motion.down(i, frames.size).roundToInt(), 0))
                    mutations += CacheMutation(INDEX_FRAMES, group, i, if (motion.bend == 0) down else moved(down, body + 1, intArrayOf(motion.bend, 0, 0)), "QUEENS-2712 ${motion.key} frame $group/$i")
                }
                // 15 = the client fills in between two frames.
                val bytes =
                    if (motion.copies) withFrames(requireNotNull(library.data(INDEX_SEQ, motion.source ushr 7, motion.source and 0x7F)), group, motion.last) else ends(motion) + byteArrayOf(15, 1) + u16(frames.size) + u16(*delays.toIntArray()) + u16(*frames.indices.toList().toIntArray()) +
                        u16(*IntArray(frames.size) { group }) + (if (motion.still > 0) byteArrayOf() else byteArrayOf(2) + u16(frames.size)) + byteArrayOf(0)
                mutations += CacheMutation(INDEX_SEQ, sequence ushr 7, sequence and 0x7F, bytes, "QUEENS-2712 seq $sequence ${motion.key}")
                println("PLAN seq $sequence ${motion.key}: frames $group (${frames.size}, from ${motion.source})")
                table += "${motion.key}\t$sequence"
                ids[motion.key] = sequence
                group++
                sequence++
            }
            for (pet in listOf("spooky_queen", "ghost_queen").filter { "${it}_bas" !in ids }) {
                val bytes = byteArrayOf(1) + u16(ids.getValue("${pet}_float"), ids.getValue("${pet}_glide")) + byteArrayOf(0)
                mutations += CacheMutation(OsrsBasImportTool.INDEX_CONFIG, OsrsBasImportTool.GROUP_BAS, stance, bytes, "QUEENS-2712 bas $stance $pet")
                table += "${pet}_bas\t$stance"
                stance++
            }
        } finally {
            library.close()
        }
        if (DonatorPetTool.commit(mutations, apply, "STANCES")) append(STANCES_TABLE, "# QUEENS-2712 movement<TAB>sequence (or bas), written by QueenPetTool stances", table)
    }

    private fun append(
        path: String,
        head: String,
        rows: List<String>,
    ) {
        if (rows.isEmpty()) return
        val file = File(path)
        file.writeText((if (file.exists()) file.readText() else "$head\n") + rows.joinToString("") { "$it\n" })
    }

    // ---- shapes --------------------------------------------------------------------------------------------------------------

    /** [pet]: a shape of that pet, made twice (his Upgraded one too); else [source] without options, [scale] large, called [name]. */
    class Form(
        val key: String,
        val scale: Int,
        val pet: String? = null,
        val source: Int = -1,
        val name: String = "",
        val faded: Boolean = false,
        /** PETS-TIERS-3012: the prayer over his head, which only this shape has (PetPrayers.icon). */
        val headIcon: Int = -1,
    )

    val FORMS =
        listOf(
            Form("hopeless_second", 56, pet = "hopeless_creature"),
            Form("hopeless_third", 40, pet = "hopeless_creature"),
            Form("ghost_faded", 80, pet = "ghost_queen", faded = true),
            Form("hand", 46, source = 8619, name = "Creeping hand"),
            Form("pup", 72, source = 7259, name = "Ghost pup"),
            Form("parasite", 24, source = 14509, name = "Little parasite"),
            Form("skeleton", 62, source = 90, name = "Skeleton"),
        ) + DonatorPetTool.HEAD_ICONS.map { (pet, icon) -> Form("${pet}_prays", 80, pet = pet, headIcon = icon) } +
            // PETS-TIERS-3012, the three of tier 5 close to death: Wrath of the Ruinous Powers, Wrath of the curses, Retribution.
            (DonatorPetTool.HEAD_ICONS.keys + "death").flatMap { pet ->
                listOf("ruinous_wrath" to 30, "wrath" to 19, "retribution" to 3).map { (name, icon) -> Form("${pet}_prays_$name", 80, pet = pet, headIcon = icon) }
            } +
            // What Cold Blooded and Death protect themselves with: the curses' Deflects and the Ruinous Dampens.
            listOf("deflect_melee" to 12, "deflect_missiles" to 14, "deflect_magic" to 13)
                .map { (name, icon) -> Form("cold_blooded_prays_$name", 80, pet = "cold_blooded", headIcon = icon) } +
            listOf("dampen_melee" to 27, "dampen_ranged" to 28, "dampen_magic" to 29).map { (name, icon) -> Form("death_prays_$name", 80, pet = "death", headIcon = icon) }

    /** The npc of [bytes] at another size, with [model] for all its models and [headIcon] over its head when given. */
    private fun resized(
        bytes: ByteArray,
        scale: Int,
        model: Int? = null,
        headIcon: Int = -1,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        for (s in DonatorPetTool.segments(bytes)) {
            if (s.opcode == 97 || s.opcode == 98 || s.opcode == 102 && headIcon >= 0) continue
            if (model != null && (s.opcode == 1 || s.opcode == ModelArchive.NPC_WIDE_MODELS)) out.write(DonatorPetTool.modelList(listOf(model), 1, ModelArchive.NPC_WIDE_MODELS))
            else out.write(bytes, s.start, s.end - s.start)
        }
        if (headIcon >= 0) out.write(byteArrayOf(102) + u16(headIcon))
        return out.toByteArray() + byteArrayOf(97) + u16(scale) + byteArrayOf(98) + u16(scale) + byteArrayOf(0)
    }

    private fun forms(apply: Boolean) {
        val made = rows(FORMS_TABLE).associate { it[0] to it[1].trim().toInt() }
        val mutations = ArrayList<CacheMutation>()
        val table = ArrayList<String>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            var free = 1 + highest(library, INDEX_NPC).let { g -> g * 128 + library.index(INDEX_NPC).archive(g)!!.fileIds().max() }
            fun put(
                key: String,
                bytes: ByteArray,
            ) {
                val id = made[key] ?: free++
                val def = NpcDef(id).also { it.decode(Unpooled.wrappedBuffer(bytes)) }
                check(def.size == 1 && def.transforms == null) { "$key is ${def.size} tiles wide" }
                val current = library.data(INDEX_NPC, id ushr 7, id and 0x7F)
                println("PLAN npc $id '${def.name}' ($key) ${def.width}/128 options=${def.options.toList().take(5)}")
                if (current == null) mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, bytes, "QUEENS-2712 npc $id $key")
                else if (!current.contentEquals(bytes)) {
                    check(key in made) { "npc $id is taken" }
                    mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, bytes, "QUEENS-2712 npc $id $key", CacheItemProbeTool.sha1(current))
                }
                if (key !in made) table += "$key\t$id"
            }
            for (form in FORMS) {
                if (form.pet == null) {
                    val source = requireNotNull(library.data(INDEX_NPC, form.source ushr 7, form.source and 0x7F))
                    val plain = NpcRenameTool.rename(NpcOptionsTool.withOptions(source, arrayOfNulls(5)), form.name, newLevel = 0).renamed
                    val bytes = ByteArrayOutputStream()
                    for (s in DonatorPetTool.segments(plain)) if (s.opcode != 60 && s.opcode != 107) bytes.write(plain, s.start, s.end - s.start)
                    // 107: the mouse goes through it, so nobody clicks it instead of the pet or the enemy.
                    put(form.key, resized(bytes.toByteArray() + byteArrayOf(107, 0), form.scale))
                    continue
                }
                val pet = DonatorPetTool.UNIQUE.first { it.key == form.pet }
                val npc = rows(DonatorPetTool.CLASSIC_PETS_TABLE).first { it[0] == pet.name }[2].trim().toInt()
                val upgraded = rows(DonatorPetTool.UPGRADES_TABLE).first { it[0].trim().toInt() == npc }[1].trim().toInt()
                val model = if (form.faded) DonatorPetTool.madeIds().getValue(DonatorPetTool.meshIdentity(pet, "faded")) else null
                put(form.key, resized(requireNotNull(library.data(INDEX_NPC, npc ushr 7, npc and 0x7F)), form.scale, model, form.headIcon))
                put("${form.key}_upgraded", resized(requireNotNull(library.data(INDEX_NPC, upgraded ushr 7, upgraded and 0x7F)), form.scale, model, form.headIcon))
            }
        } finally {
            library.close()
        }
        if (DonatorPetTool.commit(mutations, apply, "FORMS")) append(FORMS_TABLE, "# QUEENS-2712 shape<TAB>npc, written by QueenPetTool forms", table)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        when (args.getOrNull(0)) {
            "stances" -> stances("--apply" in args)
            "once" -> once("--apply" in args)
            "forms" -> forms("--apply" in args)
            else -> error("Usage: stances [--apply] | once [--apply] | forms [--apply]")
        }
    }
}
