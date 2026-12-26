package gg.rsmod.plugins.content.mechanics.vote

import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.service.vote.VoteLedger
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.util.Misc

/**
 * Owner 2026-10-10 voting system: every vote [VoteLedger] accepted is worth a [VoteCasket] (since 2026-12-26; it was 1,000,000
 * coins), put in the bank (the inventory when the bank has no room) the moment the player is online - right away, or at his next login - with a server-wide message
 * that invites everyone else to `::vote`.
 */
object VoteRewards {
    fun deliver(
        world: World,
        player: Player,
    ) {
        val ledger = VoteLedger.instance ?: return
        val votes = ledger.takePending(player.username)
        if (votes <= 0) return
        var given = 0
        for (i in 0 until votes) {
            val ok =
                player.bank.add(VoteCasket.ITEM, 1, assureFullInsertion = true).hasSucceeded() ||
                    player.inventory.add(VoteCasket.ITEM, 1, assureFullInsertion = true).hasSucceeded()
            if (!ok) break
            given++
        }
        ledger.giveBack(player.username, votes - given)
        if (given == 0) {
            player.message("<col=ff0000>You have $votes vote reward(s) waiting, but your bank and inventory have no room for the vote casket.</col>")
            return
        }
        val caskets = if (given == 1) "a vote casket" else "$given vote caskets"
        player.message("<col=00ff00>Thank you for voting! You received $caskets: look in your bank.</col>")
        if (given < votes) player.message("<col=ff0000>${votes - given} more reward(s) wait until you have room for them.</col>")
        val name = Misc.formatForDisplay(player.username)
        world.players.entries.filterNotNull().forEach {
            it.message("[<col=d45b5b>Vote</col>]: <col=0000ff>$name just voted and received $caskets! Type ::vote to get yours.</col>")
        }
    }
}
