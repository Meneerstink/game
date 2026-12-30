package gg.rsmod.plugins.content.inter.gameframe

val RESIZABLE_GAME_FRAME = 746
val FIXED_GAME_FRAME = 548
val WORLD_MAP_INTERFACE = 755

on_button(interfaceId = FIXED_GAME_FRAME, component = 180) {
    if (!handleWorldMapButton(player)) return@on_button
    player.animate(Anims.LOOK_AT_MAP)
}

on_button(interfaceId = RESIZABLE_GAME_FRAME, component = 182) {
    if (!handleWorldMapButton(player)) return@on_button
    player.animate(Anims.LOOK_AT_MAP)
}

on_button(interfaceId = WORLD_MAP_INTERFACE, component = 44) {
    player.closeFullscreenInterface()
    player.animate(Anims.RESET)
}

// SPELER-20261224-19: every teleport destination as an icon on the world map (RuneLite World Map plugin).
on_login {
    WorldMapTeleports.send(player)
}

/** False when a window is open (SPELER-20261229-9; the line and the rule of Void WorldMap.kt, Darkan GameFrame and Matrix): the map would cover it. */
fun handleWorldMapButton(player: Player): Boolean {
    if (player.interfaces.getModal() != -1) {
        player.message("Please finish what you're doing before opening the world map.")
        return false
    }
    if (player.getInteractingOpcode() == 61) {
        // WERELDKAART-YOU-ARE-HERE-OUD: the client runs 755's onLoad (CS2 2045 draws 'You are here' from varc 674) inside the
        // IF_OPENTOP packet itself (ServerConnectionReader IF_OPENTOP -> ScriptRunner.executeOnLoad). Varcs sent after the open
        // arrive too late once the map is loaded, so the cross stayed where an earlier opening put it: send them FIRST.
        val tile = player.tile
        val tileId = (tile.z and 0x3fff) + ((tile.x and 0x3fff) shl 14) + ((tile.height and 0x3) shl 28)
        player.setVarc(622, tileId)
        player.setVarc(674, tileId)
        player.openFullscreenInterface(interfaceId = WORLD_MAP_INTERFACE)
    }
    return true
}
