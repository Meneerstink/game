package gg.rsmod.plugins.content.objs

import gg.rsmod.game.fs.def.ObjectDef

/* The rev-667 cactus and the ones of the imported desert maps (Unkah, the Necropolis), by cache name. */
(0 until world.definitions.getCount(ObjectDef::class.java)).forEach { id ->
    val def = world.definitions.getNullable(ObjectDef::class.java, id) ?: return@forEach
    if (!def.name.startsWith("Kharidian cactus", ignoreCase = true) || !def.options.any { it.equals("Cut", ignoreCase = true) }) return@forEach
    on_obj_option(obj = id, option = "Cut") { KharidianCactus.cut(player, player.getInteractingGameObj()) }
    on_item_on_obj(obj = id, item = Items.KNIFE) { KharidianCactus.cut(player, player.getInteractingGameObj()) }
}
