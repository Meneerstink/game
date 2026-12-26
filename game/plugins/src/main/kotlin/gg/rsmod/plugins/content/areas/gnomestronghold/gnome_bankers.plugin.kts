package gg.rsmod.plugins.content.areas.gnomestronghold

// Night run 26-12: the gnome bankers of the Grand Tree and the Tree Gnome Stronghold stood nowhere, and their "Bank" had no code.
on_npc_option(npc = Npcs.GNOME_BANKER, option = "Bank", lineOfSightDistance = 2) {
    player.openBank()
}
