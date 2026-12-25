package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.bracket.GrandTreeTalk.pick
import gg.rsmod.plugins.content.quests.foundation.bracket.GrandTreeTalk.play
import gg.rsmod.plugins.content.quests.foundation.bracket.TreeGnomeVillage.Tracker

/** QUESTS-VOLLEDIG 14: every conversation of Tree Gnome Village (donor 2009scape kandarin/quest/tree). Line marks: see [GrandTreeTalk.play]. */
object TreeGnomeTalk {
    private const val BOLREN = Npcs.KING_BOLREN
    private const val MONTAI = Npcs.COMMANDER_MONTAI
    private const val ELKOY = Npcs.ELKOY

    // ------------------------------------------------------------------------------------------------ King Bolren

    suspend fun QueueTask.bolrenIntro(): Boolean {
        play(
            BOLREN,
            ">Hello.",
            "Well hello stranger. My name's Bolren, I'm the king of the tree gnomes.",
            "I'm surprised you made it in, maybe I made the maze too easy.",
            ">Maybe.",
            "I'm afraid I have more serious concerns at the moment. Very serious.",
        )
        if (pick("I'll leave you to it then.", "Can I help at all?") != 2) {
            play(BOLREN, "Ok, take care.")
            return false
        }
        play(
            BOLREN,
            "I'm glad you asked.",
            "The truth is my people are in grave danger. We have always been protected by the Spirit Tree. No creature of dark can harm us while its three orbs are in place.",
            "We are not a violent race, but we fight when we must. Many gnomes have fallen battling the dark forces of Khazard to the North.",
            "We became desperate, so we took one orb of protection to the battlefield. It was a foolish move.",
            "Khazard troops seized the orb. Now we are completely defenceless.",
            ">How can I help?",
            "You would be a huge benefit on the battlefield. If you would go there and try to retrieve the orb, my people and I will be forever grateful.",
        )
        if (pick("I would be glad to help.", "I'm sorry but I won't be involved.", title = "Start the Tree Gnome Village quest?") != 1) {
            play(BOLREN, "Ok then, travel safe.")
            return false
        }
        play(
            BOLREN,
            "Thank you. The battlefield is to the north of the maze. Commander Montai will inform you of their current situation.",
            "That is if he's still alive.",
            "My assistant shall guide you out. Good luck friend, try your best to return the orb.",
        )
        return true
    }

    /** Elkoy shows the way out once the quest or the step counts, so walking off halfway costs nothing. */
    suspend fun QueueTask.shownOut(line: String) {
        TreeGnomeVillage.escort(this, TreeGnomeVillage.MAZE_ENTRANCE)
        play(ELKOY, line)
    }

    suspend fun QueueTask.bolrenWaits(stage: Int) =
        if (stage == TreeGnomeVillage.WARLORD) {
            play(BOLREN, ">Hello Bolren.", "They took the other orbs, now we are defenceless. They headed north of the stronghold. A warlord carries the orbs.", ">Ok, I'll try my best.")
        } else {
            play(BOLREN, ">Hello Bolren.", "Hello traveller, we must retrieve the orb. It's being held by Khazard troops north of here.", ">Ok, I'll try my best.")
        }

    /** The first orb: true when he keeps it and the player goes after the warlord. */
    suspend fun QueueTask.bolrenOrb(): Boolean {
        if (!player.inventory.contains(Items.ORB_OF_PROTECTION)) {
            play(BOLREN, ">Hello Bolren.", "Do you have the orb?", ">No, I'm afraid not.", "Please, we must have the orb if we are to survive.")
            return false
        }
        play(
            BOLREN,
            ">I have the orb.",
            "Oh my... The misery, the horror!",
            ">King Bolren, are you OK?",
            "Thank you traveller, but it's too late. We're all doomed.",
            ">What happened?",
            "They came in the night. I don't know how many, but enough.",
            ">Who?",
            "Khazard troops. They slaughtered anyone who got in their way. Women, children, my wife.",
            ">I'm sorry.",
            "They took the other orbs, now we are defenceless.",
            ">Where did they take them?",
            "They headed north of the stronghold. A warlord carries the orbs.",
        )
        if (pick("I will find the warlord and bring back the orbs.", "I'm sorry but I can't help.") != 1) {
            play(BOLREN, "I understand, this isn't your battle.")
            return false
        }
        play(
            BOLREN,
            "You are brave, but this task will be tough even for you. I wish you the best of luck. Once again you are our only hope.",
            "I will safeguard this orb and pray for your safe return. My assistant will guide you out.",
        )
        return player.inventory.remove(Items.ORB_OF_PROTECTION).hasSucceeded()
    }

    suspend fun QueueTask.bolrenReturn(): Boolean {
        play(BOLREN, ">Bolren, I have returned.", "You made it back! Do you have the orbs?")
        if (!player.inventory.contains(Items.ORBS_OF_PROTECTION)) {
            play(BOLREN, ">No, I'm afraid not.", "Please, we must have the orbs if we are to survive.")
            return false
        }
        play(
            BOLREN,
            ">I have them here.",
            "Hooray, you're amazing. I didn't think it was possible but you've saved us.",
            "Once the orbs are replaced we will be safe once more. We must begin the ceremony immediately.",
            ">What does the ceremony involve?",
            "The spirit tree has looked over us for centuries. Now we must pay our respects.",
            "#The gnomes begin to chant. Meanwhile, King Bolren holds the orbs of protection out in front of him.",
        )
        TreeGnomeVillage.ceremony(this)
        play(
            BOLREN,
            "#The orbs of protection come to rest gently in the branches of the ancient spirit tree.",
            "Now at last my people are safe once more. We can live in peace again.",
            ">I'm pleased I could help.",
            "You are modest brave traveller.",
            "Please, for your efforts take this amulet. It's made from the same sacred stone as the orbs of protection. It will help keep you safe on your journeys.",
            ">Thank you King Bolren.",
            "The tree has many other powers, some of which I cannot reveal. As a friend of the gnome people, I can now allow you to use the tree's magic to teleport to other trees grown from related seeds.",
        )
        // Only now: walking off during the ceremony costs nothing and the Quest Helper does not ask for them again.
        return player.inventory.remove(Items.ORBS_OF_PROTECTION).hasSucceeded()
    }

    // ------------------------------------------------------------------------------------------------ Commander Montai

    suspend fun QueueTask.montaiWood(): Boolean {
        play(
            MONTAI,
            ">Hello.",
            "Hello traveller, are you here to help or just to watch?",
            ">I've been sent by King Bolren to retrieve the orb of protection.",
            "Excellent we need all the help we can get.",
            "I'm Commander Montai. The orb is in the Khazard stronghold to the north, but until we weaken their defences we can't get close.",
            ">What can I do?",
            "Firstly we need to strengthen our own defences. We desperately need wood to make more battlements, once the battlements are gone it's all over. Six loads of normal logs should do it.",
        )
        if (pick("Ok, I'll gather some wood.", "Sorry, I no longer want to be involved.") != 1) {
            play(MONTAI, "That's a shame, we could have done with your help.")
            return false
        }
        play(MONTAI, "Please be as quick as you can, I don't know how much longer we can hold out.")
        return true
    }

    suspend fun QueueTask.montaiLogs(): Boolean {
        if (player.inventory.getItemCount(Items.LOGS) < TreeGnomeVillage.LOADS) {
            play(MONTAI, ">Hello.", "Hello again, we're still desperate for wood soldier. We need six loads of normal logs.", ">I'll see what I can do.", "Thank you.")
            return false
        }
        play(MONTAI, ">Hello.", "Hello again, we're still desperate for wood soldier.", ">I have some here.")
        if (!player.inventory.remove(Items.LOGS, TreeGnomeVillage.LOADS, assureFullRemoval = true).hasSucceeded()) return false
        play(
            MONTAI,
            "#You give six loads of logs to the commander.",
            "That's excellent, now we can make more defensive battlements. Give me a moment to organize the troops and then come speak to me. I'll inform you of our next phase of attack.",
        )
        return true
    }

    suspend fun QueueTask.montaiTrackers(): Boolean {
        play(
            MONTAI,
            ">How are you doing Montai?",
            "We're hanging in there soldier. For the next phase of our attack we need to breach their stronghold.",
            "The ballista can break through the stronghold wall, and then we can advance and seize back the orb.",
            ">So what's the problem?",
            "From this distance we can't get an accurate enough shot. We need the correct coordinates of the stronghold for a direct hit. I've sent out three tracker gnomes to gather them.",
            ">Have they returned?",
            "I'm afraid not, and we're running out of time. I need you to go into the heart of the battlefield, find the trackers, and bring back the coordinates.",
            "Do you think you can do it?",
        )
        if (pick("No, I've had enough of your battle.", "I'll try my best.") != 2) {
            play(MONTAI, "I understand, this isn't your fight.")
            return false
        }
        play(
            MONTAI,
            "Thank you, you're braver than most.",
            "I don't know how long I will be able to hold out. Once you have the coordinates come back and fire the ballista right into those monsters.",
            "If you can retrieve the orb and bring safety back to my people, none of the blood spilled on this field will be in vain.",
        )
        return true
    }

    suspend fun QueueTask.montaiWaits(stage: Int) =
        when {
            stage == TreeGnomeVillage.TRACKERS ->
                play(MONTAI, ">Hello.", "Hello warrior. We need the coordinates for a direct hit from the ballista.", "Once you have a direct hit you will be able to enter the stronghold and retrieve the orb.")
            stage == TreeGnomeVillage.ORB && player.inventory.contains(Items.ORB_OF_PROTECTION) ->
                play(
                    MONTAI,
                    ">I have the orb of protection.",
                    "Incredible, for a human you really are something.",
                    ">Thanks... I think!",
                    "I'll stay here with my troops and try and hold Khazard's men back. You return the orb to the gnome village. Go as quick as you can, the village is still unprotected.",
                )
            stage == TreeGnomeVillage.ORB ->
                play(
                    MONTAI,
                    ">I've breached the stronghold.",
                    "I saw, that was a beautiful sight. The Khazard troops didn't know what hit them.",
                    "Now is the time to retrieve the orb. It's all in your hands. I'll be praying for you.",
                )
            else -> play(MONTAI, ">Hello Montai, how are you?", "I'm ok, this battle is going to take longer to win than I expected. The Khazard troops won't give up even without the orb.", ">Hang in there.")
        }

    // ------------------------------------------------------------------------------------------------ the tracker gnomes

    suspend fun QueueTask.tracker(tracker: Tracker, stage: Int) {
        val npc = tracker.npc
        val orb = player.inventory.contains(Items.ORB_OF_PROTECTION)
        when {
            stage == TreeGnomeVillage.TRACKERS -> coordinate(tracker)
            stage == TreeGnomeVillage.ORB && tracker == Tracker.X -> play(npc, ">Hello again.", "Don't talk to me, you can't see me. No one can, just the demons.")
            stage == TreeGnomeVillage.ORB && !orb -> play(npc, ">Hello again.", "Well done, you've broken down their defences. This battle must be ours.")
            stage == TreeGnomeVillage.ORB ->
                play(npc, ">How are you tracker?", if (tracker == Tracker.HEIGHT) "Now we have the orb I'm much better. They won't stand a chance without it." else "Now we have the orb I'm much better. Soon my comrades will come and free me.")
            tracker == Tracker.HEIGHT -> play(npc, ">Hello.", "When will this battle end? I feel like I've been fighting forever.")
            tracker == Tracker.Y -> play(npc, ">Hello.", "When will this battle end? I feel like I've been locked up my whole life.")
            else -> play(npc, ">Hello.", "I feel dizzy, where am I? Oh dear, oh dear I need some rest.", ">I think you do.")
        }
    }

    private suspend fun QueueTask.coordinate(tracker: Tracker) {
        val npc = tracker.npc
        when (tracker) {
            Tracker.HEIGHT -> {
                play(npc, ">Do you know the coordinates of the Khazard stronghold?", "I managed to get one, although it wasn't easy.", "#The gnome tells you the height coordinate.")
                TreeGnomeVillage.learn(player, tracker)
                play(npc, ">Well done.", "The other two tracker gnomes should have the other coordinates if they're still alive.", ">OK, take care.")
            }
            Tracker.Y -> {
                play(
                    npc,
                    ">Are you OK?",
                    "They caught me spying on the stronghold. They beat and tortured me.",
                    "But I didn't crack. I told them nothing. They can't break me!",
                    ">I'm sorry little man.",
                    "Don't be. I have the position of the stronghold!",
                    "#The gnome tells you the y coordinate.",
                )
                TreeGnomeVillage.learn(player, tracker)
                play(npc, ">Well done.", "Now leave before they find you and all is lost.", ">Hang in there.", "Go!")
            }
            Tracker.X -> {
                play(
                    npc,
                    ">Are you OK?",
                    "OK? Who's OK? Not me! Hee hee!",
                    ">What's wrong?",
                    "You can't see me, no one can. Monsters, demons, they're all around me!",
                    ">What do you mean?",
                    "They're dancing, all of them, hee hee.",
                    "#He's clearly lost the plot.",
                    ">Do you have the coordinate for the Khazard stronghold?",
                    "Who holds the stronghold?",
                    ">What?",
                    TreeGnomeVillage.RIDDLES[TreeGnomeVillage.xCoordinate(player) - 1],
                )
                TreeGnomeVillage.learn(player, tracker)
                play(npc, ">You're mad.", "Dance with me, and Khazard's men are beat.", "#The toll of war has affected his mind.", ">I'll pray for you little man.", "All day we pray in the hay, hee hee.")
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the ballista

    /** The picked x coordinate (1..4), or null when the player cannot aim (yet). */
    suspend fun QueueTask.aim(): Int? {
        if (!TreeGnomeVillage.knowsAll(player)) {
            messageBox("You enter some random coordinates.")
            messageBox("The huge spear completely misses the Khazard stronghold!")
            chatPlayer("I've got no hope of hitting the stronghold without knowing any of the coordinates. Maybe I should ask Montai's tracker gnomes for more coordinates.")
            return null
        }
        chatPlayer("That tracker gnome was a bit vague about the x coordinate! What could it be?")
        val pick = options("0001", "0002", "0003", "0004", title = "Enter the x-coordinate of the stronghold")
        if (pick !in 1..4) return null
        messageBox("You enter the height and y coordinates you got from the tracker gnomes.")
        return pick
    }

    // ------------------------------------------------------------------------------------------------ the warlord

    suspend fun QueueTask.warlord(): Boolean {
        play(
            Npcs.KHAZARD_WARLORD,
            ">You there, stop!",
            "Go back to your pesky little green friends.",
            ">I've come for the orbs.",
            "You're out of your depth traveller. These orbs are part of a much larger picture.",
            ">They're stolen goods, now give them here!",
            "!Ha, you really think you stand a chance? I'll crush you.",
        )
        return true
    }

    suspend fun QueueTask.warlordWaits() = play(Npcs.KHAZARD_WARLORD, ">Hello there.", "You think you're so clever. You know nothing!", ">What?", "!I'll crush you and those pesky little green men!")

    // ------------------------------------------------------------------------------------------------ Elkoy and Remsai

    suspend fun QueueTask.elkoy() {
        val stage = TreeGnomeVillage.stageOf(player)
        val outside = TreeGnomeVillage.outsideMaze(player.tile)
        val finished = TreeGnomeVillage.isFinished(player)
        val way = if (outside) "village" else "exit"
        if (stage == 0) {
            return play(
                ELKOY,
                ">Hello there.",
                "Hello, welcome to our maze. I'm Elkoy the tree gnome.",
                ">I haven't heard of your sort.",
                "There's not many of us left. Once you could find tree gnomes anywhere in the world, now we hide in small groups to avoid capture.",
                ">Capture from whom?",
                "Tree gnomes have been hunted for so called 'fun' since as long as I can remember.",
                "Our main threat nowadays are General Khazard's troops. They know no mercy, but are also very dense. They'll never find their way through our maze.",
                "Have fun.",
            )
        }
        val arrived =
            when {
                finished || player.inventory.contains(Items.ORBS_OF_PROTECTION) -> {
                    play(ELKOY, ">Hello Elkoy.", "You truly are a hero.", ">Thanks.", "You saved us by defeating the warlord. I'm humbled and wish you well.")
                    if (outside) "Here we are. Feel free to have a look around." else if (finished) "Here we are. Have a safe journey." else "Here we are. Please don't lose the orbs!"
                }
                player.inventory.contains(Items.ORB_OF_PROTECTION) -> {
                    play(ELKOY, ">Hello Elkoy.", "You're back! And the orb?", ">I have it here.")
                    if (!outside) return play(ELKOY, "Take the orb to King Bolren, I'm sure he'll be pleased to see you.")
                    play(ELKOY, "You're our saviour. Please return it to the village and we are all saved.")
                    "Here we are. Take the orb to King Bolren, I'm sure he'll be pleased to see you."
                }
                stage >= TreeGnomeVillage.WARLORD -> {
                    play(ELKOY, ">Hello Elkoy.", "Did you hear? Khazard's men have pillaged the village! They slaughtered many, and took the other orbs in an attempt to lead us out of the maze. When will the misery end?")
                    if (outside) "Here we are. Despite what has happened here, I hope you feel welcome." else "Please try to get our orbs back for us, otherwise the village is doomed!"
                }
                else -> {
                    play(ELKOY, "Oh my! The orb, they have the orb. We're doomed.", ">Perhaps I'll be able to get it back for you.")
                    "Here we are. I hope you get the orb back soon."
                }
            }
        play(ELKOY, "Would you like me to show you the way to the $way?")
        if (pick("Yes please.", "No thanks Elkoy.") != 1) return play(ELKOY, "Ok then, take care.")
        messageBox("Elkoy escorts you through the maze...")
        TreeGnomeVillage.escort(this, if (outside) TreeGnomeVillage.MAZE_VILLAGE else TreeGnomeVillage.MAZE_ENTRANCE)
        play(ELKOY, arrived)
    }

    suspend fun QueueTask.remsai(stage: Int) =
        when {
            player.inventory.contains(Items.ORBS_OF_PROTECTION) ->
                play(Npcs.REMSAI, ">I've returned.", "You're back, well done brave adventurer. Now the orbs are safe we can perform the ritual for the spirit tree. We can live in peace once again.")
            player.inventory.contains(Items.ORB_OF_PROTECTION) -> play(Npcs.REMSAI, ">Hello Remsai.", "Hello, did you find the orb?", ">I have it here.", "You're our saviour.")
            stage < TreeGnomeVillage.WARLORD -> play(Npcs.REMSAI, ">Hello Remsai.", "Hello, did you find the orb?", ">No, I'm afraid not.", "Please, we must have the orb if we are to survive.")
            else ->
                play(
                    Npcs.REMSAI,
                    ">Are you ok?",
                    "Khazard's men came. Without the orb we were defenceless. They killed many and then took our last hope, the other orbs. Now surely we're all doomed. Without them the spirit tree is useless.",
                )
        }
}
