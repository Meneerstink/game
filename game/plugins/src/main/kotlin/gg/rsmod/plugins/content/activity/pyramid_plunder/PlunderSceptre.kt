package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

/**
 * HERC-PYRAMID-PLUNDER: recharging / emptying the Pharaoh's sceptre at the Guardian mummy.
 * Port of Zenyte (Near-Reality) pyramidplunder/npc/GuardianMummyDialogue.java charge()/uncharge()/getNeededMaterialAmount() and
 * item/UnchargedSceptreOnMummy.java + item/ChargedSceptreOnMummy.java. OSRS Wiki Pharaoh's sceptre (Recharging): only an empty
 * sceptre; 6 gold, 12 stone or 24 pottery/ivory artefacts (noted ones count too).
 * Max charges: Zenyte gives 4/5/6/8 with the Desert amulet 1-4 (OSRS ids _4.._8); this cache only has the 3-charge sceptre, so 3.
 * Zenyte's uncharge() returns early when the player DOES carry a charged sceptre (inverted check); here it empties it, as the
 * dialogue ("It is done.") intends.
 */
object PlunderSceptre {
    enum class Kind(val needed: Int, val artefacts: List<Int>, val message: String) {
        GOLD(6, listOf(Items.GOLD_SEAL, Items.GOLDEN_SCARAB, Items.GOLDEN_STATUETTE), "You recharge your sceptre with gold artefacts."),
        STONE(12, listOf(Items.STONE_SEAL, Items.STONE_SCARAB, Items.STONE_STATUETTE), "You recharge your sceptre with stone artefacts."),
        POTTERY_IVORY(24, listOf(Items.POTTERY_SCARAB, Items.POTTERY_STATUETTE, Items.IVORY_COMB),
            "You recharge your sceptre with pottery and ivory artefacts."),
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

    fun hasEmpty(player: Player) = holder(player, EMPTY) != null
    fun hasCharged(player: Player) = CHARGED.any { holder(player, it) != null }

    sealed class Result {
        object NoSceptre : Result()
        data class TooFew(val needed: Int) : Result()
        object Charged : Result()
    }

    /** Takes exactly [Kind.needed] artefacts (all-or-nothing) and turns the empty sceptre into the full one. */
    fun charge(player: Player, kind: Kind): Result {
        val container = holder(player, EMPTY) ?: return Result.NoSceptre
        val slot = container.getItemIndex(EMPTY, skipAttrItems = false)
        if (slot < 0) return Result.NoSceptre
        if (carried(player.inventory, kind) < kind.needed) return Result.TooFew(kind.needed)
        var left = kind.needed
        for (id in ids(kind)) {
            if (left == 0) break
            val take = minOf(left, player.inventory.getItemCount(id))
            if (take <= 0) continue
            left -= player.inventory.remove(id, take, assureFullRemoval = true).completed
        }
        check(left == 0) { "artefacts vanished while charging the sceptre" }
        container[slot] = Item(FULL)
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
