package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.FIRST_LOGIN_STAGE
import gg.rsmod.game.model.attr.FIRST_LOGIN_WELCOME
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules

/**
 * INTRO-NIEUW/07-08 (owner 06-12 04:0x: 'nieuwe spelers moeten in een soort van death room spawnen ze loggen in spreken ze met
 * death delegate npc die legt ze onze server regels kort uit en teleporteert ze naast nigel'). OSRS Wiki "Death's Delegate"
 * (3 November 2026, Hardcore Worlds): a mini-sized reaper who sends new players to Death; his OSRS lines (owner's paste,
 * register/bijlagen/INTRO-NIEUW-deaths-delegate-osrs-dialoog.txt) open with "Greetings, mortal." and recruit for Death's challenge.
 * Ours: a brand-new character is created in Death's Office (the death room, [START_TILE]) next to the Delegate, who speaks by himself,
 * tells the server rules and teleports the player next to Nigel ([NewPlayerConfig.firstLoginTile]). Existing players never see him
 * unless they walk into the office. The rule text is keuze agent, eigenaar nakijken.
 */
object DeathsDelegate {
    /** gg.rsmod.game.tools.importer.DeathsDelegateNpcTool.NPC_ID: Death's model at 80/128 of his size. */
    const val NPC = 15380

    /** Where a brand-new character is created: the office's own arrival tile in front of the portal. */
    val START_TILE: Tile = DeathsOfficeArea.ARRIVAL

    /** Two tiles east of the arrival tile, looking west at the player (Death's model looks west at the default orientation). */
    val NPC_TILE = Tile(DeathsOfficeArea.ARRIVAL.x + 2, DeathsOfficeArea.ARRIVAL.z, 0)
    val NPC_FACING = Direction.SOUTH

    /** Set at the first login, cleared when the Delegate (or the portal) has sent the player on: a relog in between starts him again. */
    val PENDING = AttributeKey<Boolean>(persistenceKey = "deaths_delegate_pending")

    fun pending(player: Player): Boolean =
        player.attr[PENDING] == true &&
            (player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_WELCOME || player.attr[NEW_ACCOUNT_ATTR] == true)

    /** The rules, one chatbox each (667 chatbox: short lines). */
    val RULES =
        listOf(
            "Welcome to Death's Office. My master watches over everyone who enters these Deadman lands.",
            "Out there almost anyone can attack you, almost anywhere. Cities and banks are safe zones, guarded by very strong guards.",
            "If you die, you lose the items you carry. Only one item can be kept: attune the Guardian Angel sigil to protect it.",
            "Your bank is never lost. Bank your valuables before you go somewhere dangerous.",
            "Death has rules too: no bots, macros or cheat clients, and no farming kills on your own accounts.",
            "Treat other players with respect. Those who break these rules will meet my master sooner than they think.",
        )

    const val FAREWELL = "Now go. Nigel waits for you in Lumbridge and can tell you much more. Death will be seeing you."

    suspend fun talk(task: QueueTask) = with(task) {
        if (!pending(player)) {
            chatNpc("Greetings, mortal.", npc = NPC)
            return@with
        }
        if (player.attr[CharacterCreatorRules.CREATOR_PENDING] == true) return@with
        chatNpc("Greetings, mortal.", npc = NPC)
        chatPlayer("Who are you? And where am I?")
        chatNpc("I am Death's Delegate. Death sent me to welcome every new soul.", npc = NPC)
        RULES.forEach { chatNpc(it, npc = NPC) }
        chatNpc(FAREWELL, npc = NPC)
        sendOn(player)
        wait(3)
        gg.rsmod.plugins.content.mechanics.deadman.NigelDialogue.greetNewPlayer(this)
        // DMM-STARTPLEK-KEUZE: then, as OSRS Deadman: Annihilation after the tutorial, the start-location menu.
        if (!pending(player)) DmmStartLocation.open(player)
    }

    /** The end of the welcome: next to Nigel in the Lumbridge graveyard; the welcome is done for good. */
    fun sendOn(player: Player) {
        val completingRegistration = player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_WELCOME
        if (completingRegistration && player.attr[CharacterCreatorRules.CREATOR_PENDING] == true) return
        val destination = NewPlayerConfig.current.firstLoginTile
        player.moveTo(destination)
        if (player.tile != destination) return
        player.attr[PENDING] = false
        if (completingRegistration) {
            player.attr.remove(FIRST_LOGIN_STAGE)
            player.persistNow()
        }
    }
}
