package gg.rsmod.plugins.content.magic

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.getSpellbook
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.switchSpellbook
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

/**
 * Spellbook switching rules shared by the Ancient/Astral altars, the Ferox home altar menu and
 * the ::spellbook command. Level gates, animation and messages sourced from the 2009scape
 * MagicAltarListener (same-era content), including its `playAudio(player, Sounds.PRAYER_RECHARGE_2674)` before the
 * animation (A24: the first port dropped that line, so every altar switch was silent); Grand Exchange NPC unlock
 * flags are enforced here so altars, commands and other callers cannot bypass the NPC conversations.
 */
object Spellbooks {
    const val SWITCH_ANIM = 645
    const val SWITCH_SOUND = Sfx.LUNAR_CHANGE_SPELLBOOK

    /**
     * SPELER-20270102-25 (owner 2-1-2027 "switchen naar ancient magics de altar geen geluid"): the OSRS sound peaks at 9 of 127 (rendered from the
     * cache; the altar recharge 2674 at 121), so one copy cannot be heard. The client adds up what plays together: six copies peak at 54, as loud as
     * a teleport.
     */
    const val SWITCH_SOUND_COPIES = 6

    /** The sound of every change of spellbook or prayer book. */
    fun playSwitchSound(player: Player) = repeat(SWITCH_SOUND_COPIES) { player.playSound(SWITCH_SOUND) }

    fun requiredLevel(book: Spellbook): Int =
        when (book) {
            Spellbook.ANCIENT -> 50
            Spellbook.LUNAR -> 65
            else -> 1
        }

    fun activationMessage(book: Spellbook): String =
        when (book) {
            Spellbook.ANCIENT -> "You feel a strange wisdom fill your mind..."
            Spellbook.LUNAR -> "Lunar spells activated!"
            else -> "Modern spells activated!"
        }

    /**
     * Whether [player] may use [book] at all: Ancient Magicks after Desert Treasure, Lunar after Lunar Diplomacy (their
     * short quest or the Quest Tutor's choice). Every route into a book (altars, npcs, the Max cape, Spellbook Swap) asks here.
     */
    fun hasAccess(
        player: Player,
        book: Spellbook,
    ): Boolean =
        when (book) {
            Spellbook.ANCIENT -> player.attr[UnlockNpcRewards.ANCIENT_MAGIC_UNLOCKED] == true
            Spellbook.LUNAR -> player.attr[UnlockNpcRewards.LUNAR_MAGIC_UNLOCKED] == true
            else -> true
        }

    fun noAccessMessage(book: Spellbook): String =
        if (book == Spellbook.LUNAR) {
            "You need to complete Lunar Diplomacy to use the Lunar spellbook."
        } else {
            "You need to complete Desert Treasure to use Ancient Magicks."
        }

    /** Altar behaviour: a second use of the same altar returns the player to the standard book. */
    fun toggle(
        player: Player,
        book: Spellbook,
    ) {
        if (player.getSpellbook() == book) {
            select(player, Spellbook.STANDARD, ancientDrain = book == Spellbook.ANCIENT)
        } else {
            select(player, book)
        }
    }

    fun select(
        player: Player,
        book: Spellbook,
        ancientDrain: Boolean = false,
    ): Boolean {
        // Spellbook switching is an action. If it is performed while a Deadman portal,
        // transport, logout or teleport countdown is visible, the pending action must be
        // cancelled rather than allowed to complete after the switch.
        SevenSecondAction.cancel(player, "Your action was cancelled.")
        if (!hasAccess(player, book)) {
            player.message(noAccessMessage(book))
            return false
        }
        val level = requiredLevel(book)
        if (player.skills.getMaxLevel(Skills.MAGIC) < level) {
            player.message("You need a Magic level of at least $level in order to do this.")
            return false
        }
        // GELUID-SPELLBOOK-1812 (owner 18-12 'verkeerd geluid haal de juiste uit donors'): not the altar recharge 2674 any more but
        // the OSRS book-change sound LUNAR_CHANGE_SPELLBOOK 3613 (reference/runelite/gameval/SoundEffectID.java:3619), after the
        // gates, right before the pray animation.
        playSwitchSound(player)
        player.animate(SWITCH_ANIM)
        player.switchSpellbook(book)
        player.message(if (ancientDrain) "You feel a strange drain upon your memory..." else activationMessage(book))
        return true
    }
}
