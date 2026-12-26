package gg.rsmod.plugins.content.mechanics.vote

import gg.rsmod.game.service.vote.VoteLedger
import gg.rsmod.plugins.api.ext.player

/*
 * Owner 2026-10-10 voting system (VoteService receives the toplists' callbacks, VoteLedger keeps them): a vote reward reaches the
 * player at once when he is online, otherwise at his next login; ::vote lists the toplists with his own vote link.
 */

on_world_init {
    VoteLedger.onVote = { name -> world.getPlayerForName(name)?.let { VoteRewards.deliver(world, it) } }
}

on_login {
    VoteRewards.deliver(world, player)
}

on_command("vote") { VoteLinks.show(player) }

on_item_option(item = VoteCasket.ITEM, option = "open") { VoteCasket.open(player, player.getInteractingItemSlot()) }
