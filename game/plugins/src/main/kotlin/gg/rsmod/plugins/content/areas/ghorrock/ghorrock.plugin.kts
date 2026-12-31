package gg.rsmod.plugins.content.areas.ghorrock

import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.skills.agility.*

/*
 * The Mahjarrat Ritual Site and Ghorrock (667 map, regions 11325 and 11581), owner 2026-12-28 (SPELER-20261228-17/-18/-19): "travel canoe niet
 * werkend", "enter cavern ook niet", "squeeze past iceblock ook niet". Source of every way in and out: Darkan world/areas/ghorrock/Ghorrock.java;
 * the canoe back, the cavern, its exit and the fortress stairs are rows of data/cfg/object-teleports/batch-28.json. The quests that open them
 * (The Tale of the Muspah, Ritual of the Mahjarrat) count as completed here (QuestList).
 */

/** Darkan VarBitPlayer mah1_canoe_state: 0 Fallen log, 1 the log you can hollow out ("Make-canoe"), 2 the canoe ("Travel"). */
val CANOE_STATE = 6075
val CANOE_READY = 2
val RELLEKKA_CANOE = 42857 // 42886 in state 2

on_login {
    if (player.getVarbit(CANOE_STATE) != CANOE_READY) player.setVarbit(CANOE_STATE, CANOE_READY)
}

on_obj_option(obj = RELLEKKA_CANOE, option = "travel") {
    DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) { player.moveTo(Tile(2856, 3933, 0)) }
}

// The ice blocks in the west and east wall: Darkan carries the player 4 tiles along x, to the other side of the 3x3 block.
val ICE_BLOCKS = listOf(47131, 47132) // what 47130 looks like, by varbit 6783
for (block in ICE_BLOCKS) shortcut(block, "squeeze-past") {
    val at = player.getInteractingGameObj().tile
    val eastward = player.tile.x < at.x + 1
    val z = player.tile.z.coerceIn(at.z, at.z + 2)
    val west = Tile(at.x - 1, z, at.height)
    val east = Tile(at.x + 3, z, at.height)
    val from = if (eastward) west else east
    val to = if (eastward) east else west
    obstacle {
        walkToTile(player, from)
        face(player, Direction.between(from, to))
        wait(1)
        player.animate(844)
        exactMove(player, to, delay = 90, direction = Direction.between(from, to))
        player.animate(-1)
    }
}
