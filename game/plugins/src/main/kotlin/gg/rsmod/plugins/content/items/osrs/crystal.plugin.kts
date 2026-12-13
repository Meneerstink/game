package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR

/**
 * OSRS-IMPORT Bow of Faerdhinen and crystal armour charging, Check, Uncharge and Revert (rules and sources in
 * [CrystalEquipment]). Messages are ADAPTED.
 *
 * Uncharge/Revert sourced from OSRS Wiki "Bow of faerdhinen" and "Crystal equipment" (fetched 2026-09-16):
 * - Armour ("Crystal equipment#Reverting"): "Dismantling a crystal armour piece will return the crystal armour seeds to the
 *   player but all crystal shard charges that were previously loaded will be lost" - as many [Items.CRYSTAL_ARMOUR_SEED]s as the piece was sung from (helm 1, legs 2, body 3; N11/07 05-12, was 1)
 *   per piece, from either its active or inactive state (both list "Revert" in this cache).
 * - Bow of Faerdhinen ("Bow of faerdhinen#Reverting"): "Unlike other crystal equipment, players cannot directly revert the
 *   bow to an enhanced crystal weapon seed. In order to receive the seed back, players must bring an inactive bow to a
 *   singing bowl" - so its "Uncharge" (only listed on the active [Items.BOW_OF_FAERDHINEN], not the inactive one) is not a
 *   seed reversion at all, only a manual discharge to the inactive item with the shards lost, i.e. the same transition
 *   [CrystalEquipment.withCharges] already performs at 0 charges. Singing bowls are not implemented (SOURCE_GAP, unrelated
 *   Prifddinas content) so the true seed-reversion route stays unavailable, matching real OSRS' own "not recommended" framing.
 * - Crystal bow ("Crystal bow#Reverting"): the wiki only documents the uncharged case - "When uncharged, it can also be
 *   converted back into a crystal weapon seed" - and says nothing about reverting a still-charged one; that route was
 *   already correctly left unbound below (`osrs_bows.plugin.kts` binds [Items.CRYSTAL_BOW_OSRS_INACTIVE]'s "Revert" only).
 *   Directly re-checking that page for the charged case found no further detail, so it stays SOURCE_GAP rather than
 *   assuming the same one-seed-and-lose-charges shape crystal armour uses.
 * - Bow of Faerdhinen (c)'s own "Uncharge" (it "stays charged permanently" per the wiki, so what discharging it actually
 *   produces is not stated) is left unbound: SOURCE_GAP, not guessed.
 */

fun crystalHasOption(
    itemId: Int,
    option: String,
    worn: Boolean,
): Boolean {
    val def = world.definitions.get(ItemDef::class.java, itemId)
    return (if (worn) def.equipmentMenu else def.inventoryMenu).any { it.equals(option, ignoreCase = true) }
}

val CRYSTAL_RECHARGE_SOUND = 6

/** Owner 2026-10-04 153844 ("it needs to say shard"): Check counts the crystal shards in it (100 charges each, a started shard counts). */
fun crystalStatus(item: gg.rsmod.game.model.item.Item): String {
    val charges = CrystalEquipment.charges(item)
    val shards = (charges + CrystalEquipment.CHARGES_PER_SHARD - 1) / CrystalEquipment.CHARGES_PER_SHARD
    return "It holds $shards crystal shard${if (shards == 1) "" else "s"} ($charges charges)."
}

/** Check: the shards, and for the Bow of Faerdhinen its progress towards corruption (OSRS Wiki: "indicated through the "Check" option"). */
fun crystalCheck(
    player: Player,
    item: gg.rsmod.game.model.item.Item,
) {
    player.message(crystalStatus(item))
    if (item.id == Items.BOW_OF_FAERDHINEN || item.id == Items.BOW_OF_FAERDHINEN_INACTIVE) {
        player.message("It is ${CrystalEquipment.corruptionPercent(item)}% of the way towards corruption.")
    }
}

(CrystalEquipment.INACTIVE_FOR.keys + CrystalEquipment.INACTIVE_FOR.values).flatMap { CrystalColours.withColours(it) }.forEach { id ->
    // "crystal shards must be used on it (this can be done before it is inactive as well)".
    on_item_on_item(item1 = Items.CRYSTAL_SHARD, item2 = id) {
        val first = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_item
        val second = player.attr[OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
        val slot = if (player.inventory[first]?.id == id) first else second
        val item = player.inventory[slot] ?: return@on_item_on_item
        val shards = CrystalEquipment.shardsToAdd(item, player.inventory.getItemCount(Items.CRYSTAL_SHARD))
        if (shards <= 0) {
            player.message("It cannot hold any more charges.")
            return@on_item_on_item
        }
        player.inventory.remove(Items.CRYSTAL_SHARD, shards)
        val charged = CrystalEquipment.withCharges(item, CrystalEquipment.charges(item) + shards * CrystalEquipment.CHARGES_PER_SHARD)
        player.inventory[slot] = charged
        gg.rsmod.plugins.content.mechanics.ItemMoveSounds.putIn(player) // N366: charging an item sounds like storing in it
        // OSRS `eyeglo_crystal_axe_recharge` (synth 6, wiki "List of sound IDs"; byte-identical in the 667 cache): crystal recharged
        // with shards (owner 153708: "no sound adding shards").
        player.playSound(CRYSTAL_RECHARGE_SOUND)
        player.message(crystalStatus(charged))
    }
    if (crystalHasOption(id, "Check", worn = false)) {
        on_item_option(item = id, option = "Check") {
            val item = player.inventory[player.getInteractingItemSlot()] ?: return@on_item_option
            crystalCheck(player, item)
        }
    }
    if (crystalHasOption(id, "Check", worn = true)) {
        on_equipment_option(item = id, option = "Check") {
            val worn = EquipmentType.values().mapNotNull { player.getEquipment(it) }.firstOrNull { it.id == id } ?: return@on_equipment_option
            crystalCheck(player, worn)
        }
    }
    if (crystalHasOption(id, "Uncharge", worn = false)) {
        on_item_option(item = id, option = "Uncharge") {
            val slot = player.getInteractingItemSlot()
            val item = player.inventory[slot] ?: return@on_item_option
            player.inventory[slot] = CrystalEquipment.withCharges(item, 0)
            player.message("You discharge the bow. Any crystal shards used to charge it are lost.")
        }
    }
}

// SPELER-20261210-9/03, OSRS Wiki "Crystal equipment#Recolouring": "You will need one crystal per piece of armour or weapon you wish to
// recolour and they are used up when applied to the item". The crystal shard charges stay (it is the same item in another colour).
CrystalColours.Clan.values().forEach { clan ->
    CrystalColours.RECOLOURABLE.forEach { id ->
        on_item_on_item(item1 = clan.crystal, item2 = id) {
            val first = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_item
            val second = player.attr[OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
            val slot = if (player.inventory[first]?.id == id) first else second
            val crystalSlot = if (slot == first) second else first
            val item = player.inventory[slot]?.takeIf { it.id == id } ?: return@on_item_on_item
            if (player.inventory[crystalSlot]?.id != clan.crystal) return@on_item_on_item
            val recoloured = CrystalColours.recolour(item, clan)
            if (recoloured == null) {
                player.message("This item already has the colour of that clan.")
                return@on_item_on_item
            }
            if (!player.inventory.remove(clan.crystal, 1, beginSlot = crystalSlot).hasSucceeded()) return@on_item_on_item
            player.inventory[slot] = recoloured
            player.playSound(CRYSTAL_RECHARGE_SOUND)
            player.message("You use the crystal to recolour the ${world.definitions.get(ItemDef::class.java, id).name}.")
        }
    }
}

// "crystal items need to give a warning when your try to revert" (owner instruction, `cRYSTAL.rtf`, 2026-09-16).
// OSRS Wiki "Crystal equipment#Recolouring": "If an armour piece is reverted to a crystal armour seed, the recolour will be lost and the
// recolouring crystal will not be refunded" - so a coloured piece gives exactly the seeds of the standard one.
CrystalEquipment.REVERT_SEED.flatMap { (standard, seed) -> CrystalColours.withColours(standard).map { it to seed } }.forEach { (id, seed) ->
    if (crystalHasOption(id, "Revert", worn = false)) {
        gg.rsmod.plugins.content.items.ItemActionGuard.selfConfirming("revert", id) // asks its own "charges are lost" question
        on_item_option(item = id, option = "Revert") {
            val slot = player.getInteractingItemSlot()
            player.inventory[slot]?.takeIf { it.id == id } ?: return@on_item_option
            val count = CrystalEquipment.revertSeedCount(id)
            val seedName = world.definitions.get(ItemDef::class.java, seed).name.lowercase()
            val itemName = if (count == 1) "a $seedName" else "$count ${seedName}s"
            player.queue {
                // Owner 2026-10-04 153739 ("the text is too long ... it cuts off"): the warning in its own box, a short question.
                messageBox("Reverting turns this item back into $itemName.", "Any crystal shard charges are lost.")
                val choice = options("Yes, revert it.", "No, cancel.", title = "Revert this item?")
                if (choice != 1) return@queue
                player.inventory[slot]?.takeIf { it.id == id } ?: return@queue
                // The seeds do not stack: the piece's own slot holds one, the rest need free slots (nothing is ever dropped or lost).
                if (player.inventory.freeSlotCount < count - 1) {
                    player.message("You need ${count - 1} free inventory space${if (count > 2) "s" else ""} to revert this item.")
                    return@queue
                }
                player.inventory[slot] = gg.rsmod.game.model.item.Item(seed, 1)
                if (count > 1) player.inventory.add(seed, count - 1, assureFullInsertion = true)
                player.message("You revert the item back into $itemName. Any crystal shard charges are lost.")
            }
        }
    }
}
