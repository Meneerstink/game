package gg.rsmod.plugins.content.areas.portsarim

// AUDIT-2612: the trapdoor 39275 at 3015,3257 (object-teleports.json) leads to this cellar, but its ladder back up did nothing: the player was stuck.
on_obj_option(obj = Objs.LADDER_39273, option = "climb-up") {
    player.handleLadder(x = 3015, z = 3258)
}
