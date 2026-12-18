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

    suspend fun talk(task: QueueTask) {
        task.chatNpc(GREETING)
        when (task.options("Who are you?", "What is this place?", "I'm fine thanks.")) {
            1 -> whoAreYou(task)
            2 -> whatIsThisPlace(task)
            3 -> task.chatPlayer("I'm fine thanks.")
        }
    }

    private suspend fun whoAreYou(task: QueueTask) {
        task.chatPlayer("Who are you?")
        task.chatNpc(WHO)
        task.chatPlayer("The who?")
        task.chatNpc(VOID_KNIGHTS)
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
