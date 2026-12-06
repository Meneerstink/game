package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.CONSECUTIVE_SLAYER_TASKS
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import kotlin.math.abs
import kotlin.math.max

/**
 * RUNELITE-PLUGINS-12/30 (nachtrun 06-12): the server half of RuneLite's Slayer plugin. RuneLite reads the task from varps and
 * chat lines and guesses its monsters from names (Task enum); here the server sends what it knows exactly:
 * - `slay|<left>|<start>|<points>|<streak>|<name>` on every change (`slay|0|0|0|0|` = no task) - TaskCounter + its tooltip;
 * - `slayt|<index>,<index>...` = the npcs in view that count for the task (SlayerTaskTable.matches, the same check a kill uses) -
 *   the client highlights exactly those (hull / tile / outline, "Target color").
 */
object SlayerHud {
    /** The start amount of the current task (RuneLite initialAmount, "Start:"), kept with the account. */
    val START = AttributeKey<Int>(persistenceKey = "slayer_task_start")

    private class State {
        var task = ""
        var targets = ""
        var cycle = -10
    }

    private val STATE = AttributeKey<State>()

    /** The client's view: npcs within 15 tiles (Player.NORMAL_VIEW_DISTANCE). */
    private const val VIEW = 15

    fun reset(player: Player) {
        player.attr[STATE] = State()
    }

    fun taskName(player: Player): String = player.getSlayerAssignment()?.identifier ?: ""

    fun payload(player: Player): String {
        val left = player.attr[SLAYER_AMOUNT] ?: 0
        val name = taskName(player)
        if (left <= 0 || name.isEmpty()) {
            player.attr.remove(START)
            return "slay|0|0|0|0|"
        }
        val start = max(left, player.attr[START] ?: 0)
        player.attr[START] = start
        val streak = if (player.attr[Krystilia.TASK] == true) player.attr[Krystilia.STREAK] ?: 0 else player.attr[CONSECUTIVE_SLAYER_TASKS] ?: 0
        return "slay|$left|$start|${player.getSlayerPointsCount()}|$streak|${name.replace("|", "")}"
    }

    /**
     * RUNELITE-PLUGINS-12/54: RuneLite SlayerPlugin '!task' (TASK_COMMAND_STRING, SlayerConfig taskCommand). RuneLite submits the
     * sender's task to its chat service and every client with the plugin replaces the line with "Slayer Task: <task>: <killed>/<start>
     * killed" (taskLookup). Here the server knows the task, so the line itself carries the answer for everyone in range. No task, the
     * plugin or the command off: null = the line stays "!task" (the donor leaves it too when there is no task).
     */
    fun taskCommand(player: Player, text: String): String? {
        if (!text.trim().equals("!task", ignoreCase = true)) return null
        if (!ClientHudConfig.bool(player, "slayer.enabled") || !ClientHudConfig.bool(player, "slayer.taskCommand")) return null
        val left = player.attr[SLAYER_AMOUNT] ?: 0
        val name = taskName(player)
        if (left <= 0 || name.isEmpty()) return null
        return taskAnswer(name, left, max(left, player.attr[START] ?: 0))
    }

    /** The donor's taskLookup text (without a location: tasks here have none). */
    fun taskAnswer(name: String, left: Int, start: Int): String {
        val killed = start - left
        return "Slayer Task: $name: " + if (killed < 0) "$left left" else "$killed/$start killed"
    }

    /** The local indices of the npcs near [player] that count for his task, sorted. */
    fun targets(player: Player): List<Int> {
        if ((player.attr[SLAYER_AMOUNT] ?: 0) <= 0) return emptyList()
        val world = player.world
        val result = sortedSetOf<Int>()
        for (cx in -2..2) {
            for (cz in -2..2) {
                val chunk = world.chunks.get(player.tile.transform(cx * 8, cz * 8), createIfNeeded = false) ?: continue
                for (npc in chunk.getEntities<Npc>(EntityType.NPC)) {
                    if (npc.tile.height != player.tile.height || abs(npc.tile.x - player.tile.x) > VIEW || abs(npc.tile.z - player.tile.z) > VIEW) continue
                    if (SlayerTaskTable.matches(player, npc)) result += npc.index
                }
            }
        }
        return result.toList()
    }

    /** ClientHudSync.tick: the task on change; the targets every 2 ticks, on change. */
    fun tick(player: Player) {
        val state = player.attr[STATE] ?: State().also { player.attr[STATE] = it }
        val task = payload(player)
        if (task != state.task) {
            ClientHud.send(player, task)
            state.task = task
        }
        val now = player.world.currentCycle
        if (now - state.cycle < 2) return
        state.cycle = now
        val targets = "slayt|" + targets(player).joinToString(",")
        if (targets != state.targets) {
            ClientHud.send(player, targets)
            state.targets = targets
        }
    }
}
