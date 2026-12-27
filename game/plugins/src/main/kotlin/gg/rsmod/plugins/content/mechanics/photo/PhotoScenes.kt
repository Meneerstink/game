package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.Tile
import java.io.File

/**
 * FOTO-SCENES2-2512 (owner 25-12 'de huidige scenes weghalen en vervangen met betere', 'net echt', 'behandel t als professional grafisch
 * designer'): the ready-made photo scenes. Every scene is composed by hand: who stands where, in which gear, what he does, what they say to
 * each other, where the camera stands and how the light is.
 *
 * They live in data/cfg/photo-scenes.txt, which is read again when it changed, so a scene can be polished in the game without a new build.
 * Everything in it is relative to `at` (east, north). The format is explained at the top of that file.
 */
object PhotoScenes {
    const val PATH = "./data/cfg/photo-scenes.txt"

    /** One bot: [dx]/[dz] from the middle of the scene and its settings (kit, wear, skull, pray, do ...). */
    class Cast(val dx: Int, val dz: Int, val settings: Map<String, String>) {
        operator fun get(key: String): String? = settings[key]
    }

    /** A monster or person put down for the scene; [npc] = -1 is the monster he chose from [PhotoScene.choices]. */
    class Extra(val npc: Int, val dx: Int, val dz: Int, val settings: Map<String, String>)

    class Prop(val loc: Int, val dx: Int, val dz: Int, val type: Int, val rot: Int)

    /** [second] after the start [bot] (1 = the first) says [text]; bot 0 = a line in his own chat box. */
    class Line(val second: Double, val bot: Int, val text: String, /** The emote with it ("... {LAUGH}"), "" = none, null = what fits the words. */ val gesture: String? = null)

    /** Camera at [x], [z] tiles from the middle and [y] tiles high, looking at [toX], [toZ], [toY]. */
    class Shot(val x: Double, val z: Double, val y: Double, val toX: Double, val toZ: Double, val toY: Double, val roll: Int)

    class Drop(val item: String, val amount: Int, val dx: Int, val dz: Int)

    class PhotoScene(val key: String, private val values: Map<String, List<String>>) {
        fun value(name: String): String? = values[name]?.lastOrNull()
        private fun all(name: String): List<String> = values[name].orEmpty()

        /** "name= dx dz": a spot from the middle; null = not given. */
        fun spot(name: String): Pair<Int, Int>? = value(name)?.words()?.map { it.toInt() }?.let { it[0] to it[1] }

        val category: String = value("group") ?: "Other"
        val label: String = value("name") ?: key
        val text: String = value("text") ?: ""

        /** Where it happens; null = a boss room or raid of its own ([boss]). */
        val at: Tile? = value("at")?.words()?.map { it.toInt() }?.let { Tile(it[0], it[1], it.getOrElse(2) { 0 }) }
        val boss: String? = value("boss")

        /** Where the director himself stands (out of the picture), from the middle. */
        val me: Pair<Int, Int> = value("me")?.words()?.map { it.toInt() }?.let { it[0] to it[1] } ?: (0 to 0)
        val shots: List<Shot> = all("cam").map { line ->
            val n = line.words().map { it.toDouble() }
            Shot(n[0], n[1], n[2], n[3], n[4], n[5], n.getOrElse(6) { 0.0 }.toInt())
        }

        /** sky mode, strength, snow, filter, vignette, blur - the numbers the client's Photo Studio uses. */
        val light: Map<String, String> = pairs(value("light") ?: "")
        val cast: List<Cast> = all("bot").map { line ->
            val (place, rest) = split(line)
            Cast(place[0].toInt(), place[1].toInt(), pairs(rest))
        }
        val extras: List<Extra> = all("npc").map { line ->
            val (place, rest) = split(line)
            Extra(if (place[0] == "*") -1 else place[0].toInt(), place[1].toInt(), place[2].toInt(), pairs(rest))
        }
        val props: List<Prop> = all("prop").map { line ->
            val n = line.words().map { it.toInt() }
            Prop(n[0], n[1], n[2], n.getOrElse(3) { 10 }, n.getOrElse(4) { 0 })
        }

        /** What he can pick for the '*' monster: npc id to name. */
        val choices: List<Pair<Int, String>> = value("choose")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
            ?.map { it.substringBefore(' ').toInt() to it.substringAfter(' ') }.orEmpty()
        val talk: List<Line> = all("say").map { line ->
            val (second, bot, said) = line.trim().split(Regex("\\s+"), 3)
            val gesture = Regex("\\{([A-Z_]*)}$").find(said)
            Line(second.toDouble(), bot.toInt(), if (gesture == null) said else said.substring(0, gesture.range.first).trim(), gesture?.groupValues?.get(1))
        }.sortedBy { it.second }

        /** The conversation starts again after so many seconds. */
        val loop: Int = value("loop")?.toInt() ?: ((talk.maxOfOrNull { it.second } ?: 0.0).toInt() + 9)
        val drops: List<Drop> = all("drop").map { line ->
            val (place, rest) = split(line)
            Drop(rest, place[2].toInt(), place[0].toInt(), place[1].toInt())
        }
    }

    private fun String.words(): List<String> = trim().split(Regex("\\s+"))

    /** "3 -2 | kit=max:high; skull=red" -> the words before the bar, the text after it. */
    private fun split(line: String): Pair<List<String>, String> = line.substringBefore('|').words() to line.substringAfter('|', "").trim()

    private fun pairs(text: String): Map<String, String> =
        text.split(';').map { it.trim() }.filter { it.isNotEmpty() }.associate { it.substringBefore('=').trim() to it.substringAfter('=', "").trim() }

    class Book(val scenes: List<PhotoScene>, val outfits: Map<String, List<String>>)

    /** `[key]` starts a scene, `name=value` belongs to it; before the first scene `outfit name = item, item` can be used as `wear=@name`. */
    internal fun parse(lines: List<String>): Book {
        val scenes = mutableListOf<PhotoScene>()
        val outfits = linkedMapOf<String, List<String>>()
        var key: String? = null
        var values = linkedMapOf<String, MutableList<String>>()
        fun close() {
            key?.let { scenes += PhotoScene(it, values) }
            values = linkedMapOf()
        }
        lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
            when {
                line.startsWith("[") -> { close(); key = line.trim('[', ']') }
                line.startsWith("outfit ") -> outfits[line.removePrefix("outfit ").substringBefore('=').trim()] =
                    line.substringAfter('=').split(',').map { it.trim() }.filter { it.isNotEmpty() }
                else -> values.getOrPut(line.substringBefore('=').trim()) { mutableListOf() } += line.substringAfter('=').trim()
            }
        }
        close()
        return Book(scenes, outfits)
    }

    private var stamp = -1L
    private var read = Book(emptyList(), emptyMap())

    /** The scenes as they are in the file now. A mistake in the file keeps the last good ones. */
    @Synchronized
    fun book(file: File = File(PATH)): Book {
        val now = file.lastModified()
        if (now != stamp && file.exists()) {
            stamp = now
            runCatching { parse(file.readLines()) }.onSuccess { read = it }.onFailure { println("[photo] PROBLEM in ${file.path}: $it") }
        }
        return read
    }

    val ALL: List<PhotoScene> get() = book().scenes

    fun scene(key: String?): PhotoScene? = ALL.firstOrNull { it.key.equals(key, ignoreCase = true) }
}
