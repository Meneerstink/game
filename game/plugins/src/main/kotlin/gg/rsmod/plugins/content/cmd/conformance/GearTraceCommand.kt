package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.getCombatTarget

object GearTraceCommand {
    private const val HELP = "::traces gear start [item=ID,ID] [target=current|npc:INDEX|player:NAME] | status | stop"

    fun run(player: Player, args: List<String>): String {
        if (args == listOf("status")) return GearTrace.status(player)
        if (args == listOf("stop")) return GearTrace.stop(player)
        if (args.firstOrNull() != "start") return HELP
        val pairs = args.drop(1).map { it.split('=', limit = 2) }
        if (pairs.any { it.size != 2 || it[0] !in setOf("item", "target") || it[1].isBlank() } ||
            pairs.map { it[0] }.distinct().size != pairs.size
        ) return HELP
        val options = pairs.associate { it[0] to it[1] }
        val items = options["item"]?.split(',')?.map { token ->
            val id = token.toIntOrNull() ?: return "Invalid local item ID: $token"
            if (player.world.definitions.getNullable(ItemDef::class.java, id) == null) return "Unknown local item ID: $id"
            id
        }.orEmpty().toSet()
        val specified = options["target"]
        val target = when {
            specified == null -> null
            specified == "current" -> player.getCombatTarget()
            specified.startsWith("npc:") -> specified.substringAfter(':').toIntOrNull()?.let { player.world.npcs[it] }
            specified.startsWith("player:") -> player.world.getPlayerForName(specified.substringAfter(':').replace('_', ' '))
            else -> return HELP
        }
        if (specified != null && target == null) return "Target is unavailable: $specified"
        if (target === player || target != null && !player.tile.isWithinRadius(target.tile, 32)) return "Choose a target within 32 tiles."
        return GearTrace.start(player, target, items)
    }
}
