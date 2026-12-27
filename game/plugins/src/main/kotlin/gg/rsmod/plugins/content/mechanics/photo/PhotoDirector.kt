package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.moderation.AdminItems
import java.io.File
import java.io.IOException
import kotlin.random.Random

/**
 * FOTO-SCENES2-2512: the small helpers behind a ready-made scene: gear by name, what the bots say and when, his own lines per scene, the
 * camera and light for his client, and a forced drop with the chat messages that belong to it (only on his screen, nothing is given).
 */
object PhotoDirector {
    private var itemIds: Map<String, Int>? = null

    /** The wearable item with this exact name (the lowest id a player can really have). */
    internal fun itemId(definitions: DefinitionSet, name: String): Int? {
        name.toIntOrNull()?.let { return it }
        val all = itemIds ?: definitions.getAll(ItemDef::class.java).entries.asSequence()
            .mapNotNull { (id, def) -> (def as? ItemDef)?.let { id to it } }.sortedBy { it.first }
            .filter { (_, def) -> def.equipSlot >= 0 && def.noteTemplateId <= 0 && AdminItems.spawnable(def) &&
                EquipmentType.values.any { it.id == def.equipSlot && PhotoStudio.findable(def, it) } }
            .fold(HashMap<String, Int>()) { map, (id, def) -> map.apply { putIfAbsent(def.name.lowercase(), id) } }.also { itemIds = it }
        return all[name.trim().lowercase()]
    }

    /** "@torva, Dragon claws, -" -> item ids; an unknown name is left out (and reported by the test). */
    internal fun gear(definitions: DefinitionSet, book: PhotoScenes.Book, wear: String, missing: (String) -> Unit = {}): List<Int> =
        wear.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            .flatMap { if (it.startsWith("@")) book.outfits[it.drop(1)] ?: emptyList<String>().also { _ -> missing(it) } else listOf(it) }
            .mapNotNull { name -> itemId(definitions, name).also { if (it == null) missing(name) } }

    // ---- conversations -------------------------------------------------------------------------------------------------------

    private fun file(player: Player, scene: String) =
        File("data/photostudio", "${player.username.lowercase().replace(Regex("[^a-z0-9_]"), "_")}-talk-${scene.replace(Regex("[^a-z0-9]"), "")}.txt")

    internal fun clean(text: String): String = text.replace(Regex("[|<>]"), "").replace(Regex("\\s+"), " ").trim().take(80)

    /** "2 Anyone selling a whip?" per line: who says it and what; the time between two lines grows with how much there is to read. */
    internal fun lines(own: List<String>): List<PhotoScenes.Line> {
        var second = 1.0
        return own.mapNotNull { raw ->
            val bot = raw.trim().substringBefore(' ').trimEnd(':').toIntOrNull() ?: return@mapNotNull null
            val text = clean(raw.trim().substringAfter(' ', ""))
            if (text.isEmpty() || bot !in 1..PhotoStudio.MAX_ACTORS) return@mapNotNull null
            PhotoScenes.Line(second, bot, text).also { second += 2.4 + text.length / 22.0 }
        }
    }

    fun ownLines(player: Player, scene: String): List<String> =
        file(player, scene).takeIf { it.exists() }?.let { runCatching { it.readLines() }.getOrNull() }.orEmpty().filter { it.isNotBlank() }

    fun keepLines(player: Player, scene: String, lines: List<String>) {
        val file = file(player, scene)
        try {
            if (lines.isEmpty()) { file.delete(); return }
            file.parentFile.mkdirs()
            file.writeText(lines.joinToString("\n", postfix = "\n"))
        } catch (e: IOException) {
            player.message("The conversation could not be saved.")
        }
    }

    /** What is said in [scene]: his own lines, else the ones that come with it. */
    fun talk(player: Player, scene: PhotoScenes.PhotoScene): List<PhotoScenes.Line> =
        lines(ownLines(player, scene.key)).ifEmpty { scene.talk }

    // ---- his client ----------------------------------------------------------------------------------------------------------

    /** The scene list for the panel, and the monsters he can choose in it. */
    fun sendScenes(player: Player) {
        ClientHud.send(player, "photoscenes|start")
        PhotoScenes.ALL.forEach { s ->
            ClientHud.send(player, "photoscenes|scene|${s.key}|${s.category}|${s.label.take(40)}|${s.text.take(110)}")
            s.choices.chunked(6).forEach { part -> ClientHud.send(player, "photoscenes|choose|${s.key}|${part.joinToString(",") { "${it.first}:${it.second}" }}") }
        }
        ClientHud.send(player, "photoscenes|end")
    }

    /** The conversation of the scene that is up now, for the text box in the panel. */
    fun sendTalk(player: Player, scene: PhotoScenes.PhotoScene) {
        val own = ownLines(player, scene.key).ifEmpty { scene.talk.filter { it.bot > 0 }.map { "${it.bot} ${it.text}" } }
        ClientHud.send(player, "phototalk|start|${scene.key}")
        own.forEach { ClientHud.send(player, "phototalk|line|${it.take(100)}") }
        ClientHud.send(player, "phototalk|end")
    }

    /** Where the camera stands (view 1, 2 ... in hundredths of a tile) and how the light is. */
    fun sendLook(player: Player, scene: PhotoScenes.PhotoScene, middle: Tile) {
        scene.shots.take(4).forEachIndexed { i, s ->
            fun at(base: Int, off: Double) = Math.round((base + 0.5 + off) * 100)
            ClientHud.send(player, "photoview|${i + 1}|${at(middle.x, s.x)}|${at(middle.z, s.z)}|${Math.round(s.y * 100)}|" +
                "${at(middle.x, s.toX)}|${at(middle.z, s.toZ)}|${Math.round(s.toY * 100)}|${s.roll}")
        }
        ClientHud.send(player, "photolight|" + lightOf(scene) + "|${if (scene.shots.isEmpty()) 0 else 1}")
    }

    internal fun lightOf(scene: PhotoScenes.PhotoScene): String =
        listOf("sky", "strength", "snow", "filter", "corners", "blur").joinToString("|") { scene.light[it] ?: "0" }

    private val GRATS = listOf("gz!", "omg gz", "GZ mate", "no way", "nice one!", "gratz!!", "lucky...", "holy gz")

    /** "Drop with chat messages": the lines a real group sees when a big item falls (his chat box only) and what the others shout. */
    fun dropMessages(player: Player, actors: List<Client>, item: String, amount: Int, lootShare: Boolean, random: Random = Random): List<PhotoScenes.Line> {
        val winner = actors.randomOrNull(random)?.username ?: player.username
        val what = if (amount > 1) "$amount x $item" else item
        val out = mutableListOf(PhotoScenes.Line(0.0, 0, "<col=ef1020>$winner received a drop: $what</col>"))
        // The words of our own LootShare (inter/friends/LootShare.kt).
        if (lootShare) {
            out += PhotoScenes.Line(0.6, 0, "$winner received: $amount $item.")
            out += PhotoScenes.Line(0.6, 0, "Your chance of receiving loot has improved.")
        }
        actors.indices.filter { actors[it].username != winner }.shuffled(random).take(4)
            .forEachIndexed { i, bot -> out += PhotoScenes.Line(1.2 + i * 0.9 + random.nextDouble() * 0.6, bot + 1, GRATS.random(random)) }
        return out
    }

    // ---- what a bot does -----------------------------------------------------------------------------------------------------

    /** Animations a scene can use by name; every one is what our own skills and doors play. */
    val ACTS: Map<String, Pair<Int, Int>> = mapOf(
        "alch" to (Anims.SPELL_ALCH to 5), "enchant" to (Anims.LVL_3_ENCHANT to 5), "pickpocket" to (Anims.PICKPOCKET to 4),
        "pray" to (Anims.ALTAR_PRAY to 5), "runes" to (Anims.CRAFT_RUNES to 7), "potion" to (Anims.MIX_POTION to 3), "rake" to (Anims.RAKE_PATCH to 5),
        "water" to (Anims.WATER_PATCH to 5), "plant" to (Anims.PLANT_SEED_DIBBER to 5), "spin" to (Anims.SPIN_SPINNING_WHEEL to 4),
        "weave" to (Anims.WEAVE_LOOM to 5), "infuse" to (Anims.SUMMONING_INFUSE to 8), "eat" to (Anims.EAT_FOOD to 6), "read" to (Anims.LOOK_AT_MAP to 9),
        "glass" to (Anims.GLASSBLOW to 4), "ashes" to (Anims.SCATTER_ASHES to 4), "safe" to (Anims.CRACKING_SAFE to 5),
    )
}
