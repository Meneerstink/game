package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.pvp.CityGuards
import gg.rsmod.plugins.content.skills.SkillcapePerks

/*
 * AUDIT-2612: options of imported items that had no handler (boot line OSRS_OPTION_CENSUS). Sources: the OSRS Wiki page of each item.
 */

fun menuHas(id: Int, option: String, worn: Boolean): Boolean {
    val def = world.definitions.getNullable(ItemDef::class.java, id) ?: return false
    return (if (worn) def.equipmentMenu else def.inventoryMenu).any { it?.equals(option, ignoreCase = true) == true }
}

/** Binds [option] in the bag and on the worn item, where the cache has it. */
fun onBoth(id: Int, option: String, action: (Player) -> Unit) {
    if (menuHas(id, option, worn = false)) on_item_option(id, option) { action(player) }
    if (menuHas(id, option, worn = true)) on_equipment_option(id, option) { action(player) }
}

fun capeTeleport(player: Player, tile: Tile, use: SkillcapePerks.DailyUse? = null) {
    if (use != null && SkillcapePerks.remainingToday(player, use) == 0) {
        player.message("You have used all ${use.limit} of today's teleports to that place.")
        return
    }
    player.canTeleport(TeleportType.SKILLCAPE) {
        if (use != null && !SkillcapePerks.takeDailyUse(player, use)) return@canTeleport
        player.teleport(CityGuards.nearestWalkable(world, tile, radius = 4) ?: tile, TeleportType.SKILLCAPE)
    }
}

// These crystal and blessed weapons keep their strength for ever here (no charges, no light in the cache), so undoing them would only
// destroy a bought weapon: the options answer instead. Texts ADAPTED.
val PERMANENT =
    listOf(OsrsMeleeWeapons.BLADE_OF_SAELDOR, OsrsMeleeWeapons.CRYSTAL_HALBERD, OsrsMeleeWeapons.CRYSTAL_HALBERD_INACTIVE, OsrsMeleeWeapons.SARAS_BLESSED_SWORD_FULL, OsrsMeleeWeapons.SARADOMINS_BLESSED_SWORD) +
        OsrsMeleeWeapons.BLADE_OF_SAELDOR_C
PERMANENT.forEach { id ->
    onBoth(id, "Check") { it.message("This weapon does not use up any charges.") }
    onBoth(id, "Uncharge") { it.message("This weapon does not use up any charges, so there is nothing to uncharge.") }
    onBoth(id, "Revert") { it.message("This weapon does not use up any charges and can't be reverted.") }
}

// Music cape: "unlimited teleports to Falo the Bard". The trimmed cape is not in this cache.
onBoth(OsrsBootsCapes.MUSIC_CAPE, "Teleport") { capeTeleport(it, Tile(2689, 3549)) }
onBoth(OsrsBootsCapes.MUSIC_CAPE, "Trim") { it.message("This cape has no trimmed version here.") }

// Circlet of water: it only saves waterskins, and the desert drains nobody here. Text ADAPTED.
for (circlet in intArrayOf(24734, 24735)) {
    for (option in listOf("Check", "Charge", "Uncharge")) onBoth(circlet, option) { it.message("The desert heat does not make you thirsty here, so the circlet needs no water.") }
}

// Amy's saw: the off-hand saw (OSRS 24880) is not in this cache.
onBoth(25702, "Swap") { it.message("This saw can only be held in your main hand here.") }

// Soul cape: the second colour (OSRS 25346) is not in this cache.
onBoth(OsrsBootsCapes.SOUL_CAPE, "Toggle-colour") { it.message("This cape has only one colour here.") }

// The Myths' Guild is not in this world.
for (cape in intArrayOf(OsrsBootsCapes.MYTHICAL_CAPE, OsrsBootsCapes.MYTHICAL_MAX_CAPE)) {
    onBoth(cape, "Teleport") { it.message("The Myths' Guild can't be reached from this world.") }
}

// Ghommal's avernic defender 5 and 6: unlimited to the God Wars Dungeon entrance (by the large boulder). OSRS Wiki "Ghommal's hilt 5":
// "Five daily teleports to Mor Ul Rek"; hilt 6: "Unlimited teleports". The tile is the entrance side of the boulder, as its crack uses.
val GOD_WARS_BOULDER = Tile(2904, 3720)
val TZHAAR_CITY = Tile(2446, 5176)
for (defender in intArrayOf(OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_5, OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_6)) {
    val tzhaarUses = SkillcapePerks.DailyUse.GHOMMAL_TZHAAR.takeIf { defender == OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_5 }
    if (menuHas(defender, "Destinations", worn = false)) {
        on_item_option(defender, "Destinations") {
            player.queue {
                when (options("Trollheim.", "Mor Ul Rek.", "Nowhere.", title = "Where would you like to teleport to?")) {
                    1 -> capeTeleport(player, GOD_WARS_BOULDER)
                    2 -> capeTeleport(player, TZHAAR_CITY, tzhaarUses)
                }
            }
        }
    }
    if (menuHas(defender, "Trollheim", worn = true)) on_equipment_option(defender, "Trollheim") { capeTeleport(player, GOD_WARS_BOULDER) }
    if (menuHas(defender, "Mor Ul Rek", worn = true)) {
        on_equipment_option(defender, "Mor Ul Rek") { capeTeleport(player, TZHAAR_CITY, tzhaarUses) }
    }
}
