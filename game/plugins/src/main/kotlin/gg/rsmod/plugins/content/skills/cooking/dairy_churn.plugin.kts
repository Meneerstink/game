package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.fs.def.ObjectDef

/* Every "Dairy churn" with a Churn option, the imported Hosidius one included, by its cache name. */
(0 until world.definitions.getCount(ObjectDef::class.java)).forEach { id ->
    val def = world.definitions.getNullable(ObjectDef::class.java, id) ?: return@forEach
    if (!def.name.equals("Dairy churn", ignoreCase = true)) return@forEach
    val slot = def.options.indexOfFirst { it.equals("Churn", ignoreCase = true) } + 1
    if (slot == 0) return@forEach
    on_obj_option(obj = id, option = slot) { DairyChurn.open(player) }
    DairyChurn.INPUTS.forEach { item -> on_item_on_obj(obj = id, item = item) { DairyChurn.open(player) } }
}
