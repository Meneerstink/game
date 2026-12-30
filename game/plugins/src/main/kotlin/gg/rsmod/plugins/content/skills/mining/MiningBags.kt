package gg.rsmod.plugins.content.skills.mining

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.skills.SkillcapePerks
import gg.rsmod.plugins.content.skills.Skillcapes

/**
 * AUDIT-KLEIN-2312: Coal bag and Gem bag (OSRS Wiki, read 25-12; item batch 'mining-bags'). Options Fill, Open / Close, Check, Empty, Destroy.
 * - Coal bag: 27 coal, 36 with a worn Smithing cape. Open: coal from rocks goes straight in. Smelting and Superheat use the coal of the
 *   inventory first, then that of the bag ([coalAvailable] / [takeCoal]), open or closed.
 * - Gem bag: 60 of each uncut sapphire, emerald, ruby, diamond and dragonstone. Open: gems from pick-ups, drops, Mining and Thieving go in.
 * The contents live on the PLAYER, like the herb sack: they survive death, and Destroy only works on an empty coal bag (wiki).
 * SOURCE_GAP (ADAPTED): OSRS sells them for 100 golden nuggets in the Motherlode Mine, which this world does not have: Nigel's shop.
 */
object MiningBags {
    const val COAL_BAG = 26384 // OSRS 12019
    const val COAL_BAG_OPEN = 26385 // 24480
    const val GEM_BAG = 26386 // 12020
    const val GEM_BAG_OPEN = 26387 // 24481

    const val COAL_LIMIT = 27
    const val COAL_LIMIT_CAPE = 36
    const val GEM_LIMIT = 60

    val GEMS = listOf(Items.UNCUT_SAPPHIRE, Items.UNCUT_EMERALD, Items.UNCUT_RUBY, Items.UNCUT_DIAMOND, Items.UNCUT_DRAGONSTONE)

    val COAL = AttributeKey<Int>(persistenceKey = "osrs_coal_bag")
    val GEM_CONTENTS = AttributeKey<String>(persistenceKey = "osrs_gem_bag")

    // ---------------------------------------------------------------- coal bag

    private fun hasCoalBag(player: Player) = player.inventory.contains(COAL_BAG) || player.inventory.contains(COAL_BAG_OPEN)

    fun coal(player: Player): Int = player.attr[COAL] ?: 0

    private fun setCoal(player: Player, amount: Int) {
        if (amount <= 0) player.attr.remove(COAL) else player.attr[COAL] = amount
    }

    fun coalLimit(player: Player): Int = if (SkillcapePerks.worn(player, Skillcapes.SMITHING)) COAL_LIMIT_CAPE else COAL_LIMIT

    private fun coalRoom(player: Player): Int = (coalLimit(player) - coal(player)).coerceAtLeast(0)

    /** An open coal bag with room: coal mining goes on with a full inventory. */
    fun takesMined(player: Player, ore: Int): Boolean = ore == Items.COAL && player.inventory.contains(COAL_BAG_OPEN) && coalRoom(player) > 0

    /** Coal the player can smelt with: the inventory and a carried bag. */
    fun coalAvailable(player: Player): Int = player.inventory.getItemCount(Items.COAL) + if (hasCoalBag(player)) coal(player) else 0

    /** Takes [amount] coal, the inventory first; false (nothing taken) when there is not enough. */
    fun takeCoal(player: Player, amount: Int): Boolean {
        if (coalAvailable(player) < amount) return false
        val carried = minOf(amount, player.inventory.getItemCount(Items.COAL))
        if (carried > 0 && !player.inventory.remove(Items.COAL, carried, assureFullRemoval = true).hasSucceeded()) return false
        if (amount > carried) setCoal(player, coal(player) - (amount - carried))
        return true
    }

    fun fillCoal(player: Player) {
        val n = minOf(coalRoom(player), player.inventory.getItemCount(Items.COAL))
        if (coalRoom(player) == 0) return player.message("The coal bag is full.")
        if (n <= 0 || !player.inventory.remove(Items.COAL, n, assureFullRemoval = true).hasSucceeded()) return player.message("You have no coal to add to the bag.")
        setCoal(player, coal(player) + n)
        checkCoal(player)
    }

    fun emptyCoal(player: Player) {
        if (coal(player) == 0) return player.message("The coal bag is empty.")
        val taken = player.inventory.add(Items.COAL, minOf(coal(player), player.inventory.freeSlotCount), assureFullInsertion = false).completed
        setCoal(player, coal(player) - taken)
        if (taken == 0) player.message("You have no room in your inventory.") else checkCoal(player)
    }

    fun checkCoal(player: Player) {
        when (val n = coal(player)) {
            0 -> player.message("The coal bag is empty.")
            1 -> player.message("The coal bag contains one piece of coal.")
            else -> player.message("The coal bag contains $n pieces of coal.")
        }
    }

    // ---------------------------------------------------------------- gem bag

    fun gems(player: Player): Map<Int, Int> {
        val map = LinkedHashMap<Int, Int>()
        player.attr[GEM_CONTENTS]?.split(',')?.forEach {
            val p = it.split(':')
            map[p.getOrNull(0)?.toIntOrNull() ?: return@forEach] = p.getOrNull(1)?.toIntOrNull() ?: return@forEach
        }
        return map
    }

    private fun setGems(player: Player, map: Map<Int, Int>) {
        val text = map.filter { it.value > 0 }.entries.joinToString(",") { "${it.key}:${it.value}" }
        if (text.isEmpty()) player.attr.remove(GEM_CONTENTS) else player.attr[GEM_CONTENTS] = text
    }

    private fun putGems(player: Player, gem: Int, amount: Int): Int {
        val map = gems(player).toMutableMap()
        val n = minOf(amount, GEM_LIMIT - (map[gem] ?: 0))
        if (gem !in GEMS || n <= 0) return 0
        map[gem] = (map[gem] ?: 0) + n
        setGems(player, map)
        return n
    }

    fun fillGems(player: Player) {
        var moved = 0
        for (gem in GEMS) {
            val n = minOf(player.inventory.getItemCount(gem), GEM_LIMIT - (gems(player)[gem] ?: 0))
            if (n > 0 && player.inventory.remove(gem, n, assureFullRemoval = true).hasSucceeded()) moved += putGems(player, gem, n)
        }
        player.message(if (moved == 1) "You add the gem to your bag." else if (moved > 1) "You add the gems to your bag." else "You have no gems the bag can take.")
    }

    fun emptyGems(player: Player) {
        val map = gems(player).toMutableMap()
        if (map.isEmpty()) return player.message("The gem bag is empty.")
        var moved = 0
        for (gem in GEMS) {
            val n = minOf(map[gem] ?: 0, player.inventory.freeSlotCount)
            if (n <= 0) continue
            val taken = player.inventory.add(gem, n, assureFullInsertion = false).completed
            map[gem] = (map[gem] ?: 0) - taken
            moved += taken
        }
        setGems(player, map)
        player.message(if (moved > 0) "You take $moved gems out of your gem bag." else "You have no room in your inventory.")
    }

    fun checkGems(player: Player) {
        val map = gems(player)
        val names = listOf("Sapphires", "Emeralds", "Rubies", "Diamonds", "Dragonstones")
        player.message(GEMS.mapIndexed { i, gem -> "${names[i]}: ${map[gem] ?: 0}" }.joinToString(" / "))
    }

    // ---------------------------------------------------------------- both

    /** Up to [amount] of a dropped, stolen or mined gem into an open gem bag; returns how many went in. */
    fun storeGem(player: Player, item: Int, amount: Int): Int {
        if (amount <= 0 || item !in GEMS || !player.inventory.contains(GEM_BAG_OPEN)) return 0
        val n = putGems(player, item, amount)
        if (n > 0) player.filterableMessage("You put it straight into your open gem bag.")
        return n
    }

    /** What an open bag takes of something the player mined. */
    fun storeMined(player: Player, item: Int, amount: Int): Int {
        if (!takesMined(player, item)) return storeGem(player, item, amount)
        val n = minOf(amount, coalRoom(player))
        setCoal(player, coal(player) + n)
        return n
    }

    fun toggle(player: Player, slot: Int) {
        val item = player.inventory[slot] ?: return
        val to =
            when (item.id) {
                COAL_BAG -> COAL_BAG_OPEN
                COAL_BAG_OPEN -> COAL_BAG
                GEM_BAG -> GEM_BAG_OPEN
                GEM_BAG_OPEN -> GEM_BAG
                else -> return
            }
        player.inventory[slot] = Item(to, item.amount).copyAttr(item)
        val what = if (to == COAL_BAG || to == COAL_BAG_OPEN) "coal bag" else "gem bag"
        player.message(if (to == COAL_BAG_OPEN || to == GEM_BAG_OPEN) "You open your $what." else "You close your $what.")
    }

    /** Destroy: a coal bag must be empty first (wiki); the gems of a destroyed gem bag are gone. */
    fun canDestroy(player: Player, id: Int): Boolean = (id != COAL_BAG && id != COAL_BAG_OPEN) || coal(player) == 0

    fun destroyed(player: Player, id: Int) {
        if (id == COAL_BAG || id == COAL_BAG_OPEN) player.attr.remove(COAL) else player.attr.remove(GEM_CONTENTS)
    }
}
