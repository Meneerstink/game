package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment

/**
 * OSRS-IMPORT breath-charged shields: Dragonfire shield, Dragonfire ward, Ancient wyvern shield (OSRS Wiki item pages, DFS fetched
 * 2026-09-16, ward and wyvern shield 2026-09-17c). Shared rules: "up to a maximum of 50 charges"; "Each breath attack gives the
 * ward one charge, and each charge increases its Melee and Ranged defensive bonuses by +1"; "The Inspect or Check option, while
 * the ward is in the inventory or equipped respectively, can be used to check its current number of charges"; Empty drains "all of
 * the ... charges at once ... in a harmless burst" (wyvern shield message quoted verbatim in [Family.emptyMessage]); "it can only be
 * traded when completely uncharged".
 * - Dragonfire shield / ward: charged by "the dragonfire attacks of adult dragons" and "the breath attacks of wyverns".
 * - Ancient wyvern shield: charged with fossils or numulites ("Recharge"), not by breath - [gainChargeFromDragonfire] skips it.
 *
 * The ward and the wyvern shield are two cache items each (charged / uncharged): the charged id exists only while charges > 0.
 * Charges live in [ItemAttribute.CHARGES]; the Dragonfire shield never assumes a full counter by id alone.
 *
 * Night run 26-12: a ward or wyvern shield gives +1 stab/slash/crush/ranged defence per charge ([bonusCorrection]; it had the full +50 at
 * one charge) and the ward's Activate works ([DragonfireBlast]). The Dragonfire shield does the same (owner 26-12: as in OSRS), +20 without charges to +70 with 50.
 *
 * SOURCE_GAP / not built yet (recorded in OSRS_IMPORT_MASTER.yml): the Operate breath attack of the wyvern shield and its fossil /
 * numulite Recharge, the trade lock while charged.
 */
object DragonfireShield {
    const val MAX_CHARGES = 50

    class Family(
        val charged: Int,
        val uncharged: Int,
        val noun: String,
        val emptyMessage: String,
        val breathCharged: Boolean,
        /** What the charged id holds when it carries no counter: full, or nothing at all. */
        val fullWithoutCounter: Boolean = true,
    ) {
        val ids: Set<Int> = setOf(charged, uncharged)
    }

    val FAMILIES: List<Family> =
        listOf(
            Family(
                Items.DRAGONFIRE_SHIELD,
                Items.DRAGONFIRE_SHIELD_11284,
                "shield",
                "You empty the shield of its remaining charges, releasing them in a harmless burst.",
                breathCharged = true,
                fullWithoutCounter = false,
            ),
            Family(
                Items.DRAGONFIRE_WARD,
                Items.DRAGONFIRE_WARD_UNCHARGED,
                "ward",
                "You empty the ward of its remaining charges, releasing them in a harmless burst.",
                breathCharged = true,
            ),
            Family(
                Items.ANCIENT_WYVERN_SHIELD,
                Items.ANCIENT_WYVERN_SHIELD_UNCHARGED,
                "shield",
                "You vent the shield's remaining charges harmlessly into the air.",
                breathCharged = false,
            ),
        )

    fun familyOf(itemId: Int): Family? = FAMILIES.firstOrNull { itemId in it.ids }

    /**
     * The shield's charges. The ward's and wyvern shield's charged id "exists only while charges > 0", so a charged-id item that
     * carries no counter (spawned with `item`, or from before this model) is a full one; it used to read as 0, which made Inspect
     * report 0 and Empty skip its burst sound (owner 2026-09-18). A charged-id Dragonfire shield without a counter was forged here
     * before 26-12 and never took a breath: 0.
     */
    fun charges(item: Item): Int {
        item.attr[ItemAttribute.CHARGES]?.let { return it }
        val family = familyOf(item.id) ?: return 0
        return if (family.fullWithoutCounter && item.id == family.charged) MAX_CHARGES else 0
    }

    /** [item] holding [charges] (0-50): the family's charged id while it holds any, its uncharged id at 0. */
    fun withCharges(
        item: Item,
        charges: Int,
    ): Item {
        val clamped = charges.coerceIn(0, MAX_CHARGES)
        val family = familyOf(item.id)
        val id = if (family == null) item.id else if (clamped > 0) family.charged else family.uncharged
        return Item(id, item.amount).copyAttr(item).also {
            if (clamped > 0) it.attr[ItemAttribute.CHARGES] = clamped else it.attr.remove(ItemAttribute.CHARGES)
        }
    }

    /**
     * The charged id carries the stats of 50 charges: what a worn [item] with fewer charges lacks on each melee and ranged defence. An
     * uncharged Dragonfire shield that still carries a counter (from before 26-12) gets those charges on top.
     */
    fun bonusCorrection(item: Item): Int {
        val family = familyOf(item.id) ?: return 0
        return charges(item) - if (item.id == family.charged) MAX_CHARGES else 0
    }

    fun inspectMessage(item: Item): String = "The ${familyOf(item.id)?.noun ?: "shield"} has ${charges(item)} charges."

    /** "the shield will absorb one charge per adult dragon dragonfire attack... although it will still discharge dragonfire." */
    fun gainChargeFromDragonfire(player: Player) {
        val shield = player.getEquipment(EquipmentType.SHIELD) ?: return
        if (familyOf(shield.id)?.breathCharged != true) return
        val current = charges(shield)
        if (current >= MAX_CHARGES) return
        player.equipment[EquipmentType.SHIELD.id] = withCharges(shield, current + 1)
    }
}
