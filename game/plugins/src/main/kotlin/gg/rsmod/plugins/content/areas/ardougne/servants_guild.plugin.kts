package gg.rsmod.plugins.content.areas.ardougne

import gg.rsmod.plugins.content.areas.poh.PohServant

/*
 * HERC-BUTLER-PERSONEEL (24-12): the Servants' Guild in East Ardougne. Donor = Kronos-184 `construction/guild/ServantHiring.java`
 * (talk to a servant: what he does, how much he carries, "You're hired!") and `guild/ChiefServant.java` (fire your servant);
 * the Chief servant's spot = Kronos `data/npcs/spawns/ardougne.json`. The five servants already stand here (spawns_10548: the
 * multi-npcs 4236..4244 on varbit 2190, a click arrives as the form the player sees = 11303..11307).
 */
spawn_npc(npc = Npcs.CHIEF_SERVANT, x = 2664, z = 3329, height = 0, walkRadius = 2, direction = Direction.NORTH, static = false)

PohServant.Servant.values().forEach { servant ->
    on_npc_option(npc = servant.guildNpc, option = "talk-to") {
        player.queue { PohServant.guildTalk(this, servant) }
    }
}

on_npc_option(npc = Npcs.CHIEF_SERVANT, option = "talk-to") {
    player.queue { PohServant.chiefTalk(this) }
}
