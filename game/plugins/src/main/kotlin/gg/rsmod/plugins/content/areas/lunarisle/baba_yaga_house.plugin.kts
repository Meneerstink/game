package gg.rsmod.plugins.content.areas.lunarisle

on_npc_option(Npcs.HOUSE, "Go-inside") {
    player.moveTo(BabaYagaHouse.inside)
    if (player.tile == BabaYagaHouse.inside) player.playSound(Sfx.MOON_BABAHOUSE)
}

on_obj_option(Objs.DOOR_16774, "Open") {
    if (player.getInteractingGameObj().tile == BabaYagaHouse.door) player.moveTo(BabaYagaHouse.outside)
}
