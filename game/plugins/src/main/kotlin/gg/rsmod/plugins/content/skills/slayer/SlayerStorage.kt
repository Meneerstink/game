package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Player

/** Wiki Slayer Rewards: one stored assignment; storing/swapping is free since May 2024. Fields survive death/relogin. */
object SlayerStorage {
    val NAME = AttributeKey<String>(persistenceKey = "slayer_stored_assignment")
    private val AMOUNT = AttributeKey<Int>(persistenceKey = "slayer_stored_amount")
    private val MASTER = AttributeKey<Int>(persistenceKey = "slayer_stored_master")
    private val WILDERNESS = AttributeKey<Boolean>(persistenceKey = "slayer_stored_wilderness")
    private val JAD = AttributeKey<Boolean>(persistenceKey = "slayer_stored_jad")

    /** The stored task's name and amount (Slayer Rewards Tasks tab), or null. */
    fun stored(player: Player): Pair<String, Int>? {
        val name = player.attr[NAME] ?: return null
        val amount = player.attr[AMOUNT] ?: return null
        return if (amount > 0) name to amount else null
    }

    fun unlocked(player: Player): Boolean =
        player.attr[gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.unlockKey("Task Storage")] == true

    fun store(player: Player): Boolean {
        if (player.attr[gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.unlockKey("Task Storage")] != true) return false
        val name = player.attr[SLAYER_ASSIGNMENT] ?: return false
        val amount = player.attr[SLAYER_AMOUNT] ?: return false
        val master = player.attr[SLAYER_MASTER] ?: return false
        if (amount <= 0 || player.attr.has(NAME)) return false
        player.attr[NAME] = name
        player.attr[AMOUNT] = amount
        player.attr[MASTER] = master
        player.attr[WILDERNESS] = player.attr[Krystilia.TASK] == true
        player.attr[JAD] = SlayerJad.active(player)
        player.attr.remove(SLAYER_ASSIGNMENT, SLAYER_AMOUNT, Krystilia.TASK, SlayerJad.ACTIVE)
        SlayerPartners.clearTask(player)
        return true
    }

    fun retrieve(player: Player): Boolean {
        val name = player.attr[NAME] ?: return false
        val amount = player.attr[AMOUNT] ?: return false
        val master = player.attr[MASTER] ?: return false
        if (amount <= 0) return false
        val wild = player.attr[WILDERNESS] == true
        val jad = player.attr[JAD] == true
        val current = player.attr[SLAYER_ASSIGNMENT]
        val currentAmount = player.attr[SLAYER_AMOUNT] ?: 0
        val currentMaster = player.attr[SLAYER_MASTER]
        val currentWild = player.attr[Krystilia.TASK] == true
        val currentJad = SlayerJad.active(player)
        if (current != null && (currentAmount <= 0 || currentMaster == null)) return false
        SlayerPartners.clearTask(player)
        player.attr[SLAYER_ASSIGNMENT] = name
        player.attr[SLAYER_AMOUNT] = amount
        player.attr[SLAYER_MASTER] = master
        if (wild) player.attr[Krystilia.TASK] = true else player.attr.remove(Krystilia.TASK)
        if (jad) player.attr[SlayerJad.ACTIVE] = true else player.attr.remove(SlayerJad.ACTIVE)
        if (current != null) {
            player.attr[NAME] = current
            player.attr[AMOUNT] = currentAmount
            player.attr[MASTER] = currentMaster!!
            player.attr[WILDERNESS] = currentWild
            player.attr[JAD] = currentJad
        } else player.attr.remove(NAME, AMOUNT, MASTER, WILDERNESS, JAD)
        return true
    }
}
