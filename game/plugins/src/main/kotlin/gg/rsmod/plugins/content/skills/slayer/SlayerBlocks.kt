package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster

/** Wiki Slayer Rewards oldid15413291: master-specific lists since 27 August 2025. */
object SlayerBlocks {
    val REWARD_MASTER = AttributeKey<Int>()
    private val keys = mutableMapOf<String, AttributeKey<MutableList<String>>>()
    fun master(player: Player): Int = player.attr[REWARD_MASTER] ?: player.attr[SLAYER_MASTER] ?: SlayerMaster.TURAEL.id

    private fun group(id: Int): String = when (val master = SlayerMaster.getMaster(id)) {
        SlayerMaster.SPRIA -> "turael"
        SlayerMaster.LAPALOK -> "duradel"
        else -> master?.name?.lowercase() ?: "krystilia"
    }

    /** Old global blocks cost 100 each. Consume the legacy list before its one-time refund. */
    fun migrate(player: Player) {
        val legacy = player.attr[BLOCKED_TASKS] ?: return
        player.attr.remove(BLOCKED_TASKS)
        if (legacy.isNotEmpty()) player.addSlayerPoints(legacy.distinct().size.coerceAtMost(5) * 100)
    }

    fun tasks(player: Player, id: Int): MutableList<String> {
        migrate(player)
        val key = keys.getOrPut(group(id)) { AttributeKey(persistenceKey = "slayer_blocks_${group(id)}") }
        return player.attr[key] ?: mutableListOf<String>().also { player.attr[key] = it }
    }

    fun cost(id: Int): Int = when (SlayerMaster.getMaster(id)) {
        SlayerMaster.TURAEL, SlayerMaster.SPRIA -> 40
        SlayerMaster.MAZCHNA -> 50
        SlayerMaster.VANNAKA -> 60
        SlayerMaster.CHAELDAR -> 70
        else -> 100
    }

    fun slots(player: Player): Int = (QuestStatus.points(player) / 50).coerceIn(0, 7) +
        if (Diaries.hasClaimed(player, Diaries.Diary.LUMBRIDGE, Diaries.Tier.ELITE)) 1 else 0

    fun blockCurrent(player: Player, id: Int = master(player)): Boolean {
        val task = player.getSlayerAssignment() ?: return false
        val assignedBy = player.attr[SLAYER_MASTER] ?: return false
        if (group(id) != group(assignedBy) || SlayerBossTasks.current(player) != null) return false
        val blocked = tasks(player, id)
        if (task.identifier in blocked || blocked.size >= slots(player) || !player.subtractSlayerPoints(cost(id))) return false
        blocked.add(task.identifier)
        player.removeSlayerAssignment()
        return true
    }
}
