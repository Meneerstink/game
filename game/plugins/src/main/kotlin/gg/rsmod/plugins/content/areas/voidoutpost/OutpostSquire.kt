package gg.rsmod.plugins.content.areas.voidoutpost

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.options

/**
 * PC-SQUIRES-PRATEN-1712: the squires walking around the Void Knights' Outpost (667 ids 3790-3799, spawns_10537) talk like OSRS.
 * Taken over word for word from Zenyte/Near-Reality pestcontrol/npc/misc/Squire.java:15-80 (Talk-to on NpcId.SQUIRE and the
 * outpost Void Knights): Who are you? / What is this place? / I'm fine thanks.
 */
object OutpostSquire {
    /** The wandering outpost squires of spawns_10537 (were without a Talk-to handler). 3799 is the Void Knight General Store
     *  squire (own Talk-to + Trade in void_knight_general_store.plugin.kts; binding it twice crashed the server boot 18-12). */
    val IDS = (3790..3798).toList()

    const val GREETING = "Hi, how can I help you?"
    const val WHO = "I'm a Squire for the Void Knights."
    const val VOID_KNIGHTS = "The Void Knights, they are great warriors of balance who do Guthix's work here in Gielinor."
    const val JOIN = "Entry is strictly invite only, however we do need help continuing Guthix's work."
    const val WORK =
        "Ah well you see we try to keep Gielinor as Guthix intended, it's very challenging. Actually we've been having some " +
            "problems recently, maybe you could help us?"
    const val PROBLEM_1 =
        "Well the order has become quite diminished over the years, it's a very long process to learn the skills of a Void " +
            "Knight. Recently there have been breaches into our realm from somewhere else, and strange creatures"
    const val PROBLEM_2 = "have been pouring through. We can't let that happen, and we'd be very grateful if you'd help us."
    const val HELP = "We send launchers from our outpost to the nearby islands. If you go and wait in the lander there that'd really help."
    const val GIELINOR = "It is the name that guthix gave this world, so we honour him with its use."
    const val PLACE = "This is our outpost. From here we send launches out to the nearby islands to beat back the invaders."
    const val INVADERS =
        "Recently there have been breaches into our realm from somewhere else, and strange creatures have been pouring through. " +
            "We can't let that happen, and we'd be very grateful if you'd help us."

    /** VOID-KNIGHT-PRAAT-1812: the outpost Void Knights (Exchange npcs) had no Talk-to of their own. Zenyte Squire.java:94 binds
     *  them to this same conversation; only "Who are you?" differs - the knight speaks for himself (2009scape
     *  pestcontrol/reward/VoidKnightDialogue.java:79-81, ids 3786/3788/3789/5956). */
    val KNIGHT_IDS = listOf(3786, 3788, 3789, 5956)
    const val KNIGHT_WHO =
        "I'm a Void Knight, one of the order of Guthix. We are warriors of balance who do Guthix's work here in Gielinor."

    suspend fun talk(task: QueueTask, knight: Boolean = false) {
        task.chatNpc(GREETING)
        when (task.options("Who are you?", "What is this place?", "I'm fine thanks.")) {
            1 -> if (knight) knightWho(task) else whoAreYou(task)
            2 -> whatIsThisPlace(task)
            3 -> task.chatPlayer("I'm fine thanks.")
        }
    }

    /** VOID-KNIGHT-PRAAT-1812 deel 2: the boat squires (3801 Port Sarim, 3800 outpost) answered Talk-to with one generic line.
     *  OSRS conversation word for word from OpenRune VoidKnightFerryScript.kt:18-45 (Port Sarim) and :147-162 (outpost).
     *  Returns true when the player asked to sail; the caller starts the same trip as the Travel option. */
    const val WHERE = "To the Void Knight outpost. It's a small island just off Karamja."

    suspend fun portSarimSquire(task: QueueTask): Boolean {
        task.chatNpc(GREETING)
        when (task.options("Who are you?", "Where does this ship go?", "I'd like to go to your outpost.", "I'm fine thanks.")) {
            1 -> whoAreYou(task)
            2 -> {
                task.chatPlayer("Where does this ship go?")
                task.chatNpc(WHERE)
                if (task.options("I'd like to go to your outpost.", "That's nice.") == 1) return goToOutpost(task)
                task.chatPlayer("That's nice.")
            }
            3 -> return goToOutpost(task)
            4 -> task.chatPlayer("I'm fine thanks.")
        }
        return false
    }

    private suspend fun goToOutpost(task: QueueTask): Boolean {
        task.chatPlayer("I'd like to go to your outpost.")
        task.chatNpc("Certainly, right this way.")
        return true
    }

    suspend fun outpostBoatSquire(task: QueueTask): Boolean {
        task.chatNpc(GREETING)
        if (task.options("I'd like to go back to Port Sarim please.", "I'm fine thanks.") != 1) {
            task.chatPlayer("I'm fine thanks.")
            return false
        }
        task.chatPlayer("I'd like to go back to Port Sarim please.")
        task.chatNpc("Ok, but please come back soon and help us.")
        return true
    }

    private suspend fun knightWho(task: QueueTask) {
        task.chatPlayer("Who are you?")
        task.chatNpc(KNIGHT_WHO)
        joinOptions(task)
    }

    private suspend fun whoAreYou(task: QueueTask) {
        task.chatPlayer("Who are you?")
        task.chatNpc(WHO)
        task.chatPlayer("The who?")
        task.chatNpc(VOID_KNIGHTS)
        joinOptions(task)
    }

    private suspend fun joinOptions(task: QueueTask) {
        when (task.options("Wow, can I join?", "What kind of work?", "What's 'Gielinor'?", "Uh huh, sure.")) {
            1 -> {
                task.chatPlayer("Wow, can I join?")
                task.chatNpc(JOIN)
                when (task.options("What kind of work?", "Good luck with that.")) {
                    1 -> work(task)
                    2 -> task.chatPlayer("Good luck with that.")
                }
            }
            2 -> work(task)
            3 -> gielinor(task)
            4 -> task.chatPlayer("Uh huh, sure.")
        }
    }

    private suspend fun work(task: QueueTask) {
        task.chatPlayer("What kind of work?")
        task.chatNpc(WORK)
        when (task.options("Yeah ok, what's the problem?", "What's 'Gielinor'?", "I'd rather not, sorry.")) {
            1 -> {
                task.chatPlayer("Yeah ok, what's the problem?")
                task.chatNpc(PROBLEM_1)
                task.chatNpc(PROBLEM_2)
                when (task.options("How can I help?", "Sorry, but I can't.")) {
                    1 -> help(task)
                    2 -> task.chatPlayer("Sorry, but I can't.")
                }
            }
            2 -> gielinor(task)
            3 -> task.chatPlayer("I'd rather not, sorry.")
        }
    }

    private suspend fun whatIsThisPlace(task: QueueTask) {
        task.chatPlayer("What is this place?")
        task.chatNpc(PLACE)
        when (task.options("What invaders?", "How can I help?", "Good luck with that.")) {
            1 -> {
                task.chatPlayer("What invaders?")
                task.chatNpc(INVADERS)
                task.chatPlayer("How can I help?")
                task.chatNpc(HELP)
            }
            2 -> help(task)
            3 -> task.chatPlayer("Good luck with that.")
        }
    }

    private suspend fun help(task: QueueTask) {
        task.chatPlayer("How can I help?")
        task.chatNpc(HELP)
    }

    private suspend fun gielinor(task: QueueTask) {
        task.chatPlayer("What's 'Gielinor'?")
        task.chatNpc(GIELINOR)
    }
}
