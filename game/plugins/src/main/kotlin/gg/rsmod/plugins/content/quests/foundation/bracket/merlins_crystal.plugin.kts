package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests

for (crate in listOf(Objs.CRATE_63, Objs.CRATE_64)) {
    on_obj_option(crate, "Hide-in") {
        val tile = player.getInteractingGameObj().tile
        player.queue { MerlinsCrystal.run { hideInCrate(tile) } }
    }
}

on_npc_killed { killer, npc ->
    if (npc.id == Npcs.SIR_MORDRED) MerlinsCrystal.mordredDefeated(killer, npc.tile)
}

on_item_on_obj(Objs.BEEHIVE, Items.INSECT_REPELLENT) {
    MerlinsCrystal.repelBees(player, player.getInteractingGameObj().tile)
}
on_obj_option(Objs.BEEHIVE, "Take-from") {
    MerlinsCrystal.takeWax(player, player.getInteractingGameObj().tile)
}
on_obj_option(Objs.BEEHIVE, "Take-honey") {
    MerlinsCrystal.takeHoney(player)
}
on_item_on_obj(Objs.BEEHIVE, Items.BUCKET) {
    MerlinsCrystal.takeWax(player, player.getInteractingGameObj().tile)
}

on_obj_option(Objs.DOOR_59, "Open") {
    val door = player.getInteractingGameObj()
    player.queue {
        if (DoorCrossing.enter(this, player, door, openedId = door.id) &&
            door.tile.sameAs(MerlinsCrystal.jewelleryShop) && player.tile.x >= door.tile.x
        ) MerlinsCrystal.showBeggar(player)
    }
}
on_npc_option(Npcs.BEGGAR, "Talk-to") {
    player.queue { FoundationQuests.talk(this, Npcs.BEGGAR) }
}
on_item_on_npc(Items.BREAD, Npcs.BEGGAR) {
    player.queue { FoundationQuests.talk(this, Npcs.BEGGAR) }
}
on_exit_region(MerlinsCrystal.jewelleryShop.regionId) { MerlinsCrystal.dismissBeggar(player) }
on_logout {
    MerlinsCrystal.dismissBeggar(player)
    MerlinsCrystal.dismissSpirit(player)
}

on_obj_option(Objs.CHAOS_ALTAR, "Check") { MerlinsCrystal.checkAltar(player) }
can_drop_item(Items.BAT_BONES) { MerlinsCrystal.dropBonesNormally(player) }
// The cache only gives the spirit "Attack" as second option: that click talks to him (same approach as Achietties in quest_foundation).
world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, Npcs.THRANTAX_THE_MIGHTY)?.let { it.options = arrayOf(null, "Talk-to", null, null, null) }
on_npc_option(Npcs.THRANTAX_THE_MIGHTY, "Talk-to") {
    player.queue { MerlinsCrystal.run { reciteWords() } }
}
on_enter_region(MerlinsCrystal.star.regionId) { MerlinsCrystal.showSpirit(player) }
on_exit_region(MerlinsCrystal.star.regionId) { MerlinsCrystal.dismissSpirit(player) }
on_item_on_obj(Objs.GIANT_CRYSTAL, Items.EXCALIBUR) {
    MerlinsCrystal.smashCrystal(player, player.getInteractingGameObj().tile)
}
on_item_on_obj(62, Items.EXCALIBUR) {
    MerlinsCrystal.smashCrystal(player, player.getInteractingGameObj().tile)
}
on_obj_option(Objs.GIANT_CRYSTAL, "Smash") {
    MerlinsCrystal.smashCrystal(player, player.getInteractingGameObj().tile)
}
on_enter_chunk(MerlinsCrystal.crystal.chunkCoords.hashCode()) { MerlinsCrystal.showShards(player) }
on_login {
    if (player.tile.isWithinRadius(MerlinsCrystal.jewelleryShop, 3)) MerlinsCrystal.showBeggar(player)
    if (player.tile.regionId == MerlinsCrystal.star.regionId) MerlinsCrystal.showSpirit(player)
    MerlinsCrystal.showShards(player)
}
