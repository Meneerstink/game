package gg.rsmod.plugins.content.mechanics.trading

import gg.rsmod.game.model.attr.GROUNDITEM_PICKUP_FROM
import gg.rsmod.plugins.api.ext.persistNow

/** GroundHandoverSave: picking up another online player's drop saves the dropper and the picker at once (no hard-stop dupe gap). */
on_global_item_pickup {
    if (!GroundHandoverSave.enabled) return@on_global_item_pickup
    val from = player.attr[GROUNDITEM_PICKUP_FROM]
    GroundHandoverSave.toSave(player, from) { world.getPlayerForUid(it) }.forEach { it.persistNow() }
}

gg.rsmod.game.CommandServerCommands.handlers["handoversave"] = { _, a ->
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) "handoversave: test server only"
    else {
        when (a.getOrNull(0)) { "off" -> GroundHandoverSave.enabled = false; "on" -> GroundHandoverSave.enabled = true }
        "handoversave enabled=${GroundHandoverSave.enabled}"
    }
}
