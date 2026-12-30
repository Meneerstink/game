package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.content.quests.advanceToNextStage
import gg.rsmod.plugins.content.quests.getCurrentStage
import gg.rsmod.plugins.content.quests.impl.LostCity

val shamusTile = Tile(3139, 3211)

/**
 * Audit 30-12: he came out of his tree only the first time. Whoever logged out before talking to him could never finish Lost City; the OSRS Wiki
 * ("Shamus") has him appear every time the tree is chopped.
 */
fun callShamus(player: Player) {
    if (world.npcs.any { it.id == Npcs.SHAMUS && it.owner == player }) return
    world.spawn(TileGraphic(shamusTile, id = Gfx.SMOKE_PUFF_TELEPORT, height = 0))
    world.spawn(Npc(id = Npcs.SHAMUS, tile = shamusTile, world = world, owner = player))
}

suspend fun shout(it: QueueTask) = it.chatNpc("Hey! Yer big elephant!", "Don't go chopping down me house, now!", npc = Npcs.SHAMUS)

on_obj_option(Objs.TREE_2409, "chop") {
    when (player.getCurrentStage(LostCity)) {
        LostCity.FINDING_SHAMUS -> {
            player.queue {
                player.advanceToNextStage(LostCity)
                callShamus(player)
                chatNpc(
                    "Hey! Yer big elephant!",
                    "Don't go chopping down me house, now!",
                    npc = Npcs.SHAMUS,
                )
            }
        }
        LostCity.NOT_STARTED -> player.queue { shout(this) }
        else -> {
            player.queue {
                callShamus(player)
                chatNpc(
                    "Hey! Yer big elephant!",
                    "Don't go chopping down me house, now!",
                    npc = Npcs.SHAMUS,
                )
            }
        }
    }
}
