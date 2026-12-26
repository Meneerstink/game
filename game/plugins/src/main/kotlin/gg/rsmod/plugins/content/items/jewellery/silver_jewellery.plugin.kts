package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.plugins.content.items.jewellery.SilverJewellery.Jewel
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilJeweller

/* AUDIT-2612: Check, Break, Options and Rub of the enchanted opal, jade and topaz jewellery (SilverJewellery). */

Jewel.values().forEach { jewel ->
    if (jewel == Jewel.AMULET_OF_CHEMISTRY) {
        on_item_option(jewel.item, "Options") { player.queue { chemistryOptions() } }
        on_equipment_option(jewel.item, "Options") { player.queue { chemistryOptions() } }
    } else {
        on_item_option(jewel.item, "Check") { player.message(SilverJewellery.checkMessage(player, jewel)) }
        on_equipment_option(jewel.item, "Check") { player.message(SilverJewellery.checkMessage(player, jewel)) }
    }
    on_item_option(jewel.item, "Break") {
        val slot = player.getInteractingItemSlot()
        player.queue {
            val left = SilverJewellery.chargesLeft(player, jewel)
            if (options("Yes, break it.", "No.", title = "Break it? ($left of ${jewel.charges} charges left)") != 1) return@queue
            if (player.inventory[slot]?.id != jewel.item) return@queue
            player.inventory[slot] = null
            player.attr.remove(jewel.used)
            player.message("The jewellery breaks. Your next one will have ${jewel.charges} charges.") // ADAPTED, no wiki quote
        }
    }
}

/** Amulet of chemistry: "continue making potions or stop depending on the choice selected in the Options menu" (texts ADAPTED). */
suspend fun QueueTask.chemistryOptions() {
    player.message(SilverJewellery.checkMessage(player, Jewel.AMULET_OF_CHEMISTRY))
    val stops = player.attr[SilverJewellery.CHEMISTRY_STOP] == true
    val choice = options("Continue making potions.", "Stop making potions.", title = "When the amulet crumbles (now: ${if (stops) "stop" else "continue"})")
    if (choice == 1 || choice == 2) player.attr[SilverJewellery.CHEMISTRY_STOP] = choice == 2
}

fun Player.teleportWithSilver(
    used: Int,
    family: List<Int>,
    label: String,
    worn: EquipmentType?,
    destination: () -> Tile,
) {
    canTeleport(TeleportType.JEWELRY) {
        val replacement = SigilJeweller.keep(this, used, SilverJewellery.next(family, used))
        if (!JewelleryCharge.spend(this, used, replacement, worn)) return@canTeleport
        message("You rub the ${label.substringBefore(' ')}...")
        teleport(destination(), TeleportType.JEWELRY)
        message("<col=7f007f>${SilverJewellery.usesMessage(label, family, used)}")
    }
}

SilverJewellery.RETURNING.forEach { ring ->
    on_item_option(ring, "Rub") {
        player.teleportWithSilver(ring, SilverJewellery.RETURNING, "ring of returning", null) { SilverJewellery.respawnTile(player) }
    }
    on_equipment_option(ring, "Rub") {
        player.teleportWithSilver(ring, SilverJewellery.RETURNING, "ring of returning", EquipmentType.RING) { SilverJewellery.respawnTile(player) }
    }
}

/** OSRS Wiki "Necklace of passage". Its fourth destination, Wyrmscraig, is not in this world. */
val PASSAGE_LOCATIONS =
    listOf(
        "Wizards' Tower" to Tile(3114, 3179),
        "The Outpost" to Tile(2430, 3349),
        "Eagles' Eyrie" to Tile(3405, 3158),
    )

SilverJewellery.PASSAGE.forEach { necklace ->
    on_item_option(necklace, "Rub") {
        player.queue {
            val choice = options(*(PASSAGE_LOCATIONS.map { "${it.first}." } + "Nowhere.").toTypedArray(), title = "Where would you like to teleport to?")
            val place = PASSAGE_LOCATIONS.getOrNull(choice - 1) ?: return@queue
            player.teleportWithSilver(necklace, SilverJewellery.PASSAGE, "necklace of passage", null) { place.second }
        }
    }
    PASSAGE_LOCATIONS.forEach { (name, tile) ->
        on_equipment_option(necklace, name) {
            player.teleportWithSilver(necklace, SilverJewellery.PASSAGE, "necklace of passage", EquipmentType.AMULET) { tile }
        }
    }
    on_equipment_option(necklace, "Wyrmscraig") { player.message("Wyrmscraig can't be reached from this world.") } // ADAPTED
}
