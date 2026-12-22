package gg.rsmod.plugins.content.areas.draynor

import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.attr.INTERACTING_ITEM

// AREA-1695-5465-1812: map table, machines and bookcases of the Runecrafting Guild (donor Darkan, see RunecraftingGuild.kt).
// The portals are data: data/cfg/object-teleports/batch-23.json.

fun studyMap(
    player: Player,
    talisman: Int?,
) {
    val markers = player.world.definitions.getNullable(EnumDef::class.java, RunecraftingGuild.MARKER_ENUM)?.values ?: return
    val shown = RunecraftingGuild.shown(talisman, markers.keys.toSet())
    if (talisman != null && shown.isEmpty()) {
        player.message(RunecraftingGuild.WRONG_ITEM)
        return
    }
    player.openInterface(interfaceId = RunecraftingGuild.MAP_INTERFACE, dest = InterfaceDestination.MAIN_SCREEN)
    markers.forEach { (item, component) ->
        val hash = component as? Int ?: return@forEach
        player.setComponentHidden(hash shr 16, hash and 0xFFFF, item !in shown)
    }
    val location =
        talisman?.let {
            player.world.definitions.getNullable(EnumDef::class.java, RunecraftingGuild.LOCATION_ENUM)?.values?.get(it) as? String
        }
    player.setComponentText(RunecraftingGuild.MAP_INTERFACE, RunecraftingGuild.MAP_TEXT, location ?: RunecraftingGuild.NO_TALISMAN)
}

on_obj_option(obj = Objs.MAP_TABLE_38315, option = "Study") {
    studyMap(player, null)
}

on_any_item_on_obj(obj = Objs.MAP_TABLE_38315) {
    studyMap(player, player.attr[INTERACTING_ITEM]?.get()?.id)
}

on_button(interfaceId = RunecraftingGuild.MAP_INTERFACE, component = 11) {
    player.closeInterface(RunecraftingGuild.MAP_INTERFACE)
}

RunecraftingGuild.MACHINES.forEach { (machine, animation) ->
    on_obj_option(obj = machine, option = "Activate") {
        val obj = player.getInteractingGameObj()
        player.faceTile(obj.tile)
        player.world.players.forEach { viewer ->
            if (viewer.tile.isWithinRadius(obj.tile, 15)) viewer.write(LocAnimMessage(gameObject = obj, animation = animation))
        }
        player.message("You activate the ${obj.getDef(player.world.definitions).name.lowercase()}.")
    }
}

RunecraftingGuild.BOOKCASES.forEach { bookcase ->
    on_obj_option(obj = bookcase, option = "Search") {
        player.message("The bookcase is full of runecrafting theory, far too dense to read now.")
    }
}
