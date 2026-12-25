package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries

/**
 * HERC-PYRAMID-PLUNDER: recharging / emptying the Pharaoh's sceptre at the Guardian mummy.
 * Port of Zenyte (Near-Reality) pyramidplunder/npc/GuardianMummyDialogue.java charge()/uncharge()/getNeededMaterialAmount() and
 * item/UnchargedSceptreOnMummy.java + item/ChargedSceptreOnMummy.java. OSRS Wiki Pharaoh's sceptre (Recharging): only an empty
 * sceptre; 6 gold, 12 stone or 24 pottery/ivory artefacts (noted ones count too).
 * DIARIES-OSRS 46-48 (Wiki, 25-12): a full sceptre holds 3 charges, 10 / 25 / 50 / 100 with the easy / medium / hard / elite Desert diary,
 * and can be recharged at any time (the charges left are not paid back). This cache only has the 3-charge sceptre: above 3 the number is
 * kept on the item (ItemAttribute.CHARGES).
 * Zenyte's uncharge() returns early when the player DOES carry a charged sceptre (inverted check); here it empties it, as the
 * dialogue ("It is done.") intends.
 */
object PlunderSceptre {
    enum class Kind(val needed: Int, val artefacts: List<Int>, val label: String) {
        GOLD(6, listOf(Items.GOLD_SEAL, Items.GOLDEN_SCARAB, Items.GOLDEN_STATUETTE), "gold"),
        STONE(12, listOf(Items.STONE_SEAL, Items.STONE_SCARAB, Items.STONE_STATUETTE), "stone"),
        POTTERY_IVORY(24, listOf(Items.POTTERY_SCARAB, Items.POTTERY_STATUETTE, Items.IVORY_COMB),
            "pottery or ivory"),
    }

    const val EMPTY = Items.PHARAOHS_SCEPTRE
    const val FULL = Items.PHARAOHS_SCEPTRE_3
    val CHARGED = listOf(Items.PHARAOHS_SCEPTRE_3, Items.PHARAOHS_SCEPTRE_2, Items.PHARAOHS_SCEPTRE_1)

    /** Artefact ids incl. the noted ones (unnoted id + 1 in this cache: 9026/9027 .. 9042/9043), in Zenyte's search order. */
    fun ids(kind: Kind): List<Int> = kind.artefacts.flatMap { listOf(it, it + 1) }

    fun carried(inventory: ItemContainer, kind: Kind): Int = ids(kind).sumOf { inventory.getItemCount(it) }

    private fun holder(player: Player, id: Int): ItemContainer? = when {
        player.inventory.contains(id) -> player.inventory
        player.equipment.contains(id) -> player.equipment
        else -> null
    }

    /** What a full sceptre holds for this player. */
    fun maxCharges(player: Player): Int = intArrayOf(3, 10, 25, 50, 100)[Diaries.claimed(player, Diaries.Diary.DESERT).coerceIn(0, 4)]

    fun charges(item: Item): Int =
        when (item.id) {
            Items.PHARAOHS_SCEPTRE_3 -> maxOf(3, item.getAttr(ItemAttribute.CHARGES) ?: 3)
            Items.PHARAOHS_SCEPTRE_2 -> 2
            Items.PHARAOHS_SCEPTRE_1 -> 1
            else -> 0
        }

    /** A sceptre with [charges]. */
    fun of(charges: Int): Item =
        when {
            charges <= 0 -> Item(EMPTY)
            charges > 3 -> Item(FULL).also { it.putAttr(ItemAttribute.CHARGES, charges) }
            else -> Item(CHARGED[3 - charges])
        }

    /** The carried sceptre with the fewest charges (inventory first), or null. */
    private fun lowest(player: Player): Pair<ItemContainer, Int>? =
        listOf(player.inventory, player.equipment)
            .flatMap { c -> (0 until c.capacity).filter { c[it]?.id.let { id -> id == EMPTY || id in CHARGED } }.map { c to it } }
            .minByOrNull { (c, slot) -> charges(c[slot]!!) }

    /** Charges of the sceptre [charge] would take, null without one. */
    fun carriedCharges(player: Player): Int? = lowest(player)?.let { (c, slot) -> charges(c[slot]!!) }

    fun hasEmpty(player: Player) = holder(player, EMPTY) != null
    fun hasCharged(player: Player) = CHARGED.any { holder(player, it) != null }

    sealed class Result {
        object NoSceptre : Result()
        data class TooFew(val needed: Int) : Result()
        object Charged : Result()
    }

    /** Takes exactly [Kind.needed] artefacts (all-or-nothing) and fills the sceptre with the fewest charges; a full one is refused. */
    fun charge(player: Player, kind: Kind): Result {
        val (container, slot) = lowest(player) ?: return Result.NoSceptre
        val max = maxCharges(player)
        if (charges(container[slot]!!) >= max) return Result.NoSceptre
        if (carried(player.inventory, kind) < kind.needed) return Result.TooFew(kind.needed)
        var left = kind.needed
        for (id in ids(kind)) {
            if (left == 0) break
            val take = minOf(left, player.inventory.getItemCount(id))
            if (take <= 0) continue
            left -= player.inventory.remove(id, take, assureFullRemoval = true).completed
        }
        check(left == 0) { "artefacts vanished while charging the sceptre" }
        container[slot] = of(max)
        return Result.Charged
    }

    /** Empties the first charged sceptre carried (inventory first, then worn). */
    fun uncharge(player: Player): Boolean {
        for (id in CHARGED) {
            val container = holder(player, id) ?: continue
            val slot = container.getItemIndex(id, skipAttrItems = false)
            if (slot < 0) continue
            container[slot] = Item(EMPTY)
            return true
        }
        return false
    }
}
