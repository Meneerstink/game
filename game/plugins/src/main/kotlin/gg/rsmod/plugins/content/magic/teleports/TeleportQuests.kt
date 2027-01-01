package gg.rsmod.plugins.content.magic.teleports

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.content.magic.Spellbooks
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.quests.foundation.QuestBrackets

/**
 * The quest a teleport spell asks, for every way to the same place: the spell, the house portals and nexus, and the tablet. OSRS Wiki
 * "Portal nexus": "Directing a portal requires the same Magic level and quest requirements (if any) as casting the teleport spell."
 */
object TeleportQuests {
    /** ONTBREKEND 21: King Awowogei is part 7 of Recipe for Disaster in the brackets. */
    const val AWOWOGEI_PART = 7

    /** Null when [player] may use [spell]'s destination, else the line he reads. */
    fun refusal(
        player: Player,
        spell: TeleportSpell,
    ): String? =
        when {
            // OSRS Wiki "Ape Atoll Teleport (standard)": the Awowogei section of Recipe for Disaster (QuestBrackets.rfdSubquests counts
            // bracket-given and played parts). Accounts outside the brackets keep the Monkey Madness gate.
            spell == TeleportSpell.APE_ATOLL && QuestBrackets.applies(player) ->
                "You need to free King Awowogei in Recipe for Disaster to use this teleport.".takeIf { QuestBrackets.rfdSubquests(player) < AWOWOGEI_PART }
            spell == TeleportSpell.APE_ATOLL ->
                "You need to complete Monkey Madness to use this teleport.".takeIf { !QuestStatus.isCompleted(player, "Monkey Madness") }
            // PROJECT48 ONTGR (Plague City): OSRS Wiki "Ardougne Teleport".
            spell == TeleportSpell.ARDOUGNE ->
                "You need to complete Plague City to use this teleport.".takeIf { !QuestStatus.isCompleted(player, "Plague City") }
            spell.type == TeleportType.ANCIENT ->
                "You need to complete Desert Treasure to use this teleport.".takeIf { !Spellbooks.hasAccess(player, Spellbook.ANCIENT) }
            spell.type == TeleportType.LUNAR ->
                "You need to complete Lunar Diplomacy to use this teleport.".takeIf { !Spellbooks.hasAccess(player, Spellbook.LUNAR) }
            else -> null
        }
}
