package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.content.areas.kourend.lizardmen.LizardmenDrops
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.deadman.items.BookOfTheDead

/*
 * KOUREND-RESTEN-2512 (owner 25-12: "de boat daarnaartoe, travelmogelijkheden, alle teleports"). Rules: OSRS Wiki "Veos", "Xeric's talisman",
 * "Book of the Dead", "Old Memorial" (25-12-2026); tiles of the teleports: TSPS-241 items/KourendTravelItems.plugin.js.
 * The sailing itself is in kourend_objects.plugin.kts with the other ferrymen (KourendFerries).
 */

// ------------------------------------------------------------------------------------------------------------------- Veos

// One tile beside his OSRS post (3054, 3245): the 667 dock has a crate there.
spawn_npc(npc = KourendNpcs.VEOS_PORT_SARIM, x = 3053, z = 3246, height = 0, walkRadius = 1)
spawn_npc(npc = KourendNpcs.VEOS_PISCARILIUS, x = 1824, z = 3690, height = 0, walkRadius = 1)

listOf(KourendNpcs.VEOS_PORT_SARIM to "Port Piscarilius", KourendNpcs.VEOS_PISCARILIUS to "Port Sarim").forEach { (veos, across) ->
    on_npc_option(npc = veos, option = "talk-to") {
        player.queue {
            chatNpc("Hello there, traveller. My ship is ready. Where would you like to go?", npc = veos)
            when (options("$across.", "Land's End.", "I'm okay here, thanks.")) {
                1 -> KourendFerries.FERRIES.first { it.npc == veos && it.option == across.lowercase() }.let { KourendFerries.sail(player, it) }
                2 -> KourendFerries.FERRIES.first { it.npc == veos && it.option == "land's end" }.let { KourendFerries.sail(player, it) }
                3 -> chatPlayer("I'm okay here, thanks.")
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------------ Xeric's talisman

val HONOUR = AttributeKey<Boolean>(persistenceKey = "xerics_talisman_honour")
val ANCIENT_TABLET = 24915
val FANG = LizardmenDrops.LIZARDMAN_FANG
val INERT = LizardmenDrops.XERICS_TALISMAN_INERT
val TALISMAN = 24918
val MAX_FANGS = 1000
val DISMANTLED_FANGS = 100

fun charges(item: Item): Int = item.attr[ItemAttribute.CHARGES] ?: 0

fun chargedTalisman(amount: Int): Item = if (amount <= 0) Item(INERT) else Item(TALISMAN).also { it.attr[ItemAttribute.CHARGES] = amount }

fun checkTalisman(player: Player, item: Item?) {
    val left = item?.let { charges(it) } ?: 0
    player.message(if (left == 1) "Your talisman has one charge left." else "Your talisman has ${"%,d".format(java.util.Locale.US, left)} charges left.")
}

/** One charge per trip; [worn] = the talisman around his neck, else the one in inventory slot [slot]. */
fun rubTalisman(player: Player, worn: Boolean, slot: Int, place: KourendTeleports.Place) {
    fun held() = if (worn) player.equipment[EquipmentType.AMULET.id] else player.inventory[slot]
    if (place === KourendTeleports.HONOUR && player.attr[HONOUR] != true) {
        player.message("You need to use an ancient tablet on the talisman before it can take you there.")
        return
    }
    player.canTeleport(TeleportType.JEWELRY) {
        val item = held()?.takeIf { it.id == TALISMAN } ?: return@canTeleport
        val next = chargedTalisman(charges(item) - 1)
        if (worn) player.equipment[EquipmentType.AMULET.id] = next else player.inventory[slot] = next
        player.teleport(place.tile, TeleportType.JEWELRY)
        if (next.id == INERT) player.message("Your talisman has run out of charges.")
    }
}

on_item_option(TALISMAN, "rub") {
    val slot = player.getInteractingItemSlot()
    player.queue {
        val places = KourendTeleports.XERIC
        val place = places.getOrNull(options(*places.map { it.name }.toTypedArray(), title = "Where would you like to teleport to?") - 1) ?: return@queue
        rubTalisman(player, worn = false, slot = slot, place = place)
    }
}
on_item_option(TALISMAN, "check") { checkTalisman(player, player.getInteractingItem()) }
on_item_option(TALISMAN, "uncharge") {
    val slot = player.getInteractingItemSlot()
    val left = charges(player.inventory[slot] ?: return@on_item_option)
    if (!player.inventory.contains(FANG) && !player.inventory.hasFreeSpace()) {
        player.message("You don't have enough inventory space.")
        return@on_item_option
    }
    player.inventory[slot] = Item(INERT)
    if (left > 0) player.inventory.add(FANG, left)
    player.message("You remove the fangs from the talisman.")
}
on_item_option(INERT, "check") { player.message("The talisman is inert. Lizardman fangs will charge it.") }
on_item_option(INERT, "dismantle") {
    val slot = player.getInteractingItemSlot()
    player.queue {
        if (options("Yes.", "No.", title = "Dismantle the talisman for $DISMANTLED_FANGS lizardman fangs?") != 1) return@queue
        if (player.inventory[slot]?.id != INERT) return@queue
        player.inventory[slot] = null
        player.inventory.add(FANG, DISMANTLED_FANGS)
    }
}

listOf(INERT, TALISMAN).forEach { talisman ->
    on_item_on_item(item1 = FANG, item2 = talisman) {
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == talisman }
        val now = charges(player.inventory[slot] ?: return@on_item_on_item)
        val add = minOf(player.inventory.getItemCount(FANG), MAX_FANGS - now)
        if (add <= 0) {
            player.message("The talisman cannot hold any more charges.")
        } else if (player.inventory.remove(FANG, add, assureFullRemoval = true).hasSucceeded()) {
            player.inventory[slot] = chargedTalisman(now + add)
            checkTalisman(player, player.inventory[slot])
        }
    }
    on_item_on_item(item1 = ANCIENT_TABLET, item2 = talisman) {
        if (player.attr[HONOUR] == true) {
            player.message("Your talisman already knows the way to Xeric's Honour.")
        } else if (player.inventory.remove(ANCIENT_TABLET, 1, assureFullRemoval = true).hasSucceeded()) {
            player.attr[HONOUR] = true
            player.message("The symbols of the tablet sink into the talisman. It can now take you to Xeric's Honour.")
        }
    }
}

/** The worn menu of an item as far as this cache gives it. */
fun wornOption(item: Int, option: String, logic: Plugin.() -> Unit) {
    if (world.definitions.get(ItemDef::class.java, item).equipmentMenu.any { it.equals(option, ignoreCase = true) }) on_equipment_option(item, option = option, logic = logic)
}
KourendTeleports.XERIC.forEach { place -> wornOption(TALISMAN, place.name) { rubTalisman(player, worn = true, slot = -1, place = place) } }
wornOption(INERT, "Check") { player.message("The talisman is inert. Lizardman fangs will charge it.") }

// -------------------------------------------------------------------------------------- Book of the Dead and the Old Memorial

on_item_option(BookOfTheDead.ITEM, "reminisce") {
    player.queue {
        val places = KourendTeleports.MEMORIES
        val place = places.getOrNull(options(*places.map { it.name }.toTypedArray(), title = "Where would you like to teleport to?") - 1) ?: return@queue
        if (BookOfTheDead.charges(player) <= 0) {
            player.message("The book has no charges left. The Old Memorial north of Land's End can recharge it.")
            return@queue
        }
        player.canTeleport(TeleportType.JEWELRY) {
            player.attr[BookOfTheDead.CHARGES] = BookOfTheDead.charges(player) - 1
            player.teleport(place.tile, TeleportType.JEWELRY)
        }
    }
}

val OLD_MEMORIAL = 70195
val MEMORIAL_RUNES = listOf(Items.LAW_RUNE, Items.BODY_RUNE, Items.MIND_RUNE, Items.SOUL_RUNE)

fun recharge(player: Player) {
    if (!player.inventory.contains(BookOfTheDead.ITEM)) {
        player.message("The memorial is old and weathered.")
        return
    }
    val now = BookOfTheDead.charges(player)
    val add = minOf(MEMORIAL_RUNES.minOf { player.inventory.getItemCount(it) }, BookOfTheDead.MAX_CHARGES - now)
    if (now >= BookOfTheDead.MAX_CHARGES) {
        player.message("Your book is already fully charged.")
    } else if (add <= 0) {
        player.message("You need a law, body, mind and soul rune for every charge.")
    } else {
        MEMORIAL_RUNES.forEach { player.inventory.remove(it, add, assureFullRemoval = true) }
        player.attr[BookOfTheDead.CHARGES] = now + add
        player.addXp(Skills.MAGIC, 10.0 * add)
        BookOfTheDead.check(player)
    }
}
if (free(OLD_MEMORIAL)) {
    on_obj_option(obj = OLD_MEMORIAL, option = 1) { recharge(player) }
    on_item_on_obj(obj = OLD_MEMORIAL, item = BookOfTheDead.ITEM) { recharge(player) }
}

/** kourend_objects.plugin.kts has the same test; a script cannot see another script's functions. */
fun free(obj: Int): Boolean =
    world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, obj) != null && 1 !in world.plugins.boundObjectOptions(obj)
