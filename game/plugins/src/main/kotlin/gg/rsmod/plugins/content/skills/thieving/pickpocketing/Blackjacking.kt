package gg.rsmod.plugins.content.skills.thieving.pickpocketing

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.STUN_TIMER
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.removeCombatTarget

/**
 * AUDIT-2612: blackjacking in Pollnivneach (OSRS Wiki "Blackjack", "Menaphite Thug" and "Thieving training", 26-12-2026). The thugs and the
 * bandits stood there in the form without 'Knock-Out' (the thugs even without 'Pickpocket'), so "Knock out and pickpocket a Menaphite Thug"
 * (hard Desert diary) could not be done by anybody. Any blackjack does; 31% at Thieving 1 rising in a line to 94% at 99, whatever the victim;
 * an unconscious victim cannot stop two pickpockets; a victim that was hit in vain may fight back, another one who sees it does.
 * ADAPTED: The Feud cannot be played here and is not asked for.
 */
object Blackjacking {
    val WEAPONS =
        intArrayOf(
            Items.OAKBLACKJACK, Items.OAK_BLACKJACK_O, Items.OAK_BLACKJACK_D, Items.WILLOWBLACKJACK, Items.WILLOW_BLACKJACK_O,
            Items.WILLOW_BLACKJACK_D, Items.MAPLE_BLACKJACK, Items.MAPLE_BLACKJACK_O, Items.MAPLE_BLACKJACK_D,
        )

    /** The forms with 'Lure' and 'Knock-Out' that stand in Pollnivneach. */
    val VICTIMS =
        mapOf(
            Npcs.BANDIT_6388 to PickpocketTarget.BeardedPollnivnianBandit,
            Npcs.BANDIT_1881 to PickpocketTarget.PollnivnianBandit,
            Npcs.MENAPHITE_THUG_1905 to PickpocketTarget.MenaphiteThug,
            // SPELER-20270102 (owner 2-1-2027: "zijn er meer dingen die niet werken"): the villagers stood there in the form without it too.
            Npcs.VILLAGER_1890 to PickpocketTarget.PollnivnianVillager,
            Npcs.VILLAGER_1894 to PickpocketTarget.PollnivnianVillager,
            Npcs.VILLAGER_1898 to PickpocketTarget.PollnivnianVillager,
        )

    /** Long enough for two pickpockets of two ticks each. */
    const val UNCONSCIOUS_TICKS = 5
    private const val LURE_TICKS = 15
    private val UNCONSCIOUS_UNTIL = AttributeKey<Int>()

    fun unconscious(npc: Npc): Boolean = (npc.attr[UNCONSCIOUS_UNTIL] ?: 0) > npc.world.currentCycle

    /** The chance of a knock-out at this Thieving [level], 0.31 at level 1 to 0.94 at level 99. */
    fun chance(level: Int): Double = 0.31 + (0.94 - 0.31) * (level.coerceIn(1, 99) - 1) / 98.0

    fun refusal(player: Player, target: PickpocketTarget): String? =
        when {
            WEAPONS.none { player.hasEquipped(EquipmentType.WEAPON, it) } -> "You need to wield a blackjack to do that."
            player.skills.getCurrentLevel(Skills.THIEVING) < target.level -> "You need a Thieving level of ${target.level} to do that."
            else -> null
        }

    suspend fun knockOut(task: QueueTask, npc: Npc, target: PickpocketTarget) {
        val player = task.player
        if (Pickpocketing.blockedByGuards(player)) return
        refusal(player, target)?.let {
            player.message(it)
            return
        }
        if (npc.isDead() || unconscious(npc)) return
        val name = Pickpocketing.visibleName(player, npc).lowercase()
        player.animate(Anims.ATTACK_CRUSH)
        player.playSound(Sfx.BLACKJACK_CRUSH)
        task.wait(1)
        if (npc.isDead()) return
        if (player.world.randomDouble() >= chance(gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.THIEVING))) {
            player.filterableMessage("Your blow only glances off the $name's head.")
            npc.forceChat("I'll kill you for that!")
            npc.attack(player)
            return
        }
        player.filterableMessage("You smack the $name over the head and render them unconscious.")
        render(player, npc)
        witness(npc, player)?.let {
            it.forceChat("I'll kill you for that!")
            it.attack(player)
        }
    }

    /** Down on the floor: he stops fighting [player] and stays there until he comes round. */
    private fun render(player: Player, npc: Npc) {
        npc.removeCombatTarget()
        npc.interruptQueues()
        npc.resetFacePawn()
        npc.stopMovement()
        if (player.getCombatTarget() == npc) player.removeCombatTarget()
        npc.attr[UNCONSCIOUS_UNTIL] = npc.world.currentCycle + UNCONSCIOUS_TICKS
        npc.timers[STUN_TIMER] = UNCONSCIOUS_TICKS
        npc.animate(Anims.HUMANOID_838)
        npc.queue {
            wait(UNCONSCIOUS_TICKS)
            if (!npc.isDead()) npc.animate(Anims.RESET)
        }
    }

    /** Another conscious one of them who sees [player] do it ("'Lure' only needs to be used if the NPC can be seen by other NPCs"). */
    private fun witness(npc: Npc, player: Player): Npc? =
        player.world.npcs.entries
            .filterNotNull()
            .filter { it !== npc && it.id in VICTIMS && !it.isDead() && !it.invisible && !unconscious(it) && it.getCombatTarget() == null && it.sees(player, 8) }
            .minByOrNull { it.tile.getDistance(player.tile) }

    /** He walks after the player for a while, so he can be taken behind a door. */
    fun lure(player: Player, npc: Npc, target: PickpocketTarget) {
        refusal(player, target)?.let {
            player.message(it)
            return
        }
        if (npc.isDead() || unconscious(npc) || npc.getCombatTarget() != null) return
        player.forceChat("Psst. Come here, I want to show you something.")
        npc.interruptQueues()
        npc.queue {
            repeat(LURE_TICKS) {
                wait(1)
                if (npc.isDead() || unconscious(npc) || npc.getCombatTarget() != null || !player.isOnline || !npc.tile.isWithinRadius(player.tile, 12)) return@queue
                if (!npc.tile.isWithinRadius(player.tile, 1)) npc.walkTo(player.tile)
            }
        }
    }
}
