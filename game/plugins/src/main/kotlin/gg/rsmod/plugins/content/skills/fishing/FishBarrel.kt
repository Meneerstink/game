package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.message

/**
 * LIJST 24-12 point 4: the Fish barrel (OSRS Wiki "Fish barrel", read 25-12). Closed 26349 / open 26350, options Fill, Check, Open /
 * Close, Destroy. It holds 28 raw fish of any kind together; an open barrel takes the fish you catch while it has room. It is emptied
 * at a bank: use it on a bank booth and the fish go into the bank ("The barrel is full. It may be emptied at a bank.").
 * The contents are kept on the PLAYER (persistent attribute), like the herb sack ([gg.rsmod.plugins.content.mechanics.deadman.items.Sacks]).
 * SOURCE_GAP (ADAPTED): OSRS empties it through the bank window's own button; this bank window has no such button, so the booth
 * takes the barrel ("for Ultimate Ironmen, fish can be withdrawn by using the barrel on a bank stand"). Fill/Check texts are ours.
 */
object FishBarrel {
    const val CAPACITY = 28
    const val FULL = "The barrel is full. It may be emptied at a bank."

    val CONTENTS = AttributeKey<String>(persistenceKey = "p48_fish_barrel")

    /** Raw fish the barrel takes: every catch of the Fishing skill that is a raw fish (no junk of the big net, no stackable karambwanji). */
    val FISH: Set<Int> by lazy {
        val junk = setOf(Fish.CASKET, Fish.OYSTER, Fish.SEAWEED, Fish.LEATHER_GLOVES, Fish.LEATHER_BOOTS, Fish.SWAMP_WEED, Fish.KARAMBWANJI, Fish.FROG_SPAWN)
        Fish.values().filter { it !in junk }.map { it.id }.toSet()
    }

    fun parse(text: String?): MutableMap<Int, Int> {
        val map = LinkedHashMap<Int, Int>()
        text?.split(',')?.forEach {
            val p = it.split(':')
            val id = p.getOrNull(0)?.toIntOrNull() ?: return@forEach
            val n = p.getOrNull(1)?.toIntOrNull() ?: return@forEach
            if (n > 0) map[id] = n
        }
        return map
    }

    fun format(map: Map<Int, Int>): String = map.filter { it.value > 0 }.entries.joinToString(",") { "${it.key}:${it.value}" }

    fun contents(player: Player): MutableMap<Int, Int> = parse(player.attr[CONTENTS])

    private fun write(player: Player, map: Map<Int, Int>) {
        val text = format(map)
        if (text.isEmpty()) player.attr.remove(CONTENTS) else player.attr[CONTENTS] = text
    }

    fun room(player: Player): Int = CAPACITY - contents(player).values.sum()

    fun hasOpen(player: Player): Boolean = player.inventory.contains(FishingItems.OPEN_FISH_BARREL)

    /** An open barrel with room: fishing goes on with a full inventory. */
    fun takesCatch(player: Player): Boolean = hasOpen(player) && room(player) > 0

    /** Puts up to [amount] of [fish] straight into the barrel (no inventory involved). Returns how many went in. */
    fun store(player: Player, fish: Int, amount: Int): Int {
        if (fish !in FISH) return 0
        val map = contents(player)
        val n = minOf(amount, CAPACITY - map.values.sum())
        if (n <= 0) return 0
        map[fish] = (map[fish] ?: 0) + n
        write(player, map)
        return n
    }

    /** After a catch: an open barrel takes up to [amount] of the caught [fish] out of the inventory. */
    fun absorb(player: Player, fish: Int, amount: Int) {
        if (!hasOpen(player) || fish !in FISH) return
        val n = minOf(amount, room(player), player.inventory.getItemCount(fish))
        if (n <= 0 || !player.inventory.remove(fish, n, assureFullRemoval = true).hasSucceeded()) return
        store(player, fish, n)
        if (room(player) == 0) player.message(FULL)
    }

    fun fill(player: Player) {
        var moved = 0
        for (id in FISH) {
            val n = minOf(player.inventory.getItemCount(id), room(player))
            if (n <= 0 || !player.inventory.remove(id, n, assureFullRemoval = true).hasSucceeded()) continue
            moved += store(player, id, n)
        }
        player.message(
            when {
                moved > 0 -> "You put $moved raw fish in the barrel."
                room(player) == 0 -> FULL
                else -> "You have no raw fish the barrel can take."
            },
        )
    }

    fun check(player: Player) {
        val map = contents(player)
        if (map.isEmpty()) return player.message("The barrel is empty.")
        player.message("The barrel contains:")
        map.forEach { (id, n) -> player.message("${player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).name}: $n") }
    }

    fun toggle(player: Player, slot: Int) {
        val item = player.inventory[slot] ?: return
        val to =
            when (item.id) {
                FishingItems.FISH_BARREL -> FishingItems.OPEN_FISH_BARREL
                FishingItems.OPEN_FISH_BARREL -> FishingItems.FISH_BARREL
                else -> return
            }
        player.inventory[slot] = Item(to, item.amount).copyAttr(item)
        player.message(if (to == FishingItems.OPEN_FISH_BARREL) "You open the barrel. It will collect the fish you catch." else "You close the barrel.")
    }

    /** Barrel used on a bank booth: everything the bank can take goes into the bank. */
    fun emptyIntoBank(player: Player) {
        val map = contents(player)
        if (map.isEmpty()) return player.message("The barrel is empty.")
        var moved = 0
        for ((id, n) in map.toMap()) {
            val done = player.bank.add(id, n, assureFullInsertion = false).completed
            moved += done
            map[id] = n - done
        }
        write(player, map)
        player.message(if (moved > 0) "You empty the barrel into your bank." else "Your bank cannot take the fish.")
    }

    fun destroyed(player: Player) {
        player.attr.remove(CONTENTS)
    }
}
