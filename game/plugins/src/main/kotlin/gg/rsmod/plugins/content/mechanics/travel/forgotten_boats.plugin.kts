package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.plugins.content.inter.bank.openBank
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/*
 * SPELER-20270102-18 (owner 2027-01-02: "zijn er meer boten die niet werken meer dingen ?"): the npcs of the world whose trip did nothing
 * (server command optall). The timer before the trip and the warning for a Dangerous place are those of every other boat.
 */

/** Larry beside his boat at Rellekka: the penguins' iceberg (Shortest Path boats.tsv, boat 21176); boat 21175 sails back. */
val ICEBERG = Tile(2660, 3989, 1)

/** Ape Atoll's own landing, where Lumdo puts you ashore in OSRS (Shortest Path boats.tsv, Lumdo). */
val APE_ATOLL_SHORE = Tile(2803, 2706, 0)

fun sail(player: Player, destination: Tile, line: String) {
    DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
        player.moveTo(destination)
        if (player.tile.sameAs(destination)) player.message(line)
    }
}

// These npcs change shape per player (Larry 5425, Daero 1996, Jack 5898), so the option is bound by its place in the menu.
listOf(7575, 8694).forEach { larry ->
    on_npc_option(npc = larry, option = 4) { sail(player, ICEBERG, "Larry rows you to the iceberg.") }
}

/** In OSRS Daero's trip goes past the glider hangar and Crash Island; those pilots only stand here during Monkey Madness. */
on_npc_option(npc = 824, option = 3) { sail(player, APE_ATOLL_SHORE, "Daero flies you south to Ape Atoll.") }

on_npc_option(npc = 5901, option = 3) { player.openBank() }
