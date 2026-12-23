package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Progress

// QUESTS-VOLLEDIG 10: Regicide, the conversations (order and branches after Darkan's regicide npcs; the wording is our own).
object RegicideTalk {
    suspend fun QueueTask.lathas(now: Progress) {
        when {
            now >= Progress.REPORT_DEATH -> {
                chatPlayer("My lord, Tyras is dead!")
                chatNpc("Grand news indeed! You do have proof, I hope?", facialExpression = FacialExpression.HAPPY)
                chatPlayer("No, I have nothing with me.")
                chatNpc("In this matter I can allow no doubt. Lord Iorwerth will surely confirm your story.", facialExpression = FacialExpression.WORRIED)
            }
            now >= Progress.REPORT_CAMP -> {
                chatNpc("Any luck finding my brother in the west?", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("I know where he is, but I still have to deal with him.")
                chatNpc("Then what are you doing here? I'm counting on you.", facialExpression = FacialExpression.WORRIED)
            }
            else -> {
                chatPlayer("My liege, what must I do again?")
                chatNpc("Go through the Underground Pass, kill my brother Tyras, find an easier road home and report back to me.", facialExpression = FacialExpression.CALM_TALK)
            }
        }
    }

    suspend fun QueueTask.iorwerth(now: Progress) {
        when (now) {
            Progress.ENTER_ISAFDAR, Progress.MEET_IORWERTH -> {
                chatPlayer("Hello, I'm ${player.username}. King Lathas sent me.")
                chatNpc("Welcome to Isafdar. You are here to rid us of that criminal Tyras, and you have my full support.", facialExpression = FacialExpression.HAPPY)
                chatNpc("My troops are hunting renegades, but one of my trackers is at Tyras's old camp, over the river to the south-east. He can help you.", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Thank you. I shall return when my task is done.")
                Regicide.advance(player, Progress.MEET_TRACKER)
            }
            Progress.MEET_TRACKER -> chatNpc("A tracker is all the help I can offer for now. You'll find him over the river to the south-east.", facialExpression = FacialExpression.CALM_TALK)
            Progress.GET_PENDANT -> {
                chatPlayer("Your tracker won't help me without proof that you sent me.")
                if (Regicide.owns(player, Items.CRYSTAL_PENDANT)) {
                    chatNpc("Then show him the pendant I gave you.", facialExpression = FacialExpression.CALM_TALK)
                } else {
                    chatNpc("I bless his loyalty but curse his suspicion. He will recognise this.", facialExpression = FacialExpression.CALM_TALK)
                    if (Regicide.giveUnique(player, Items.CRYSTAL_PENDANT)) itemMessageBox("Lord Iorwerth gives you a crystal pendant.", Items.CRYSTAL_PENDANT)
                }
            }
            Progress.FIND_TRACKS, Progress.REPORT_TRACKS, Progress.FOLLOW_TRACKS, Progress.FIND_CAMP -> {
                chatNpc("How goes your search? Any trace of that brigand?", facialExpression = FacialExpression.CALM_TALK)
                when (now) {
                    Progress.FIND_TRACKS -> {
                        chatPlayer("I've found no trace of him yet.")
                        chatNpc("There must be something at his old camp that can help you.", facialExpression = FacialExpression.CALM_TALK)
                    }
                    Progress.REPORT_TRACKS -> {
                        chatPlayer("I found tracks at his old camp, but they disappear between the trees.")
                        chatNpc("Ask my tracker. He knows how to follow them.", facialExpression = FacialExpression.CALM_TALK)
                    }
                    Progress.FOLLOW_TRACKS -> chatPlayer("Your tracker showed me how to follow the tracks. I'm on my way.")
                    else -> chatPlayer("A guard tried to stop me past the old camp, so I must be on the right path.")
                }
                chatNpc("Good. Come to me when you've found the camp.", facialExpression = FacialExpression.CALM_TALK)
            }
            Progress.REPORT_CAMP -> {
                chatPlayer("I've found his camp. It's hidden in the forest, almost directly south of here.")
                chatNpc("Well done. I had a plan to destroy his camp with the knowledge in this book, but he moved before I had the formula right.", facialExpression = FacialExpression.HAPPY)
                Regicide.giveUnique(player, Items.BIG_BOOK_OF_BANGS)
                itemMessageBox("Lord Iorwerth gives you a book.", Items.BIG_BOOK_OF_BANGS)
                Regicide.advance(player, Progress.PREPARE_BOMB)
            }
            Progress.PREPARE_BOMB, Progress.DESTROY_TENT ->
                if (!Regicide.owns(player, Items.BIG_BOOK_OF_BANGS)) {
                    chatPlayer("I lost my Big book of bangs.")
                    chatNpc("Luckily I had a few copies made.", facialExpression = FacialExpression.CALM_TALK)
                    Regicide.giveUnique(player, Items.BIG_BOOK_OF_BANGS)
                } else {
                    chatNpc("Have you found a way to rid us of Tyras?", facialExpression = FacialExpression.CALM_TALK)
                    chatPlayer("Not yet, but I'm working on it.")
                    chatNpc("Good. A chemist may understand that book. We are running out of time.", facialExpression = FacialExpression.WORRIED)
                }
            Progress.RETURN_TO_LATHAS, Progress.DELIVER_MESSAGE ->
                if (Regicide.LETTERS.none { Regicide.owns(player, it) }) {
                    chatPlayer("I have lost the message for King Lathas.")
                    chatNpc("Here is another copy. Don't let it fall into the wrong hands.", facialExpression = FacialExpression.WORRIED)
                    Regicide.giveUnique(player, Items.IORWERTHS_MESSAGE)
                    player.message("Lord Iorwerth hands you a scroll.")
                } else {
                    chatNpc("King Lathas must see that message. There is no time to lose.", facialExpression = FacialExpression.CALM_TALK)
                }
            Progress.REPORT_DEATH -> Unit // the quest step itself
        }
    }

    suspend fun QueueTask.tracker(now: Progress) {
        when {
            now < Progress.MEET_TRACKER -> chatNpc("Human! You must be one of Tyras's men. I have no time for brigands.", facialExpression = FacialExpression.WORRIED)
            now < Progress.FIND_TRACKS -> {
                chatNpc("Human! You must be one of Tyras's men...", facialExpression = FacialExpression.WORRIED)
                chatPlayer("No, Lord Iorwerth said you could help me.")
                chatNpc("And can you prove that?", facialExpression = FacialExpression.THINKING)
                if (!player.inventory.contains(Items.CRYSTAL_PENDANT)) {
                    chatPlayer("Well... no.")
                    chatNpc("As I was saying, I have no time for brigands.", facialExpression = FacialExpression.WORRIED)
                    Regicide.advance(player, Progress.GET_PENDANT)
                    return
                }
                itemMessageBox("You show the tracker the crystal pendant.", Items.CRYSTAL_PENDANT)
                chatNpc("Lord Iorwerth's own pendant! He must have great faith in you. What do you need?", facialExpression = FacialExpression.HAPPY)
                explainTracks()
                Regicide.advance(player, Progress.FIND_TRACKS)
            }
            now == Progress.FIND_TRACKS -> explainTracks()
            now < Progress.REPORT_CAMP -> {
                chatNpc("How goes the hunt for that camp?", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Getting there.")
            }
            now == Progress.REPORT_CAMP -> {
                chatPlayer("I found the camp, a short way west of here.")
                chatNpc("Lord Iorwerth will be pleased to hear that.", facialExpression = FacialExpression.HAPPY)
            }
            now < Progress.REPORT_DEATH -> {
                chatNpc("How goes it?", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Well, thanks.")
            }
            else -> {
                chatNpc("That huge explosion just now, was that you?", facialExpression = FacialExpression.THINKING)
                chatPlayer("Yes. Tyras won't trouble you any more.")
                chatNpc("Good news indeed! Lord Iorwerth will want to hear it.", facialExpression = FacialExpression.HAPPY)
            }
        }
    }

    private suspend fun QueueTask.explainTracks() {
        chatPlayer("I'm looking for Tyras. Do you know where his camp is?")
        chatNpc("This was his old camp. After the battle a few days ago they moved, and we lost his trail.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("I'll keep searching the east side. You look around the west end and tell me if you find anything.", facialExpression = FacialExpression.CALM_TALK)
    }

    suspend fun QueueTask.hining(now: Progress) {
        if (now >= Progress.REPORT_DEATH) {
            chatNpc("This is no place to be. Our great hero is gone, and darkness is coming. Leave while you still can!", facialExpression = FacialExpression.WORRIED)
            return
        }
        chatNpc("I'm the general of what's left of this army, and I'm rather busy.", facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Can you help me meet the king?")
        chatNpc("The king sees no one. He can trust no one!", facialExpression = FacialExpression.WORRIED)
        chatPlayer("That's not quite what I had in mind.")
        if (now == Progress.FIND_CAMP) Regicide.advance(player, Progress.REPORT_CAMP)
    }

    /** The camp's guards; [atTent] is the one at the king's tent. */
    suspend fun QueueTask.campGuard(npc: Int, atTent: Boolean) {
        val dead = Regicide.reached(player, Progress.REPORT_DEATH)
        val text =
            when {
                atTent && dead -> "Sorry, I can't stop to talk. General Hining keeps a close watch."
                atTent -> "I'm guarding King Tyras. I have no time for idle chat."
                dead -> "These are dark times. I must prepare for the coming battle."
                else -> "Sorry, can't stop to talk. General Hining is the one to see."
            }
        chatNpc(text, npc = npc, facialExpression = FacialExpression.CALM_TALK)
    }

    suspend fun QueueTask.tent() {
        val guard = Npcs.TYRAS_GUARD_1206
        if (Regicide.reached(player, Progress.REPORT_DEATH)) {
            chatNpc("You cannot enter! This is General Hining's pavilion now. He has held us together since the king's death.", npc = guard, facialExpression = FacialExpression.WORRIED)
        } else {
            chatNpc("You cannot pass! These are the king's quarters. No one enters without an invitation.", npc = guard, facialExpression = FacialExpression.WORRIED)
            chatPlayer("What are my chances of getting one?")
            chatNpc("None at all! Now let me get on with my job.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
        }
    }

    suspend fun QueueTask.lazyGuard(npc: Int) {
        val eating = RegicideWorld.guardIsEating(player)
        when {
            eating -> chatNpc("This is delicious after a year of field rations! Give me a minute to finish it.", npc = npc, facialExpression = FacialExpression.HAPPY)
            Regicide.reached(player, Progress.REPORT_DEATH) -> {
                chatNpc("They say a flying ball of fire killed the king. Are you sure no one touched the catapult while I was eating?", npc = npc, facialExpression = FacialExpression.THINKING)
                chatPlayer("I was the only one here. I was watching the whole time.")
            }
            else -> {
                chatPlayer("What are you doing out here?")
                chatNpc("I'm meant to look after this catapult, but I can't keep my mind on it. We've lived off field rations for almost a year.", npc = npc, facialExpression = FacialExpression.WORRIED)
                chatNpc("I keep seeing rabbits in this forest. What I wouldn't give for a cooked one!", npc = npc, facialExpression = FacialExpression.WORRIED)
            }
        }
    }

    suspend fun QueueTask.feedGuard(npc: Int) {
        if (RegicideWorld.guardIsEating(player)) {
            lazyGuard(npc)
            return
        }
        chatPlayer("Here, I cooked this for you.")
        if (!player.inventory.remove(Items.COOKED_RABBIT).hasSucceeded()) return
        RegicideWorld.startMeal(player)
        chatNpc("A rabbit! Thanks a lot. You don't mind keeping an eye on things while I eat, do you?", npc = npc, facialExpression = FacialExpression.HAPPY)
        chatPlayer("No problem.")
    }

    suspend fun QueueTask.chemist() {
        val chemist = Npcs.CHEMIST
        if (!player.inventory.contains(Items.BIG_BOOK_OF_BANGS)) {
            chatPlayer("Could you help me with a formula from a book?")
            chatNpc("Certainly. Show me the book.", facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("Oh dear, I don't have it with me.")
            return
        }
        chatPlayer("Could you help me with a formula from this book?")
        itemMessageBox("The chemist leafs through the pages of the book.", Items.BIG_BOOK_OF_BANGS)
        chatNpc("Yes... I see. You'll need naphtha, quicklime and sulphur. You may use my old still outside.", npc = chemist, facialExpression = FacialExpression.THINKING)
        Regicide.advance(player, Progress.DESTROY_TENT)
        while (true) {
            when (options("How do I make naphtha?", "What's quicklime?", "Where do I find sulphur?", "That's all, thanks.")) {
                1 -> {
                    chatNpc("Pour a barrel of coal tar into my still and keep the fire hot with coal. Too hot, or too much pressure, and you have to start over.", npc = chemist, facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("The valves control the pressure and the flow of tar. Keep both gauges in the green.", npc = chemist, facialExpression = FacialExpression.CALM_TALK)
                }
                2 -> chatNpc("Limestone, heated in a really hot furnace. Wear gloves, and catch the powder in a pot when you grind it: it burns.", npc = chemist, facialExpression = FacialExpression.WORRIED)
                3 -> chatNpc("It's a yellow, powdery rock. I've never seen as much of it as this formula needs, not on this side of the mountains.", npc = chemist, facialExpression = FacialExpression.THINKING)
                else -> return
            }
        }
    }

    /** Arianwyn stops the player on the castle grounds and opens the letter. */
    suspend fun QueueTask.arianwyn() {
        val elf = Npcs.ARIANWYN
        if (Regicide.progress(player) != Progress.RETURN_TO_LATHAS || Regicide.LETTERS.none { player.inventory.contains(it) }) return
        chatNpc("Are you ${player.username}?", npc = elf, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Yes, that's me.")
        chatNpc("Thank Seren, then not all is lost. It was you who killed King Tyras. Don't deny it, I was watching.", npc = elf, facialExpression = FacialExpression.WORRIED)
        chatNpc("You carry a message from Lord Iorwerth. Hand it to me and learn who you really work for.", npc = elf, facialExpression = FacialExpression.CALM_TALK)
        messageBox("You show the elf the message. His lips move silently and the seal opens.")
        RegicideWorld.showLetter(player)
        while (player.isInterfaceVisible(RegicideWorld.LETTER)) wait(1)
        chatPlayer("I had no idea!", facialExpression = FacialExpression.WORRIED)
        chatNpc("We can still stop this, but only if they suspect nothing. Give the message to King Lathas; he won't see my spell.", npc = elf, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("You want me to spy? What's in it for me?")
        chatNpc("This is no struggle for land or titles. If the gate to Zamorak's world opens, everyone dies. Act normal. We'll be in touch.", npc = elf, facialExpression = FacialExpression.WORRIED)
        Regicide.advance(player, Progress.DELIVER_MESSAGE)
    }
}
