package gg.rsmod.plugins.content.mechanics.vote

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.service.vote.VoteLedger
import gg.rsmod.game.service.vote.VoteSites
import gg.rsmod.plugins.api.ext.message

/** The toplists with the player's own vote link: ::vote and the Vote button of Account Management (TAB-SUMMONING-CLANCHAT). */
object VoteLinks {
    fun show(player: Player) {
        val sites = VoteSites.load().filter { it.hasLink }
        if (sites.isEmpty()) {
            player.message("Voting is not open yet.")
            return
        }
        val ledger = VoteLedger.instance
        player.message("<col=ff981f>Vote for 78Legacy and get a vote casket per site every 12 hours:</col>")
        sites.forEach { site ->
            val wait = ledger?.waitMillis(site.id, player.username) ?: 0
            val status = if (wait > 0) "<col=ff0000>again in ${wait / 3_600_000}h ${wait / 60_000 % 60}m</col>" else "<col=00ff00>ready</col>"
            player.message("${site.name} ($status): ${site.link(player.username)}")
        }
        player.message("The vote casket arrives in your bank by itself a moment after you voted.")
    }
}
