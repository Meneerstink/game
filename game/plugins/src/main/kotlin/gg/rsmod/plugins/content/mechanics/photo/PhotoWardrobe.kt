package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.moderation.AdminItems
import java.io.File
import java.io.IOException

/**
 * FOTO-SCENES2-2512 (owner 25-12 "per bot kunnen instellen wat ze dragen", keuze "Kledingkast"): the wardrobe of the Photo Studio. The client
 * shows every bot with its gear; here are the list of what fits where, putting it on, and the gear he keeps per ready-made scene
 * (data/photostudio/<name>-scene-<key>.txt, a line per bot).
 */
object PhotoWardrobe {
    private val SENDING = AttributeKey<Boolean>()
    private const val MAX_LINE = gg.rsmod.game.model.hud.ClientHud.MAX_PAYLOAD

    /** A place in the cast whose bot was never kept. */
    private const val GONE = "-"
    private const val MESSAGES_PER_CYCLE = 20

    /** Everything a bot can wear in [slot]: in the game, not removed, no note. */
    internal fun fitting(definitions: DefinitionSet, slot: EquipmentType): List<Int> =
        definitions.getAll(ItemDef::class.java).entries.asSequence()
            .mapNotNull { (id, def) -> (def as? ItemDef)?.takeIf { PhotoStudio.findable(it, slot) && AdminItems.spawnable(it) && !AdminItems.isBroken(it) && !AdminItems.isUnwearable(it) }?.let { id } }
            .sorted().toList()

    /** `photoitems|<slot>|<id>,<step>,...`: base 36, every id after the first of a line as the step from the one before (like admitems). */
    internal fun lines(slot: Int, ids: List<Int>): List<String> {
        val head = "photoitems|$slot|"
        val out = mutableListOf<String>()
        val line = StringBuilder()
        var last = 0
        for (id in ids) {
            val step = (id - last).toString(36)
            if (line.isNotEmpty() && head.length + line.length + step.length + 1 > MAX_LINE) {
                out += head + line
                line.setLength(0)
            }
            if (line.isEmpty()) line.append(id.toString(36)) else line.append(',').append(step)
            last = id
        }
        if (line.isNotEmpty()) out += head + line
        return out
    }

    /** The window was opened: the whole list, a few lines per game cycle. */
    fun send(player: Player, slots: Array<EquipmentType>) {
        if (player.attr[SENDING] == true) return
        player.attr[SENDING] = true
        val lines = slots.flatMapIndexed { i, slot -> lines(i, fitting(player.world.definitions, slot)) }
        player.world.queue { trickle(player, lines) }
    }

    private suspend fun QueueTask.trickle(player: Player, lines: List<String>) {
        try {
            lines.chunked(MESSAGES_PER_CYCLE).forEach { part ->
                if (!player.isOnline) return
                part.forEach { ClientHud.send(player, it) }
                wait(1)
            }
        } finally {
            player.attr.remove(SENDING)
        }
    }

    internal fun gearLine(actor: Client, slots: Array<EquipmentType>): String = slots.joinToString(",") { (actor.equipment[it.id]?.id ?: -1).toString() }

    /** Puts the outfit [ids] (one per slot, -1 = nothing) on [actor]; what does not belong in its slot is left out. */
    internal fun wearAll(actor: Client, slots: Array<EquipmentType>, ids: List<Int>) {
        slots.forEachIndexed { i, slot ->
            val id = ids.getOrElse(i) { -1 }
            val def = if (id >= 0) actor.world.definitions.getNullable(ItemDef::class.java, id) else null
            actor.equipment[slot.id] = def?.takeIf { PhotoStudio.findable(it, slot) }?.let { Item(id, if (slot == EquipmentType.AMMO) 1000 else 1) }
        }
        // A two-handed weapon and a shield never go together.
        if (actor.equipment[EquipmentType.WEAPON.id]?.getDef(actor.world.definitions)?.equipType == 5) actor.equipment[EquipmentType.SHIELD.id] = null
        PhotoStudio.refreshGear(actor)
    }

    private fun file(player: Player, scene: String) =
        File("data/photostudio", "${player.username.lowercase().replace(Regex("[^a-z0-9_]"), "_")}-scene-${scene.replace(Regex("[^a-z0-9]"), "")}.txt")

    /** `<gear ids>;skull=red;keys=3;...`; a line from before FOTO-BETER-2612 has only the gear. */
    internal fun line(gear: String, extras: Map<String, String>): String = gear + extras.entries.joinToString("") { ";${it.key}=${it.value}" }

    internal fun parse(line: String): Pair<List<Int>, Map<String, String>> {
        val parts = line.trim().split(';')
        val extras = parts.drop(1).filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
        return parts[0].split(',').map { it.trim().toIntOrNull() ?: -1 } to extras
    }

    /** Remembers what the bots of the ready-made scene [key] wear and show now; [cast] = one per place, null = that bot is gone. */
    fun keep(player: Player, key: String, cast: List<Client?>, slots: Array<EquipmentType>) {
        val file = file(player, key)
        try {
            file.parentFile.mkdirs()
            val before = if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
            file.writeText(cast.mapIndexed { i, actor -> actor?.let { line(gearLine(it, slots), PhotoStudio.extras(it)) } ?: before.getOrNull(i) ?: GONE }
                .joinToString("\n", postfix = "\n"))
        } catch (e: IOException) {
            player.message("The gear of this scene could not be kept.")
        }
    }

    fun forget(player: Player, key: String) {
        file(player, key).delete()
    }

    /** The gear he kept for [key] back on the bots; false = nothing kept. */
    fun restore(player: Player, key: String, actors: List<Client>, slots: Array<EquipmentType>): Boolean {
        val file = file(player, key).takeIf { it.exists() } ?: return false
        val lines = try {
            file.readLines().filter { it.isNotBlank() }
        } catch (e: IOException) {
            return false
        }
        actors.zip(lines).filter { it.second != GONE }.forEach { (actor, line) ->
            val (ids, extras) = parse(line)
            wearAll(actor, slots, ids)
            PhotoStudio.applyExtras(actor, extras)
        }
        return lines.isNotEmpty()
    }
}
