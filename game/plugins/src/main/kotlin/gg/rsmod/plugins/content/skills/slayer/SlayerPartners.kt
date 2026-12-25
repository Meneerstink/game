package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.slayer.data.Assignment
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import java.util.UUID
import kotlin.math.ceil

/** Wiki Slayer oldid15414366, Slayer Partners: reciprocal consent, individual tasks, 30 tiles, 20% minimum contribution. */
object SlayerPartners {
    val PARTNER = AttributeKey<String>(persistenceKey = "slayer_partner")
    private val TASK = AttributeKey<String>(persistenceKey = "slayer_partner_task")
    private val INITIAL = AttributeKey<Int>(persistenceKey = "slayer_partner_initial")
    private val OWN = AttributeKey<Int>(persistenceKey = "slayer_partner_own_kills")

    fun companion(player: Player): Player? {
        val name = player.attr[PARTNER] ?: return null
        return player.world.players.firstOrNull { it.isOnline && it.username.equals(name, true) && it.attr[PARTNER].equals(player.username, true) }
    }
    fun link(player: Player, other: Player): Boolean {
        if (!player.isOnline || !other.isOnline) return false
        if (player === other || player.world !== other.world || player.username.equals(other.username, true)) return false
        if (player.attr.has(SLAYER_ASSIGNMENT) || other.attr.has(SLAYER_ASSIGNMENT) || player.attr.has(PARTNER) || other.attr.has(PARTNER)) return false
        player.attr[PARTNER] = other.username
        other.attr[PARTNER] = player.username
        return true
    }
    fun dismiss(player: Player) {
        companion(player)?.attr?.remove(PARTNER)
        player.attr.remove(PARTNER)
    }

    suspend fun prepare(q: QueueTask): Boolean {
        val player = q.player
        if (!player.attr.has(PARTNER) || companion(player) != null) return true
        if (q.options("End the partnership and get a task.", "Cancel.", title = "Your Slayer partner is offline or on another world.") != 1) return false
        dismiss(player)
        return true
    }

    fun filter(player: Player, assignments: List<Assignment>): List<Assignment> {
        if (!player.attr.has(PARTNER)) return assignments
        val other = companion(player) ?: return emptyList()
        if (other.attr.has(SLAYER_ASSIGNMENT)) return emptyList()
        // Boss quantity/alternative dialogues are separate offers, not ordinary partner assignments.
        val shared = assignments.filter { it.assignment != gg.rsmod.game.model.combat.SlayerAssignment.BOSS && SlayerTaskTable.physicalRequirements(other, it) }
        return shared.takeIf { it.size >= 15 }.orEmpty()
    }

    fun canAssign(player: Player, task: Assignment): Boolean {
        if (!player.attr.has(PARTNER)) return true
        val other = companion(player) ?: return false
        return !other.attr.has(SLAYER_ASSIGNMENT) && SlayerTaskTable.physicalRequirements(other, task)
    }

    /** Called on the game thread after all checks and before any dialog/notification. */
    fun copyAssignment(player: Player) {
        clearTask(player)
        val other = companion(player) ?: return
        val name = player.attr[SLAYER_ASSIGNMENT] ?: return
        val amount = player.attr[SLAYER_AMOUNT] ?: return
        val master = player.attr[SLAYER_MASTER] ?: return
        check(!other.attr.has(SLAYER_ASSIGNMENT))
        other.attr[SLAYER_ASSIGNMENT] = name
        other.attr[SLAYER_AMOUNT] = amount
        other.attr[SLAYER_MASTER] = master
        other.attr[SLAYER_PREVIOUS_TASK] = name
        other.attr[STARTED_SLAYER] = true
        if (player.attr[Krystilia.TASK] == true) other.attr[Krystilia.TASK] = true else other.attr.remove(Krystilia.TASK)
        player.attr[Konar.AREA]?.let { other.attr[Konar.AREA] = it } ?: other.attr.remove(Konar.AREA)
        val token = UUID.randomUUID().toString()
        listOf(player, other).forEach { p -> p.attr[TASK] = token; p.attr[INITIAL] = amount; p.attr[OWN] = 0 }
        other.message("You and ${player.username} have been assigned $amount ${name.lowercase()}.")
    }

    fun recipient(player: Player, npc: Npc): Player? {
        val token = player.attr[TASK] ?: return null
        val other = companion(player)
        if (other == null || other.attr[TASK] != token || other.attr[SLAYER_ASSIGNMENT] != player.attr[SLAYER_ASSIGNMENT] ||
            !SlayerTaskTable.matches(player, npc) || !SlayerTaskTable.matches(other, npc)) return null
        if (player.tile.height != other.tile.height || !player.tile.isWithinRadius(other.tile, 30)) {
            player.filterableMessage("Your Slayer partner is too far away to share this kill.")
            return null
        }
        return other
    }

    fun recordOwn(player: Player) {
        if (player.attr.has(TASK)) player.attr[OWN] = ((player.attr[OWN] ?: 0).toLong() + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    data class Reward(val advancesStreak: Boolean, val points: Int)
    fun reward(player: Player, base: Int, milestonePoints: Int): Reward {
        if (!player.attr.has(TASK)) return Reward(true, milestonePoints)
        val initial = player.attr[INITIAL] ?: 0
        val own = player.attr[OWN] ?: 0
        if (initial <= 0 || own.toLong() * 5 < initial) return Reward(false, 0)
        if (milestonePoints == 0) return Reward(true, 0)
        val ordinary = ceil(base * own.coerceAtMost(initial).toDouble() / initial).toInt()
        return Reward(true, ordinary + (milestonePoints - base).coerceAtLeast(0))
    }
    fun clearTask(player: Player) { player.attr.remove(TASK, INITIAL, OWN) }

    fun menu(player: Player) {
        player.queue {
            val partner = player.attr[PARTNER]
            if (partner != null) {
                if (options("Dismiss partner", "Cancel", title = "Slayer partner: $partner") == 1) dismiss(player)
                return@queue
            }
            if (player.attr.has(SLAYER_ASSIGNMENT)) { player.message("Finish your current task before inviting a Slayer partner."); return@queue }
            val name = inputString("Invite which player as your Slayer partner?")
            val other = player.world.players.firstOrNull { it.username.equals(name, true) }
            if (other == null || other === player || other.attr.has(PARTNER) || other.attr.has(SLAYER_ASSIGNMENT)) {
                player.message("That player is unavailable for a Slayer partnership.")
                return@queue
            }
            other.queue {
                if (options("Accept", "Decline", title = "Slayer partner invitation from ${player.username}") == 1 && link(player, other)) {
                    player.message("Your Slayer partner is ${other.username}.")
                    other.message("Your Slayer partner is ${player.username}.")
                }
            }
        }
    }
}
