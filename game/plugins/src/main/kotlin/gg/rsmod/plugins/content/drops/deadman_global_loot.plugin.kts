package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.util.io.SharedDataFiles

on_npc_completed { killer, npc -> DeadmanGlobalLoot.onNpcCompleted(killer, npc) }

on_command("forcedmmloot", Privilege.ADMIN_POWER) {
    if (!SharedDataFiles.testServer()) return@on_command
    DeadmanGlobalLoot.forceRollOnNextKill(player)
    player.message("Forcing the next Deadman global loot roll. Instance and combat level rules still apply.")
}
