package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.inputInt
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.activity.tempoross.Tempoross
import gg.rsmod.plugins.content.areas.kourend.KourendItems

/**
 * The Tackle box from Tempoross' reward pool (OSRS Wiki "Tackle box", read 25-12): up to 35 kinds of fishing gear, bait and potions, any
 * number of each. Options View, Fill, Empty, Destroy. The contents are kept on the PLAYER, like the [FishBarrel]'s.
 * Tools have to come out before they can be used, bait does not ([bait], [useBait]). SOURCE_GAP (ADAPTED): View is a menu to take things
 * out; OSRS has a window of its own (683), which this client does not have.
 */
object TackleBox {
    const val KINDS = 35

    val CONTENTS = AttributeKey<String>(persistenceKey = "p48_tackle_box")

    /** Everything on the Wiki's list that exists here. */
    val TACKLE: Set<Int> = setOf(
        FishingItems.ANGLER_HAT, FishingItems.ANGLER_TOP, FishingItems.ANGLER_WADERS, FishingItems.ANGLER_BOOTS,
        Tempoross.SPIRIT_HEADBAND, Tempoross.SPIRIT_TOP, Tempoross.SPIRIT_WADERS, Tempoross.SPIRIT_BOOTS,
        Items.FISHBOWL_HELMET, Items.FLIPPERS, Items.DIVING_APPARATUS,
        Items.HARPOON, Items.BARBTAIL_HARPOON, KourendItems.DRAGON_HARPOON, FishingItems.INFERNAL_HARPOON, FishingItems.INFERNAL_HARPOON_UNCHARGED,
        FishingItems.CRYSTAL_HARPOON, FishingItems.CRYSTAL_HARPOON_INACTIVE, FishingItems.SPIRIT_FLAKES,
        Items.TINY_NET, Items.FISHING_ROD, Items.FLY_FISHING_ROD, Items.OILY_FISHING_ROD, Items.BARBARIAN_ROD, Items.SMALL_FISHING_NET,
        Items.BIG_FISHING_NET, Items.LOBSTER_POT, Items.KARAMBWAN_VESSEL, Items.RAW_KARAMBWANJI,
        Items.FISHING_BAIT, Items.DARK_FISHING_BAIT, SharkLure.ITEM, Items.FEATHER, Items.STRIPY_FEATHER, Items.FISH_OFFCUTS, FishingItems.SANDWORMS,
        Items.FISHING_POTION_1, Items.FISHING_POTION_2, Items.FISHING_POTION_3, Items.FISHING_POTION_4, Items.KNIFE, Items.HAMMER,
    )

    fun contents(player: Player): MutableMap<Int, Int> = FishBarrel.parse(player.attr[CONTENTS])

    private fun write(player: Player, map: Map<Int, Int>) {
        val text = FishBarrel.format(map)
        if (text.isEmpty()) player.attr.remove(CONTENTS) else player.attr[CONTENTS] = text
    }

    private fun nameOf(player: Player, item: Int): String = player.world.definitions.get(ItemDef::class.java, item).name

    /** Puts [item] in; a harpoon that has already used charges stays out, because the box only counts. */
    fun store(player: Player, item: Int): Int {
        val map = contents(player)
        if (item !in TACKLE || (item !in map && map.size >= KINDS)) return 0
        var moved = 0
        for (slot in 0 until player.inventory.capacity) {
            val held = player.inventory[slot]?.takeIf { it.id == item && !it.hasAnyAttr() } ?: continue
            val room = Int.MAX_VALUE - (map[item] ?: 0) - moved
            if (held.amount > room) break
            player.inventory[slot] = null
            moved += held.amount
        }
        if (moved == 0) return 0
        map[item] = (map[item] ?: 0) + moved
        write(player, map)
        return moved
    }

    fun fill(player: Player) {
        val moved = TACKLE.sumOf { store(player, it).toLong() }
        if (moved == 0L) player.message(if (contents(player).size >= KINDS) "The tackle box is full." else "You have nothing the tackle box can hold.")
    }

    /** Takes up to [amount] of [item] out, as much as the inventory has room for. */
    fun take(player: Player, item: Int, amount: Int): Int {
        val map = contents(player)
        val held = map[item] ?: return 0
        val out = player.inventory.add(item, minOf(amount, held), assureFullInsertion = false).completed
        if (out <= 0) return 0
        map[item] = held - out
        write(player, map)
        return out
    }

    fun empty(player: Player) {
        contents(player).toMap().forEach { (item, amount) -> take(player, item, amount) }
        player.message(if (contents(player).isEmpty()) "The tackle box is now empty." else "You don't have enough inventory space.")
    }

    suspend fun QueueTask.view() {
        while (true) {
            val held = contents(player).entries.toList()
            if (held.isEmpty()) return player.message("The tackle box is empty.")
            val (item, amount) = held.getOrNull(options(*held.map { "${nameOf(player, it.key)} x ${"%,d".format(it.value)}" }.toTypedArray(), title = "What do you want to take out?") - 1) ?: return
            val wanted = if (amount == 1) 1 else inputInt("How many would you like to take?")
            if (wanted <= 0) return
            if (take(player, item, wanted) == 0) return player.message("You don't have enough inventory space.")
        }
    }

    private fun carried(player: Player): Boolean = player.inventory.contains(Tempoross.TACKLE_BOX)

    /** Whether the box he carries holds [item]. */
    fun holds(player: Player, item: Int): Boolean = carried(player) && (contents(player)[item] ?: 0) > 0

    /** The first of [baits] he has with him: in the inventory, else in the box (Wiki: "bait can be used while it is stored inside the box"). */
    fun bait(player: Player, baits: List<Int>): Int? = baits.firstOrNull { player.inventory.contains(it) } ?: baits.firstOrNull { holds(player, it) }

    /** Uses up one of [baits], see [bait]. */
    fun useBait(player: Player, baits: List<Int>) {
        val item = bait(player, baits) ?: return
        if (player.inventory.remove(item).hasSucceeded()) return
        val map = contents(player)
        map[item] = (map[item] ?: return) - 1
        write(player, map)
    }

    /** The box was not protected in a PvP death: everything tradeable in it is the killer's (Wiki), the rest waits for his next box. */
    fun lostToKiller(player: Player): List<Item> {
        val (loot, kept) = contents(player).entries.partition { player.world.definitions.get(ItemDef::class.java, it.key).tradeable }
        write(player, kept.associate { it.key to it.value })
        return loot.map { Item(it.key, it.value) }
    }

    fun destroyed(player: Player) = player.attr.remove(CONTENTS)
}
