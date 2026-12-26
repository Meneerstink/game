package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.ext.getInteractingItemSlot
import gg.rsmod.plugins.api.ext.getInteractingNpc
import gg.rsmod.plugins.content.skills.firemaking.FiremakingData

/**
 * Items used on a familiar (owner 2026-12-26, point 6 of the donor round), one binding per item and familiar of [FamiliarPerks].
 * The beaver's logs are bound in whittling.plugin.kts, beside the knife they replace.
 */
FamiliarPerks.GLORIES.keys.forEach { glory ->
    on_item_on_npc(item = glory, npc = SummoningPouchData.GEYSER_TITAN.npc) {
        if (FamiliarPerks.own(player, player.getInteractingNpc())) FamiliarPerks.recharge(player, player.getInteractingItemSlot(), glory)
    }
}

on_item_on_npc(item = Items.BOWL, npc = SummoningPouchData.GEYSER_TITAN.npc) {
    if (FamiliarPerks.own(player, player.getInteractingNpc())) FamiliarPerks.fillBowl(player, player.getInteractingItemSlot())
}

FamiliarPerks.BUNYIP_FISH.keys.forEach { fish ->
    on_item_on_npc(item = fish, npc = SummoningPouchData.BUNYIP.npc) {
        val bunyip = player.getInteractingNpc()
        if (FamiliarPerks.own(player, bunyip)) FamiliarPerks.transmuteFish(player, bunyip, fish)
    }
}

on_item_on_npc(item = Items.BUCKET, npc = SummoningPouchData.COMPOST_MOUND.npc) {
    val mound = player.getInteractingNpc()
    if (FamiliarPerks.own(player, mound)) FamiliarPerks.fillBucket(player, mound, player.getInteractingItemSlot())
}

on_item_on_npc(item = Items.PURE_ESSENCE, npc = SummoningPouchData.GIANT_ENT.npc) {
    if (FamiliarPerks.own(player, player.getInteractingNpc())) FamiliarPerks.transmuteEssence(player)
}

on_item_on_npc(item = Items.CANNONBALL, npc = SummoningPouchData.BARKER_TOAD.npc) {
    val toad = player.getInteractingNpc()
    if (FamiliarPerks.own(player, toad)) FamiliarPerks.loadToad(player, toad)
}

// Void Pyrelord: a gold bar on the pyrelord is its Immense Heat (scroll and points as from the button).
on_item_on_npc(item = Items.GOLD_BAR, npc = SummoningPouchData.PYRELORD.npc) {
    if (FamiliarPerks.own(player, player.getInteractingNpc())) SummoningSpecialMoves.castInstant(player)
}

FamiliarPerks.FIRE_ANIMATIONS.keys.forEach { pouch ->
    FiremakingData.values.forEach { data ->
        on_item_on_npc(item = data.raw, npc = pouch.npc) {
            val familiar = player.getInteractingNpc()
            if (FamiliarPerks.own(player, familiar)) player.queue { FamiliarPerks.lightLogs(this, familiar, data) }
        }
    }
}
