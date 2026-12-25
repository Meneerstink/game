package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable

/** Functional rewards only. Prices/toggle semantics: Wiki Slayer Rewards oldid15413291. */
object SlayerRewards {
    data class Unlock(val name: String, val cost: Int, val key: AttributeKey<Boolean>, val canDisable: Boolean = false, val freeToggle: Boolean = false)
    val unlocks = listOf(
        Unlock("Gargoyle Smasher", 120, SlayerTaskTable.unlockKey("Gargoyle Smasher")),
        Unlock("Slug Salter", 10, SlayerTaskTable.unlockKey("Slug Salter")),
        Unlock("Reptile Freezer", 10, SlayerTaskTable.unlockKey("Reptile Freezer")),
        Unlock("'Shroom Sprayer", 110, SlayerTaskTable.unlockKey("'Shroom Sprayer")),
        Unlock("Malevolent Masquerade", 400, SLAYER_HELM_CREATION),
        Unlock("Ring Bling", 150, CRAFT_ROS),
        Unlock("Broader Fletching", 300, BROAD_FLETCHING),
        Unlock("Watch the Birdie", 80, Krystilia.AVIANSIES, true),
        Unlock("Like a Boss", 200, Krystilia.BOSSES, true),
        // OSRS-ONTBREKEND-2012/13: superior Slayer monsters (OSRS dbtable 117 id 35: 50 points, cannot be switched off).
        Unlock(SlayerSuperiors.UNLOCK_NAME, 50, SlayerTaskTable.unlockKey(SlayerSuperiors.UNLOCK_NAME)),
        Unlock("Seeing Red", 50, SlayerTaskTable.unlockKey("Seeing Red"), true),
        Unlock("Basilocked", 80, SlayerTaskTable.unlockKey("Basilocked"), true),
        Unlock("Hot Stuff", 100, SlayerTaskTable.unlockKey("Hot Stuff"), true),
        // LIJST 24-12 point 7: the Lizardmen task asked for this unlock but it was not for sale (OSRS: 75 points, can be disabled).
        Unlock("Reptile Got Ripped", 75, SlayerTaskTable.unlockKey("Reptile Got Ripped"), true),
        Unlock("Actual Vampyre Slayer", 80, SlayerTaskTable.unlockKey("Actual Vampyre Slayer"), true),
        // AUDIT-SLAYER-AFMAKEN (25-12): the warped creatures of the Poison Waste Dungeon (OSRS dbrow 6447, 60 points).
        Unlock("Warped Reality", 60, SlayerTaskTable.unlockKey("Warped Reality"), true),
        Unlock("I Wildy More Slayer", 0, Krystilia.MORE_SLAYER, true),
        Unlock("Task Storage", 500, SlayerTaskTable.unlockKey("Task Storage")),
    )

    data class Extension(val assignment: SlayerAssignment, val name: String, val cost: Int, val freeToggle: Boolean)
    val extensions: List<Extension> by lazy {
        checkNotNull(javaClass.getResourceAsStream("/slayer99/extends.tsv")).bufferedReader().useLines { lines ->
            lines.drop(1).filter { it.isNotBlank() }.map { line -> line.split('\t').let {
                Extension(SlayerAssignment.valueOf(it[0]), it[1], it[2].toInt(), it[3].toBoolean())
            } }.toList()
        }
    }

    private fun paidKey(name: String) = AttributeKey<Boolean>(persistenceKey = "slayer_reward_owned_" + name.lowercase().replace(' ', '_'))
    fun enabled(player: Player, unlock: Unlock): Boolean = player.attr[unlock.key] == true

    /** Rechecked at confirmation, so stale/double confirmations neither charge twice nor unlock for free. */
    fun unlock(player: Player, reward: Unlock): Boolean {
        if (reward !in unlocks || enabled(player, reward)) return false
        if (reward.key == Krystilia.AVIANSIES && maxOf(player.skills.getMaxLevel(Skills.STRENGTH), player.skills.getMaxLevel(Skills.AGILITY)) < 60) return false
        if (!(reward.freeToggle && player.attr[paidKey(reward.name)] == true) && !player.subtractSlayerPoints(reward.cost)) return false
        player.attr[reward.key] = true
        player.attr[paidKey(reward.name)] = true
        return true
    }

    fun disable(player: Player, reward: Unlock): Boolean {
        if (reward !in unlocks || !reward.canDisable || !enabled(player, reward)) return false
        player.attr[paidKey(reward.name)] = true
        player.attr.remove(reward.key)
        return true
    }

    fun extended(player: Player, reward: Extension): Boolean = reward.assignment.identifier in player.attr[Krystilia.EXTENDED].orEmpty()

    fun extend(player: Player, reward: Extension): Boolean {
        if (reward !in extensions || extended(player, reward)) return false
        if (!(reward.freeToggle && player.attr[paidKey(reward.name)] == true) && !player.subtractSlayerPoints(reward.cost)) return false
        player.attr[Krystilia.EXTENDED] = (player.attr[Krystilia.EXTENDED].orEmpty() + reward.assignment.identifier).toMutableList()
        player.attr[paidKey(reward.name)] = true
        return true
    }

    fun disableExtension(player: Player, reward: Extension): Boolean {
        if (reward !in extensions || !extended(player, reward)) return false
        player.attr[paidKey(reward.name)] = true
        player.attr[Krystilia.EXTENDED] = player.attr[Krystilia.EXTENDED].orEmpty().filterNot { it == reward.assignment.identifier }.toMutableList()
        return true
    }

    fun remainingCost(player: Player): Int {
        val remaining = extensions.filterNot { extended(player, it) }
        val cost = remaining.sumOf { if (it.freeToggle && player.attr[paidKey(it.name)] == true) 0 else it.cost }
        return if (remaining.size > 1) cost * 95 / 100 else cost
    }

    fun extendAll(player: Player): Boolean {
        val remaining = extensions.filterNot { extended(player, it) }
        if (remaining.isEmpty() || !player.subtractSlayerPoints(remainingCost(player))) return false
        player.attr[Krystilia.EXTENDED] = (player.attr[Krystilia.EXTENDED].orEmpty() + remaining.map { it.assignment.identifier }).distinct().toMutableList()
        remaining.forEach { player.attr[paidKey(it.name)] = true }
        return true
    }
}
