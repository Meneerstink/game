package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.skills.cooking.CookingData

/**
 * LIJST 24-12 point 4: the better harpoons (OSRS Wiki "Dragon harpoon", "Crystal harpoon", "Infernal harpoon", read 25-12).
 * - Dragon: 61 Fishing, 20% more catches than a harpoon.
 * - Crystal: 71 Fishing, 35% more catches; 10,000 charges, one per fish, +100 per crystal shard up to 20,000; empty = inactive.
 * - Infernal: 75 Fishing, 20% more catches; 1 in 3 harpooned fish is cooked on the spot and lost for half its Cooking xp (no Cooking
 *   level needed), which costs one of its 5,000 charges; empty = uncharged. Made with a Smouldering stone on a Dragon harpoon at
 *   75 Fishing + 85 Cooking (350 Cooking xp + 200 Fishing xp); recharged with another stone or Dragon harpoon.
 * All of them work wielded or carried. SOURCE_GAP (ADAPTED): the wiki pages do not say what an inactive crystal / uncharged infernal
 * harpoon does at a spot; like the other crystal and infernal tools they fish as a Dragon harpoon here.
 */
object Harpoons {
    const val CRYSTAL_START = 10_000
    const val CRYSTAL_MAX = 20_000
    const val CRYSTAL_PER_SHARD = 100
    const val INFERNAL_CHARGES = 5_000
    const val INFERNAL_FISHING = 75
    const val INFERNAL_COOKING = 85

    /** Best first: the one a player carries several of is the first that its level allows. */
    enum class Kind(val item: Int, val level: Int, val boost: Double) {
        CRYSTAL(FishingItems.CRYSTAL_HARPOON, 71, 1.35),
        INFERNAL(FishingItems.INFERNAL_HARPOON, INFERNAL_FISHING, 1.2),
        DRAGON(KourendItems.DRAGON_HARPOON, 61, 1.2),
        CRYSTAL_INACTIVE(FishingItems.CRYSTAL_HARPOON_INACTIVE, 61, 1.2),
        INFERNAL_UNCHARGED(FishingItems.INFERNAL_HARPOON_UNCHARGED, 61, 1.2),
    }

    /** Every item id that has the Fishstabber special attack. */
    val ALL: IntArray = Kind.values().map { it.item }.toIntArray()

    private fun slotItem(player: Player, id: Int): Item? =
        player.equipment[EquipmentType.WEAPON.id]?.takeIf { it.id == id } ?: player.inventory.firstOrNull { it != null && it.id == id }

    fun has(player: Player, id: Int): Boolean = player.inventory.contains(id) || player.equipment.contains(id)

    /** The better harpoon this player fishes with at Fishing [level], or null (ordinary harpoon, or none). */
    fun best(player: Player, level: Int = player.skills.getCurrentLevel(Skills.FISHING)): Kind? =
        Kind.values().firstOrNull { level >= it.level && has(player, it.item) }

    /** The better harpoon of [carried] item ids at Fishing [level] (the rule of [best], for tests). */
    fun best(carried: Set<Int>, level: Int): Kind? = Kind.values().firstOrNull { level >= it.level && it.item in carried }

    fun charges(item: Item): Int =
        item.getAttr(ItemAttribute.CHARGES) ?: when (item.id) {
            FishingItems.CRYSTAL_HARPOON -> CRYSTAL_START
            FishingItems.INFERNAL_HARPOON -> INFERNAL_CHARGES
            else -> 0
        }

    /** Takes one charge of the [kind] harpoon; at zero it turns into its empty form where it is (hand or inventory). */
    fun useCharge(player: Player, kind: Kind) {
        val empty =
            when (kind) {
                Kind.CRYSTAL -> FishingItems.CRYSTAL_HARPOON_INACTIVE
                Kind.INFERNAL -> FishingItems.INFERNAL_HARPOON_UNCHARGED
                else -> return
            }
        val worn = player.equipment[EquipmentType.WEAPON.id]?.takeIf { it.id == kind.item }
        val slot = if (worn != null) -1 else (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id == kind.item } ?: return
        val item = worn ?: player.inventory[slot] ?: return
        val left = charges(item) - 1
        if (left > 0) {
            item.putAttr(ItemAttribute.CHARGES, left)
            return
        }
        if (worn != null) player.equipment[EquipmentType.WEAPON.id] = Item(empty) else player.inventory[slot] = Item(empty)
        player.message(
            if (kind == Kind.CRYSTAL) "Your crystal harpoon has run out of charges." else "Your infernal harpoon has run out of charges.",
        )
    }

    /** Crystal shards on a crystal harpoon (active or inactive): 100 charges each, as many shards as fit under 20,000. */
    fun addShards(player: Player, harpoonSlot: Int) {
        val item = player.inventory[harpoonSlot] ?: return
        if (item.id != FishingItems.CRYSTAL_HARPOON && item.id != FishingItems.CRYSTAL_HARPOON_INACTIVE) return
        val now = charges(item)
        val shards = minOf(player.inventory.getItemCount(Items.CRYSTAL_SHARD), (CRYSTAL_MAX - now) / CRYSTAL_PER_SHARD)
        if (shards <= 0) return player.message("Your crystal harpoon cannot hold any more charges.")
        if (!player.inventory.remove(Items.CRYSTAL_SHARD, shards, assureFullRemoval = true).hasSucceeded()) return
        val charged = Item(FishingItems.CRYSTAL_HARPOON)
        charged.putAttr(ItemAttribute.CHARGES, now + shards * CRYSTAL_PER_SHARD)
        player.inventory[harpoonSlot] = charged
        player.message("You add $shards crystal shard${if (shards == 1) "" else "s"} to your harpoon. It has ${now + shards * CRYSTAL_PER_SHARD} charges.")
    }

    /** Smouldering stone on a Dragon harpoon: the Infernal harpoon. False when a level is missing. */
    fun makeInfernal(player: Player): Boolean {
        if (player.skills.getMaxLevel(Skills.FISHING) < INFERNAL_FISHING || player.skills.getMaxLevel(Skills.COOKING) < INFERNAL_COOKING) {
            player.message("You need $INFERNAL_FISHING Fishing and $INFERNAL_COOKING Cooking to make an infernal harpoon.")
            return false
        }
        if (!player.inventory.contains(FishingItems.SMOULDERING_STONE) || !player.inventory.contains(KourendItems.DRAGON_HARPOON)) return false
        player.inventory.remove(FishingItems.SMOULDERING_STONE)
        player.inventory.remove(KourendItems.DRAGON_HARPOON)
        player.inventory.add(FishingItems.INFERNAL_HARPOON)
        player.addXp(Skills.COOKING, 350.0)
        player.addXp(Skills.FISHING, 200.0)
        player.message("You infuse the smouldering stone into the harpoon to make an infernal harpoon.")
        return true
    }

    /** A Smouldering stone or a Dragon harpoon ([with]) on an uncharged infernal harpoon: 5,000 charges again. */
    fun rechargeInfernal(player: Player, with: Int) {
        if (!player.inventory.contains(FishingItems.INFERNAL_HARPOON_UNCHARGED) || !player.inventory.remove(with).hasSucceeded()) return
        player.inventory.remove(FishingItems.INFERNAL_HARPOON_UNCHARGED)
        player.inventory.add(FishingItems.INFERNAL_HARPOON)
        player.message("You recharge your infernal harpoon.")
    }

    fun check(player: Player, item: Item) {
        player.message("Your ${if (item.id == FishingItems.CRYSTAL_HARPOON) "crystal" else "infernal"} harpoon has ${charges(item)} charges left.")
    }

    fun checkCarried(player: Player, id: Int) {
        slotItem(player, id)?.let { check(player, it) }
    }

    /** Half the Cooking xp of the fish the infernal harpoon cooks away, or null for something that cannot be cooked. */
    fun infernalXp(rawFish: Int): Double? = CookingData.values().firstOrNull { it.raw == rawFish }?.let { it.experience / 2 }

    /**
     * The infernal harpoon's 1 in 3: true = the fish is cooked and gone (half Cooking xp, one charge), the caller gives no fish.
     * [roll] is 0, 1 or 2.
     */
    fun infernalCooks(player: Player, kind: Kind?, rawFish: Int, roll: Int = java.util.concurrent.ThreadLocalRandom.current().nextInt(3)): Boolean {
        if (kind != Kind.INFERNAL || roll != 0) return false
        val xp = infernalXp(rawFish) ?: return false
        player.addXp(Skills.COOKING, xp)
        player.filterableMessage("Your infernal harpoon incinerates the fish.")
        useCharge(player, Kind.INFERNAL)
        return true
    }
}
