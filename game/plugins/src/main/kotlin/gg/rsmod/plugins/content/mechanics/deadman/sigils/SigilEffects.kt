package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message

object SigilEffects {
    fun activated(player: Player, sigil: Sigil) {
        when (sigil) {
            Sigil.BINDING -> player.message("The Sigil of Binding pulses with energy, ready to help you bind an opponent.")
            Sigil.THE_PORCUPINE -> player.message("Your Sigil of the Porcupine protrudes magical spikes, ready to retaliate against your foes.")
            Sigil.THE_SERPENT -> serpent(player)
            else -> player.message("${sigil.label} is not ready yet.")
        }
    }

    private fun serpent(player: Player) {
        val immunityTicks = SigilBalance.ticks(Sigil.THE_SERPENT.windowSeconds)
        gg.rsmod.plugins.content.mechanics.poison.Poison.cure(player)
        gg.rsmod.plugins.content.mechanics.poison.Venom.cure(player, immunityTicks = immunityTicks, announce = false)
        player.timers[gg.rsmod.game.model.timer.POISON_IMMUNITY] = immunityTicks
        player.timers[gg.rsmod.game.model.timer.VENOM_IMMUNITY] = immunityTicks
        // No OSRS source found (GPT-B 23-11 22:0x, list in SIGILS.txt); owner 23-11 22:2x: own line in the style of the real
        // Porcupine / Specialised Strikes lines.
        player.message("Your Sigil of the Serpent cleanses you of poison and venom, and will protect you from them for ${Sigil.THE_SERPENT.windowSeconds / 60} minutes.")
    }

    /** The kill awards XP but does not reduce the remaining Slayer task count. */
    fun slaughterKeepsCount(player: Player): Boolean =
        Sigils.effective(player, Sigil.SLAUGHTER) && player.world.randomDouble() < SigilBalance.SLAUGHTER_CHANCE
}
