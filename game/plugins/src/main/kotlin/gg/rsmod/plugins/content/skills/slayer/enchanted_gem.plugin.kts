package gg.rsmod.plugins.content.skills.slayer

/**
 * @author Alycia <https://github.com/alycii>
 */

val gemDef = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, Items.ENCHANTED_GEM)
if (gemDef.inventoryMenu.any { it.equals("Activate", true) }) on_item_option(item = Items.ENCHANTED_GEM, option = "activate") {
    SlayerGem.open(player)
}

if (gemDef.inventoryMenu.any { it.equals("Kills-left", true) }) on_item_option(item = Items.ENCHANTED_GEM, option = "kills-left") {
    SlayerGem.check(player)
}

// Bind only menus actually present in the local cache. Activate above always provides the same functional routes.
if (gemDef.inventoryMenu.any { it.equals("Check", true) }) on_item_option(Items.ENCHANTED_GEM, "Check") { SlayerGem.check(player) }
if (gemDef.inventoryMenu.any { it.equals("Partner", true) }) on_item_option(Items.ENCHANTED_GEM, "Partner") { SlayerPartners.menu(player) }
if (gemDef.inventoryMenu.any { it.equals("Log", true) }) on_item_option(Items.ENCHANTED_GEM, "Log") { SlayerLog.show(player) }

// OSRS-ONTBREKEND-2012/13: the eternal gem 26157 works as the enchanted gem (cache menu Activate/Check/Partner/Log).
val eternalDef = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, SlayerRings.ETERNAL_GEM)
eternalDef.inventoryMenu.filterNotNull().map { it.lowercase() }.forEach { option ->
    when (option) {
        "activate" -> on_item_option(SlayerRings.ETERNAL_GEM, option) { SlayerGem.open(player) }
        "check", "kills-left" -> on_item_option(SlayerRings.ETERNAL_GEM, option) { SlayerGem.check(player) }
        "partner" -> on_item_option(SlayerRings.ETERNAL_GEM, option) { SlayerPartners.menu(player) }
        "log" -> on_item_option(SlayerRings.ETERNAL_GEM, option) { SlayerLog.show(player) }
    }
}

on_npc_completed { killer, npc -> SlayerLog.record(killer, npc) }
