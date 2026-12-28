package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*

/** Enchanted gem oldid15397869: own Slayer-monster kills, including off-task kills; counter caps at Lots! (65535). */
object SlayerLog {
    private val COUNTS = AttributeKey<String>(persistenceKey = "slayer_monster_log")
    fun counts(player: Player): Map<String, Int> = player.attr[COUNTS].orEmpty().split(';').mapNotNull { entry ->
        val fields = entry.split('=', limit = 2)
        if (fields.size != 2) null else fields[1].toIntOrNull()?.let { fields[0] to it.coerceIn(0, 65535) }
    }.toMap()
    fun record(player: Player, npc: Npc) {
        if (!npc.combatDef.completesEncounter || SlayerEquipment.requiredLevel(npc) <= 1 ||
            gg.rsmod.plugins.content.skills.summoning.FamiliarAudio.isFamiliarNpc(npc.id) || gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(npc.id)) return
        val name = npc.def.name
        val counts = counts(player).toMutableMap()
        counts[name] = ((counts[name] ?: 0) + 1).coerceAtMost(65535)
        player.attr[COUNTS] = counts.toSortedMap().entries.joinToString(";") { "${it.key}=${it.value}" }
    }
    fun label(count: Int): String = if (count >= 65535) "Lots!" else count.toString()
    fun show(player: Player) {
        player.queue {
            val rows = counts(player).toSortedMap().entries.toList()
            if (rows.isEmpty()) { player.message("You have no recorded Slayer monster kills yet."); return@queue }
            var page = 0
            while (true) {
                rows.drop(page * 5).take(5).forEach { player.message("${it.key}: ${label(it.value)}") }
                if (options("Next page", "Close", title = "Slayer kill log ${page + 1}/${(rows.size + 4) / 5}") != 1) return@queue
                page = (page + 1) % ((rows.size + 4) / 5)
            }
        }
    }
}
