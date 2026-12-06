package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.IfButtonMessage
import gg.rsmod.game.model.entity.Client
import gg.rsmod.plugins.content.mechanics.trading.getTradeSession

/**
 * DUPE-ECONOMIE-GEREEDSCHAP/02 (nachtrun 06-12): `tradeonce <A> <B> <item id>` - test server only. A real trade of one item from A to
 * B through the client packets (as tradeprobe: Trade with on both sides, Offer on A, Accept x2 on both screens), so
 * probes/handover_saves.py can read both save files right after it (= what a hard stop leaves on disk).
 */
gg.rsmod.game.CommandServerCommands.handlers["tradeonce"] = { w, a ->
    val pa = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val pb = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    val item = a.getOrNull(2)?.toIntOrNull()
    if (System.getProperty("rsps.testServer") != "true") {
        "tradeonce: test server only"
    } else if (pa == null || pb == null || item == null) {
        "usage: tradeonce <A> <B> <item id> (both online, next to each other)"
    } else {
        fun opTrade(p: Client, other: Client): Message? {
            val slot = p.options.indexOfFirst { it != null && it.equals("Trade with", ignoreCase = true) } + 1
            return when (slot) {
                1 -> gg.rsmod.game.message.impl.OpPlayer1Message(other.index)
                2 -> gg.rsmod.game.message.impl.OpPlayer2Message(other.index)
                3 -> gg.rsmod.game.message.impl.OpPlayer3Message(other.index)
                4 -> gg.rsmod.game.message.impl.OpPlayer4Message(other.index)
                5 -> gg.rsmod.game.message.impl.OpPlayer5Message(other.index)
                6 -> gg.rsmod.game.message.impl.OpPlayer6Message(other.index)
                7 -> gg.rsmod.game.message.impl.OpPlayer7Message(other.index)
                8 -> gg.rsmod.game.message.impl.OpPlayer8Message(other.index)
                else -> null
            }
        }
        val accept = listOf(IfButtonMessage((335 shl 16) or 16, 0, -1, -1, 61), IfButtonMessage((334 shl 16) or 21, 0, -1, -1, 61))
        w.queue {
            opTrade(pa, pb)?.let { pa.gameSystem.inject(it) }
            wait(3)
            opTrade(pb, pa)?.let { pb.gameSystem.inject(it) }
            wait(4)
            val open = pa.getTradeSession() != null && pb.getTradeSession() != null
            val slot = pa.inventory.rawItems.indexOfFirst { it?.id == item }
            if (open && slot >= 0) {
                pa.gameSystem.inject(IfButtonMessage(336 shl 16, 0, slot, item, 61))
                wait(3)
                accept.forEach { m -> pa.gameSystem.inject(m); pb.gameSystem.inject(m) }
                wait(3)
                accept.forEach { m -> pa.gameSystem.inject(m); pb.gameSystem.inject(m) }
                wait(3)
            }
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) {
                "[tradeonce] ${pa.username}->${pb.username} item $item open=$open slot=$slot A=${pa.inventory.getItemCount(item)} B=${pb.inventory.getItemCount(item)}"
            }
        }
        "tradeonce queued ${pa.username} -> ${pb.username} item $item (log '[tradeonce]')"
    }
}
