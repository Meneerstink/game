package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/**
 * Zul-Andra: who may be Zulrah's sacrifice, the boat, and what the two priestesses say. Text: the OSRS transcripts (Wiki); the order of
 * the stages: TSPS-241 `Access.Zulrah.js`, recorded in OSRS. The boat asks for Regicide ([mayTravel]).
 */
object ZulrahShrine {
    const val TOLD = 1
    const val ACCEPTED = 2
    const val SACRIFICED = 3
    private val STAGE = AttributeKey<Int>(persistenceKey = "zulandra_sacrifice_stage")
    private const val FADE_IN = 115
    private const val FADE_OUT = 170
    private const val BOAT_TEXT = "The priestess rows you to Zulrah's shrine,<br>then hurriedly paddles away."

    fun kills(player: Player): Int = ZulrahFight.kills(player)
    fun holdsItems(player: Player): Boolean = BossRetrieval.holds(player, ZulrahFight.PRIESTESS)

    fun stage(player: Player): Int = if (kills(player) > 0 || holdsItems(player)) SACRIFICED else player.attr[STAGE] ?: 0

    /** BAAS-QUEST-EISEN-0101 (owner 1-1-2027 "ja"): the quest OSRS asks. Items left at the shrine are always given back. */
    const val QUEST_TEXT = "You need to complete Regicide to fight Zulrah."

    fun mayTravel(player: Player): Boolean = gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Regicide")

    private fun advance(player: Player, stage: Int) { if (stage > stage(player)) player.attr[STAGE] = stage }

    /** Talking, "Board" and "Quick-Board" all start from the player's own queue, so a second click cannot start a second trip. */
    fun board(player: Player, quick: Boolean) {
        player.queue {
            when {
                stage(player) < ACCEPTED -> tooEarly(this)
                holdsItems(player) -> say(this, "I've got some stuff you left at the shrine earlier. You should get it back from me before sacrificing yourself again.")
                stage(player) == ACCEPTED -> ritual(this)
                quick || options("Yes.", "No.", title = "Return to Zulrah's shrine?") == 1 -> sail(player)
            }
        }
    }

    fun sail(player: Player) {
        if (!mayTravel(player)) {
            player.message(QUEST_TEXT)
            return
        }
        if (!ZulrahFight.ready()) {
            player.message("The boat is not going anywhere at the moment.")
            println("PROBLEM BOSS zulrah: the import is not complete, the boat stays at the pier")
            return
        }
        // Seven seconds first, like every way out of reach of other players.
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) { row(player) }
    }

    private fun row(player: Player) {
        player.queue(TaskPriority.STRONG) {
            player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(3)
            val fight = BossFights.start(player, ZulrahFight.ARENA, ZulrahFight.START_X, ZulrahFight.START_Z, ::ZulrahFight)
            player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(2)
            player.closeMainInterface()
            if (fight == null) {
                player.message("The boat cannot leave right now. Please try again in a moment.")
                return@queue
            }
            messageBox(BOAT_TEXT)
            fight.arrived = true
        }
    }

    // ------------------------------------------------------------------ Priestess Zul-Gwenwynig

    private suspend fun say(it: QueueTask, vararg lines: String) { for (line in lines) it.chatNpc(line, npc = BossIds.npc(ZulrahFight.NPC_PRIESTESS)!!) }

    private suspend fun tooEarly(it: QueueTask) {
        say(it, "The sacrificial boat is not for you! Begone, and do not meddle in our sacred rites.")
        if (it.options("But I really want to ride the boat!", "I'm off.") == 1) {
            it.chatPlayer("But I really want to ride the boat!")
            say(it, "You display complete ignorance of our sacred rites. Perhaps the High Priestess will consent to enlighten you.")
        } else it.chatPlayer("I'm off.")
    }

    private suspend fun explainRitual(it: QueueTask) = say(it,
        "Once I have brought you to the shrine, I will leave you there as an offering to Zulrah. You cannot use the boat to return.",
        "You can use your magical powers to flee from Zulrah's grasp, though that would defeat the point of the sacrifice, and you'll have to try again.",
        "When Zulrah inevitably kills you, I may be able to retrieve your dropped possessions. If so, I will hold them here.")

    private suspend fun ritual(it: QueueTask) {
        it.chatPlayer("The High Priestess said I could offer myself as a sacrifice to Zulrah.")
        say(it, "It is rare for a traveller to make such an offer! Very well, I shall explain the ritual to you...")
        explainRitual(it)
        say(it, "Are you ready to face Zulrah?")
        if (it.options("Yes, let's go.", "No, I've changed my mind.") == 1) {
            it.chatPlayer("Yes, let's go.")
            say(it, "I shall now transport you to Zulrah's shrine and offer your life on behalf of our tribe.")
            if (!ZulrahFight.ready() || !mayTravel(it.player)) return sail(it.player)
            advance(it.player, SACRIFICED)
            sail(it.player)
        } else it.chatPlayer("No, I've changed my mind.")
    }

    suspend fun priestess(it: QueueTask) {
        val player = it.player
        when {
            holdsItems(player) -> collect(it)
            stage(player) < ACCEPTED -> say(it, "Leave me, human, I have a sacrifice to prepare. If you wish for information, go and see the High Priestess.")
            stage(player) == ACCEPTED -> ritual(it)
            else -> {
                say(it, "You left the shrine. Did Zulrah reject your sacrifice?")
                val killed = kills(player) > 0
                when (it.options(if (killed) "I killed Zulrah." else "I've been there, but I left.", "Remind me how this ritual works.", "I'm off.")) {
                    1 -> if (killed) {
                        it.chatPlayer("I killed Zulrah.")
                        say(it, "Is that what you think? Board the boat again, and I am sure you will find Zulrah has overcome whatever pitiful attacks you used against him.")
                    } else {
                        it.chatPlayer("I've been there, but I left.")
                        say(it, "Well, board the boat and let me take you there again quickly, before Zulrah becomes impatient!")
                        if (it.options("Yes.", "No.", title = "Return to Zulrah's shrine?") == 1) sail(player)
                    }
                    2 -> {
                        it.chatPlayer("Remind me how this ritual works.")
                        explainRitual(it)
                        say(it, "Now board the boat and prepare to be sacrificed.")
                    }
                    3 -> it.chatPlayer("I'm off.")
                }
            }
        }
    }

    suspend fun collect(it: QueueTask) {
        val player = it.player
        val holder = ZulrahFight.PRIESTESS
        if (!holdsItems(player)) {
            say(it, "I'm afraid I don't have anything for you to collect. If I had any of your items, but you died before collecting them from me, I'd lose them.")
            return
        }
        val fee = BossRetrieval.due(player, holder)
        if (fee > 0 && it.options("Yes.", "No.", title = "Pay ${"%,d".format(java.util.Locale.ENGLISH, fee)} coins to get your items back?") != 1) return
        when (BossRetrieval.retrieve(player, holder)) {
            BossRetrieval.Result.EMPTY -> Unit
            BossRetrieval.Result.NO_COINS -> it.messageBox("You need ${"%,d".format(java.util.Locale.ENGLISH, fee)} coins to get your items back.")
            BossRetrieval.Result.NO_SPACE -> say(it, "You left some stuff at Zulrah's shrine when you left earlier. Clear some inventory space and I'll give it back.")
            BossRetrieval.Result.RETRIEVED ->
                if (holdsItems(player)) say(it, "You left some stuff at Zulrah's shrine when you left earlier. Clear some more inventory space and I'll give you the rest.")
                else say(it, "You left some stuff at Zulrah's shrine when you left earlier. I've returned it to you now.")
        }
    }

    // ------------------------------------------------------------------ High Priestess Zul-Harcinqa

    private const val ADVICE = "Have you any advice for surviving against Zulrah?"
    private const val ABOUT = "Tell me about Zulrah."
    private const val WHO = "Who are you all?"
    private const val CHOSEN = "How do people get chosen as a sacrifice to Zulrah?"
    private const val OFFER = "I won't let you sacrifice him - take me instead!"
    private const val LEFT = "I kinda left the shrine."
    private const val KILLED = "I killed Zulrah."
    private const val OFF = "I'm off."

    suspend fun highPriestess(it: QueueTask) {
        val player = it.player
        val stage = stage(player)
        it.chatNpc(when (stage) {
            0 -> "Why do you bother the High Priestess of Zulrah, human?"
            TOLD -> "Do you wish me to tell you more of Zulrah, human?"
            ACCEPTED -> "I see you have not yet offered yourself as a sacrifice to Zulrah, human. Climb into the boat, and the priestess will deliver you to the shrine."
            else -> "You offered yourself to Zulrah as a sacrifice, yet here you stand before me. Did Zulrah reject you?"
        })
        var menu = when (stage) {
            0 -> listOf(ABOUT, WHO, OFF)
            TOLD -> listOf(CHOSEN, ABOUT, WHO, OFF)
            ACCEPTED -> listOf(ADVICE, ABOUT, WHO, OFF)
            else -> listOf(if (kills(player) > 0) KILLED else LEFT, ADVICE, ABOUT, WHO, OFF)
        }
        while (true) {
            val choice = it.optionText(menu) ?: return
            it.chatPlayer(choice)
            // After an answer the same questions come back without the one just asked.
            fun others(vararg first: String) = (first.toList() + listOf(ABOUT, WHO, OFF)).filter { it != choice }
            val question = if (stage(player) < ACCEPTED) CHOSEN else ADVICE
            when (choice) {
                ABOUT -> {
                    lines(it, "Zulrah is the all-powerful snake god of the southern wastes. He rises from the swamp to show his divine majesty and to accept our homage.",
                        "Long ago, our forebears came to this place, not realising that they were trespassing in Zulrah's domain. He arose from the swamp in wrath, and many were slain.",
                        "But Zulrah, in his mercy, allowed some of those transgressors to live, sparing them the punishment they deserved, and allowing them the chance to repent.",
                        "Then my mother, oldest and wisest of the tribe, dared to intercede with the mighty Zulrah on behalf of her people, and thus a sacred contract was declared.",
                        "Zulrah granted us the right to dwell in his lands, and to eat of their bounty. None shall ever drive us out, for Zulrah protects us.",
                        "All he asks in return is a periodic sacrifice at his sacred shrine. As long as the sacrifices continue, Zulrah will let us live peacefully in his lands.",
                        "Willing volunteers are never hard to find, for their sacrifice buys peace for the tribe, and I grant their families extra rations of food.")
                    advance(player, TOLD)
                    menu = others(question)
                }
                WHO -> {
                    lines(it, "The southern wastes are a perilous place where travellers often become lost. Elves from the woodland villages, gnomes from the eastern caves, and many others.",
                        "Some find their way here, like my forebears did. They eat of the sacred swamp eels that Zulrah sends, and become one with the tribe.",
                        "Their original families and tribes shun them as unclean creatures once they have tasted of the sacred swamp eels, so they remain here to worship Zulrah.")
                    menu = if (stage(player) == 0) others() else others(question)
                }
                CHOSEN -> {
                    lines(it, "Volunteers offer themselves gladly, knowing that their sacrifice is for the good of the tribe. Also, I grant their families extra rations of food.",
                        "The next sacrifice is a brave gnome who has just come of age. He waits by the boat now.")
                    menu = others(OFFER)
                }
                OFFER -> {
                    lines(it, "You would offer yourself as a sacrifice in his place? Your dedication to Zulrah must be truly profound to make such an offer...",
                        "... and I accept. You shall be our next sacrifice. Board the boat when you are ready, and give glory to Zulrah through your death.")
                    advance(player, ACCEPTED)
                    menu = listOf(ADVICE, OFF)
                }
                ADVICE -> {
                    lines(it, "I think you have misunderstood the nature of the sacrifice, human. Never mind, the mighty Zulrah will make the matter clear to you.")
                    menu = others()
                }
                LEFT -> {
                    lines(it, "Perhaps you should try offering yourself again, before the mighty Zulrah grows impatient.")
                    menu = others(ADVICE)
                }
                KILLED -> {
                    lines(it, "Very funny, human, but I find that hard to believe. Go and offer yourself as a sacrifice again, before the mighty Zulrah grows impatient.")
                    menu = others(ADVICE)
                }
                else -> return
            }
        }
    }

    private suspend fun lines(it: QueueTask, vararg lines: String) { for (line in lines) it.chatNpc(line) }
}
