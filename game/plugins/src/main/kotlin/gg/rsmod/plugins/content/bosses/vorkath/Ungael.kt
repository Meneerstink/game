package gg.rsmod.plugins.content.bosses.vorkath

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

/** Torfinn's crossing between Rellekka and Ungael, the ice chunks around the crater and the items he keeps. Text: OSRS transcripts. */
object Ungael {
    const val NPC_TORFINN_RELLEKKA = 10405
    const val NPC_TORFINN_UNGAEL = 10406
    const val LOC_BOAT = 31989
    private val RELLEKKA = Tile(2640, 3696)
    private val UNGAEL = Tile(2277, 4035)
    private const val ANIM_CLIMB = 839

    fun mayTravel(player: Player) = player.attr[UnlockNpcRewards.DRAGON_SLAYER_II_UNLOCKED] == true

    // ------------------------------------------------------------------ Torfinn

    private suspend fun say(it: QueueTask, osrs: Int, line: String) = it.chatNpc(line, npc = BossIds.npc(osrs)!!)

    suspend fun talk(it: QueueTask, osrs: Int) {
        val player = it.player
        val home = osrs == NPC_TORFINN_RELLEKKA
        if (home && !mayTravel(player)) {
            say(it, osrs, "Good day to you, ${player.username}.")
            return
        }
        say(it, osrs, if (home) "Good day to you ${player.username}. Do you want to go to Ungael?" else "Well met ${player.username}. Do you want to return to Rellekka?")
        when (it.options("Yes please.", "Do you have any of my items?", "No thank you.")) {
            1 -> {
                it.chatPlayer("Yes please.")
                sail(player, toUngael = home)
            }
            2 -> {
                it.chatPlayer("Do you have any of my items?")
                collect(it, osrs, asked = true)
            }
            3 -> it.chatPlayer("No thank you.")
        }
    }

    fun sail(player: Player, toUngael: Boolean) {
        if (toUngael && !mayTravel(player)) {
            player.message("You need to complete Dragon Slayer II to fight Vorkath.")
            return
        }
        if (toUngael && !VorkathFight.ready()) {
            player.message("The boat is not going anywhere at the moment.")
            println("PROBLEM BOSS vorkath: the import is not complete, Torfinn stays in Rellekka")
            return
        }
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            player.teleport(Landing.resolve(player.world.collision, if (toUngael) UNGAEL else RELLEKKA), TeleportType.MODERN)
        }
    }

    suspend fun collect(it: QueueTask, osrs: Int, asked: Boolean = false) {
        val player = it.player
        val holder = VorkathFight.TORFINN
        if (!BossRetrieval.holds(player, holder)) {
            val rest = "If I did have any of your items, but you died before collecting them, they'll now be lost."
            say(it, osrs, if (asked) "I'm afraid not ${player.username}. $rest" else "I'm afraid I don't have anything for you ${player.username}. $rest")
            return
        }
        val fee = BossRetrieval.due(player, holder)
        if (fee > 0 && it.options("Yes.", "No.", title = "Pay ${"%,d".format(java.util.Locale.ENGLISH, fee)} coins to get your items back?") != 1) return
        when (BossRetrieval.retrieve(player, holder)) {
            BossRetrieval.Result.EMPTY -> Unit
            BossRetrieval.Result.NO_COINS -> player.message("You don't have enough coins with you or in your bank to pay the fee.")
            BossRetrieval.Result.NO_SPACE -> player.message("You don't have enough inventory space to collect your items.")
            BossRetrieval.Result.RETRIEVED ->
                if (BossRetrieval.holds(player, holder)) player.message("You don't have enough inventory space to collect the rest of your items.")
                else say(it, osrs, "I do have some of your items here ${player.username}. Try not to lose them next time.")
        }
    }

    // ------------------------------------------------------------------ the crater

    fun climb(player: Player) {
        val fight = VorkathFight.of(player)
        if (fight == null && !VorkathFight.ready()) {
            println("PROBLEM BOSS vorkath: the import is not complete, the crater stays closed")
            return
        }
        player.queue(TaskPriority.STRONG) {
            player.animate(ANIM_CLIMB)
            wait(2)
            if (fight != null) {
                BossFights.leave(player)
                return@queue
            }
            BossFights.start(player, VorkathFight.ARENA, VorkathFight.INSIDE_X, VorkathFight.INSIDE_Z, ::VorkathFight)?.lieDown()
                ?: player.message("You can't enter the crater right now. Please try again in a moment.")
        }
    }
}
