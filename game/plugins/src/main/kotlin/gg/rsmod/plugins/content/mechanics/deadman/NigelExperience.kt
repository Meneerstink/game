package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.skill.ExperienceLocks
import gg.rsmod.plugins.api.cfg.FIRST_OPTION
import gg.rsmod.plugins.api.cfg.SECOND_OPTION
import gg.rsmod.plugins.api.ext.*

/** XP branch only. Claude's Nigel Talk-to menu calls adjust(task, importedNpcId). No guessed NPC id. */
object NigelExperience {
    /**
     * NIGEL-XP-GELUID (owner 05-12): the confirm plays the OSRS Deadman pause / resume sound. RuneLite SoundEffectID DEADMAN_PAUSE 4024 /
     * DEADMAN_RESUME 4023, imported from OSRS cache 2686 by OsrsFxImportTool dmm-nigel-xp-synth (tx-20261205-210244) as 11122 / 11121.
     */
    const val PAUSE_SOUND = 11122
    const val RESUME_SOUND = 11121

    fun confirmSound(nowDisabled: Boolean): Int = if (nowDisabled) PAUSE_SOUND else RESUME_SOUND

    /** OSRS Transcript:Nigel rev 15394041, 2026-11-04; changes only after Yes. */
    suspend fun adjust(task: QueueTask, npc: Int) = with(task) {
        val combat = when (options(
            "Combat experience.", "Hitpoints experience.",
            title = "Would you like to adjust earning combat experience or hitpoints experience?",
        )) {
            FIRST_OPTION -> true
            SECOND_OPTION -> false
            else -> return@with
        }
        val disabled = if (combat) ExperienceLocks.combatDisabled(player) else ExperienceLocks.hitpointsDisabled(player)
        val name = if (combat) "combat" else "hitpoints"
        chatNpc(
            if (disabled) "I've already stopped you from gaining $name experience, do you want to gain it again?"
            else "Yes, I can help with that.",
            npc = npc,
        )
        if (options("Yes.", "No.", title = "${if (disabled) "Enable" else "Disable"} $name experience gains?") != FIRST_OPTION) return@with
        if (combat) ExperienceLocks.setCombatDisabled(player, !disabled)
        else ExperienceLocks.setHitpointsDisabled(player, !disabled)
        player.persistNow()
        player.playSound(confirmSound(nowDisabled = !disabled))
        chatNpc(
            if (disabled) "You will now gain $name experience again. Talk to me again if you change your mind."
            else "You will no longer gain $name experience. Talk to me again if you change your mind.",
            npc = npc,
        )
    }
}
