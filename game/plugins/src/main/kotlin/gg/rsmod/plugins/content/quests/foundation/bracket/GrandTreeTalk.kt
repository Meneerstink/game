package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions

/**
 * QUESTS-VOLLEDIG 13: every conversation of The Grand Tree (OSRS Wiki "Transcript:The Grand Tree" of 25-12-2026; order of the scenes from the donor
 * 2009scape kandarin/quest/grandtree). A line is the npc's own, ">" the player's, "#" a message box, "!" the npc in anger.
 */
object GrandTreeTalk {
    private const val KING = Npcs.KING_NARNODE_SHAREEN

    suspend fun QueueTask.play(npc: Int, vararg lines: String) {
        for (line in lines) {
            when (line.first()) {
                '>' -> chatPlayer(line.drop(1), facialExpression = FacialExpression.CALM_TALK)
                '#' -> messageBox(line.drop(1))
                '!' -> chatNpc(line.drop(1), npc = npc, facialExpression = FacialExpression.ANGRY)
                else -> chatNpc(line, npc = npc, facialExpression = FacialExpression.CALM_TALK)
            }
        }
    }

    /** A menu whose picked option the player says ([said] when that differs from the button); the picked number, or -1. */
    private suspend fun QueueTask.pick(vararg options: String, said: Map<String, String> = emptyMap(), silent: String? = null, title: String = "Select an Option"): Int {
        val pick = options(*options, title = title)
        val text = options.getOrNull(pick - 1) ?: return -1
        if (text != silent) chatPlayer(said[text] ?: text, facialExpression = FacialExpression.CALM_TALK)
        return pick
    }

    // ------------------------------------------------------------------------------------------------ King Narnode: the start

    /** The start conversation; the king takes the player down to the roots and back up. */
    suspend fun QueueTask.kingIntro(): Boolean {
        val below = TheGrandTree.underground(player.tile)
        val from = if (below) TheGrandTree.TREE_FLOOR else player.tile
        if (!below) {
            play(KING, "Welcome Traveller. I am King Narnode. It's nice to see an outsider.", ">Hi! It seems to be a busy settlement.", "For now.")
            when (pick("You seem worried, what's up?", "I'll be off now.")) {
                1 -> play(KING, "Traveller, can I speak to you in strictest confidence?", ">Of course sire.", "Not here, follow me.")
                2 -> {
                    play(KING, "Enjoy your stay with us. There are many things to see in my kingdom.")
                    return false
                }
                else -> return false
            }
            TheGrandTree.goBelow(this)
        }
        play(
            KING,
            ">So what is this place?",
            "These, my friend, are the foundations of the stronghold.",
            ">They look like roots to me.",
            "Not just any roots Traveller! These were created by gnome mages eons ago, since then they have grown to become a mighty stronghold!",
            ">Impressive. What exactly is the problem?",
            "In the last two months our tree guardians have reported continuing deterioration of the Grand Tree's health. I've never seen this before! It could be the end for us all!",
            ">You mean the tree is ill?",
            "In effect yes. Would you be willing to help us discover what is happening to the tree?",
        )
        if (player.combatLevel < 50) messageBox("Before starting this quest, be aware that your combat level is lower than the recommended level of 50.")
        if (options("Yes.", "No.", title = "Start The Grand Tree quest?") != 1) {
            play(KING, ">I'm sorry, I don't want to get involved.", "I understand Traveller. Please keep this to yourself.", ">Of course.", "I'll show you the way back up.")
            TheGrandTree.goUp(this, from)
            return false
        }
        play(
            KING,
            ">I'd be happy to help!",
            "Thank Guthix for your arrival!",
            "The first task is to find out what's killing the tree.",
            ">Do you have an idea?",
            "My top tree guardian, Glough, believes it's human sabotage. I'm not so sure! The only way to know for sure is to talk to Hazelmere.",
            ">Who's Hazelmere?",
            "Hazelmere is one of the mages that created the Grand Tree! He is the only one that has survived from that time. Take this bark sample to him, he will be able to help!",
        )
        itemMessageBox("The king shows you a sample of bark.", Items.BARK_SAMPLE)
        play(KING, "The mage only talks in the old tongue, you'll need this.")
        itemMessageBox("The king shows you a translation book.", Items.TRANSLATION_BOOK)
        play(
            KING,
            ">What is it?",
            "It's a translation book, you'll need it to translate what Hazelmere says. Do that carefully! His words are our only hope! You'll find his dwellings high upon a towering hill, on an island east of Yanille.",
        )
        TheGrandTree.give(player, Items.BARK_SAMPLE)
        TheGrandTree.give(player, Items.TRANSLATION_BOOK)
        doubleItemMessageBox("The king hands you the bark sample and the translation book.", Items.BARK_SAMPLE, Items.TRANSLATION_BOOK)
        play(KING, "I'll show you the way back up.")
        TheGrandTree.goUp(this, from)
        return true
    }

    // ------------------------------------------------------------------------------------------------ King Narnode: the steps

    /** Stage 2: what did Hazelmere say? True when the translation is right. */
    suspend fun QueueTask.kingTranslation(): Boolean {
        play(KING, ">Hello again, your highness.", "Hello Traveller, did you speak to Hazelmere?", ">Yes! I managed to find him.", "Do you understand what he said?")
        if (pick("I think so!", "No, I need to go back.") != 1) {
            kingLostItems()
            play(KING, "Time is of the essence Traveller!")
            return false
        }
        play(KING, "So what did he say?")
        if (!translate()) {
            play(
                KING,
                "Wait a minute! That doesn't sound like Hazelmere! Are you sure you translated correctly?",
                ">Erm...I think so.",
                "I'm sorry Traveller but this is no good. The translation must be perfect or the information's no use. Please come back when you know exactly what Hazelmere said.",
            )
            return false
        }
        play(
            KING,
            "Of course! I should've known! Someone must've forged my royal seal. Hazelmere thought I sent him for the Daconia stones!",
            ">What are Daconia stones?",
            "Hazelmere created the Daconia stones. They are a safety measure, in case the tree grew out of control. They're the only thing that can kill the tree.",
            "This is terrible! The stones must be recovered!",
            ">Can I help?",
            "First I must warn the tree guardians. Please, could you tell the chief tree guardian Glough. He lives in a tree house just in front of the Grand Tree.",
            "If he's not there he will be at his girlfriend Anita's place. Meet me back here once you've told him.",
            ">OK! I'll be back soon.",
        )
        return true
    }

    /** The five menus: "None of the above." twice, then the three lines of the scroll. One wrong line and the right ones are no longer offered. */
    private suspend fun QueueTask.translate(): Boolean {
        val none = "None of the above."
        var right = true
        right = pick("King Narnode must be stopped, he is a madman!", "Praise be to the great Zamorak!", "Do you have any bread? I do like bread.", "The time has come to attack!", none, silent = none) == 5 && right
        right = pick("The tree is fine, you have nothing to fear.", "You must come and see me!", "The tree needs watering as there has been drought.", "Grave danger lies ahead, only the bravest will linger.", none, silent = none) == 5 && right
        val runner = "There is no need for haste, just send a runner."
        val act = "You must act now, or we will all die!"
        val shorter = mapOf(runner to "There is no need for haste.", act to "You must act now or we will all die!")
        right =
            if (right) {
                pick("Time is of the essence! We must move quickly.", "A man came to me with the King's seal.", runner, act, none, said = shorter, silent = none) == 2
            } else {
                pick("Time is of the essence! We must move quickly.", runner, "Time passes us by.", act, none, said = shorter, silent = none)
                false
            }
        val milk = "Use a bucket of milk from a scared cow."
        val sacred = mapOf(milk to "Use a bucket of milk from a sacred cow.")
        right =
            if (right) {
                pick("I gave the man Daconia rocks.", "You must use force!", milk, "Take this banana to him, he will understand.", none, said = sacred, silent = none) == 1
            } else {
                pick("Only Adamantite is any use.", "You must use force!", milk, "Take this banana to him, he will understand.", none, said = sacred, silent = none)
                false
            }
        val last = if (right) "And Daconia rocks will kill the tree!" else "The tree will die in five days!"
        return pick("All with be fine on the third night.", "You must wait till the second night.", "Nothing will help us now!", last) == 4 && right
    }

    /** A lost bark sample (stage 1) or translation book is replaced; true when something was handed over. */
    private suspend fun QueueTask.kingLostItems(): Boolean {
        var given = false
        if (TheGrandTree.stage(player) == TheGrandTree.HAZELMERE && !owns(Items.BARK_SAMPLE)) {
            play(KING, ">I've lost the bark sample.", "Here's another sample, hang on to it this time!")
            TheGrandTree.give(player, Items.BARK_SAMPLE)
            itemMessageBox("The King gives you another bark sample.", Items.BARK_SAMPLE)
            given = true
        }
        if (!owns(Items.TRANSLATION_BOOK)) {
            play(KING, ">I've lost the translation book.", "Don't worry, I have more.")
            TheGrandTree.give(player, Items.TRANSLATION_BOOK)
            itemMessageBox("The King gives you another translation book.", Items.TRANSLATION_BOOK)
            given = true
        }
        return given
    }

    /** What the king says at a stage whose step is somebody else's. */
    suspend fun QueueTask.kingWaits(stage: Int) {
        when (stage) {
            TheGrandTree.HAZELMERE -> {
                play(KING, "Traveller, any word from Hazelmere?", ">Not yet.")
                kingLostItems()
                play(KING, "Hazelmere lives on an island just south of the Khazard Fight Arena. Give him the sample and translate his reply.", "I just hope he can help us in our hour of need!")
            }
            TheGrandTree.GLOUGH -> play(KING, "Hello Traveller, did you speak to Glough?", ">Not yet.", "OK. He lives just in front of the Grand Tree. Let me know when you've talked to him.")
            TheGrandTree.PRISONER -> play(KING, "Hello Traveller. If you wish to talk to the prisoner go to the top of the tree, you'll find him there.", ">Thanks.")
            TheGrandTree.ACCUSE ->
                if (!TheGrandTree.toldKing(player)) {
                    play(
                        KING,
                        "Hello Traveller. So, did you speak to the culprit?",
                        ">Yes I did and something's not right!",
                        "What do you mean?",
                        ">The prisoner said he was paid by Glough to get the Daconia stones!",
                        "That's absurd! He's just trying to save himself!",
                        "Since Glough's wife died he's been a little strange. He would never wrongly imprison someone though! Now that the culprit is locked up we can relax. It's sad but I think Glough was right.",
                        "Humans are planning to invade and wipe out the tree gnomes!",
                        ">But why?",
                        "Who knows? You may have to leave soon Traveller! I trust you but the local gnomes are getting paranoid.",
                    )
                    TheGrandTree.tellKing(player)
                } else {
                    play(
                        KING,
                        ">Your highness! I'm concerned about Glough!",
                        "Why? Don't worry about him now the culprit has been caught. I'm sure Glough's resentment of humans will pass with time.",
                        ">I'm not so sure.",
                        "If you're really concerned speak to him.",
                    )
                }
            TheGrandTree.CELL, TheGrandTree.SHIPYARD -> play(KING, "Glough is looking for you! Leave on the glider now before it's too late!")
            TheGrandTree.CHEST_TALK, TheGrandTree.CHEST -> kingRefuses()
            TheGrandTree.DEMON ->
                if (TheGrandTree.TWIGS.any { !owns(it) } && !TheGrandTree.trapdoorOpen(player) && TheGrandTree.placed(player) == 0) {
                    play(KING, "Please Traveller, take my advice and leave!", ">I've lost those twigs you gave me.")
                    if (player.inventory.freeSlotCount < 4) {
                        play(KING, "Hmm. Looks like you can't carry anymore. Put 4 things down and come back to me.")
                    } else {
                        play(KING, "Here take these, I don't see how it will help you though.")
                        giveTwigs()
                    }
                } else if (TheGrandTree.trapdoorOpen(player)) {
                    play(
                        KING,
                        ">Your highness, it's true about Glough I tell you! He's planning to take over Gielinor!",
                        "I'm sorry Traveller but it's just not realistic. How could Glough, even with a gnome army, take over?",
                        ">He plans to make a fleet of warships from the Grand Tree's wood!",
                        "That's enough Traveller! I've no time for make believe. The tree's still dying. I must get to the truth of this!",
                    )
                } else {
                    play(KING, "Please Traveller, take my advice and leave!")
                }
        }
    }

    suspend fun QueueTask.kingAboutCharlie(): Boolean {
        play(
            KING,
            ">Hello, your highness. Have you any news on the Daconia stones?",
            "It's OK Traveller, thanks to Glough! He found a human sneaking around! He had three Daconia rocks on him!",
            ">Wow! That was quick!",
            "Yes Glough really knows what he's doing. The human has been detained until we know who else is involved.",
            "Maybe Glough was right, maybe humans are invading!",
            ">I doubt it, can I speak to the prisoner?",
            "Certainly. He's on the top level of the tree. Be careful, it's a long way down!",
        )
        return true
    }

    suspend fun QueueTask.kingAccusation(): Boolean {
        play(
            KING,
            ">King Narnode, I need to talk!",
            "Traveller, what are you doing here? The stronghold has been put on full alert! It's not safe for you here!",
            ">Your highness, I believe Glough is killing the trees in order to make a mass fleet of warships!",
            "That's an absurd accusation!",
            ">His hatred for humanity is stronger than you know!",
            "!That's enough Traveller, you sound as paranoid as him! Traveller please leave! It's bad enough having one human locked up.",
        )
        return true
    }

    private suspend fun QueueTask.kingRefuses() =
        play(
            KING,
            ">Hello, your highness.",
            "Please Traveller, if the gnomes see me talking to you they'll revolt against me.",
            ">That's crazy!",
            "Glough's scared the whole town, he expects the humans to attack any day. He's even begun to recruit hundreds of gnome soldiers.",
            ">Don't you understand he's creating his own army?!",
            "Please Traveller, leave before it's too late!",
        )

    /** Stage 12: the invasion plans for four odd twigs. */
    suspend fun QueueTask.kingPlans(): Boolean {
        if (!player.inventory.contains(Items.INVASION_PLANS)) {
            kingRefuses()
            return false
        }
        play(
            KING,
            ">Hi, your highness, did you think about what I said?",
            "Look, if you're right about Glough I would have him arrested but there's no reason for me to think he's lying.",
            ">Look, I found this at Glough's home!",
        )
        itemMessageBox("You give the King the invasion plans.", Items.INVASION_PLANS)
        play(
            KING,
            "If these are to be believed then this is terrible!",
            "But it's not proof, any one could have made these. Traveller, I understand your concern, I had guards search Glough's house but they found nothing suspicious, just these odd twigs.",
        )
        if (player.inventory.freeSlotCount < 3) {
            play(KING, "Hmm. Looks like you can't carry anymore. Put ${4 - 1 - player.inventory.freeSlotCount} things down and come back to me.")
            return false
        }
        play(
            KING,
            "On the other hand, if Glough's right about the humans we will need an army of gnomes to protect ourselves. So I've decided to allow Glough to raise a mighty gnome army.",
            "The Grand Tree's still slowly dying, if it is human sabotage we must respond!",
        )
        if (!player.inventory.remove(Items.INVASION_PLANS).hasSucceeded()) return false
        giveTwigs()
        return true
    }

    private suspend fun QueueTask.giveTwigs() {
        TheGrandTree.TWIGS.forEach { TheGrandTree.give(player, it) }
        itemMessageBox("The King has given you some twigs lashed together.", Items.TWIGS)
    }

    /** Stage 14, by the ladder under the tree: the king finally believes it. */
    suspend fun QueueTask.kingConvinced(): Boolean {
        kingLeadsDown()
        play(
            KING,
            "Traveller you're wounded! What happened?",
            ">It's Glough! He set a demon on me!",
            "What?! Glough?! With a demon?!",
            ">Glough has a store of Daconia rocks further up the passage! He's been accessing the roots from a secret passage at his home.",
            "!Never! Not Glough! He's a good gnome at heart!",
            "!Guard!",
        )
        play(Npcs.GNOME_GUARD, "Sire!")
        play(KING, "Go and check out that passage!")
        play(Npcs.GNOME_GUARD, "We found Glough hiding under a horde of Daconia rocks!")
        play(
            KING,
            ">That's what I've been trying to tell you! Glough's been fooling you!",
            "I..I don't know what to say! How could I have been so blind?!",
            "Guard! Call off the military training!",
            "The humans are not attacking!",
        )
        play(Npcs.GNOME_GUARD, "Yes sir!")
        play(
            KING,
            "You have my full apologies Traveller! And my gratitude!",
            "A reward will have to wait though, the tree is still dying! The guards are clearing Glough's rock supply now but there must be more Daconia hidden somewhere in the roots! Help us search, we have little time!",
        )
        return true
    }

    /** Stage 15: the last Daconia rock. */
    suspend fun QueueTask.kingRock(): Boolean {
        kingLeadsDown()
        play(KING, "Traveller, have you managed to find the Daconia?")
        if (!player.inventory.contains(Items.DACONIA_ROCK)) {
            play(KING, ">No sign of it so far.", "The tree will still die if we don't find it! It could be anywhere!", ">Don't worry your highness! We'll find it!")
            return false
        }
        play(KING, ">Is this it?", "Yes! Excellent, well done!")
        itemMessageBox("You give the King the Daconia rock.", Items.DACONIA_ROCK)
        if (!player.inventory.remove(Items.DACONIA_ROCK).hasSucceeded()) return false
        play(
            KING,
            "It's incredible, the tree's health is improving already! I don't know what to say, we owe you so much!",
            "To think Glough had me fooled all along!",
            ">All that matters now is that humans and gnomes can live together in peace!",
            "I'll drink to that!",
            "From now on I vow to make this stronghold a welcoming place for all! I'll grant you access to all our facilities.",
            ">Thanks!",
            ">I think!",
            "It should make your stay here easier. You can use the spirit tree to transport yourself, as well as the gnome glider. I also give you access to our mine.",
            ">Mine?",
            "Very few know of the secret mine under the Grand Tree. If you push on the roots just to my north they will separate and let you pass.",
            ">Strange!",
            "That's magic trees for you!",
            "All the best Traveller and thanks again!",
            ">You too, your highness!",
        )
        return true
    }

    /** Above ground the king first takes the player down to the roots. */
    private suspend fun QueueTask.kingLeadsDown() {
        if (!TheGrandTree.underground(player.tile)) TheGrandTree.goBelow(this)
    }

    // ------------------------------------------------------------------------------------------------ Hazelmere and Glough

    suspend fun QueueTask.hazelmere(): Boolean {
        val npc = Npcs.HAZELMERE
        play(npc, "#The mage starts to speak but all you hear is:", "Blah. Blah, blah, blah, blah...blah!")
        if (!player.inventory.contains(Items.BARK_SAMPLE)) return false
        itemMessageBox("You give the bark sample to Hazelmere.", Items.BARK_SAMPLE)
        play(npc, "#The mage carefully examines the sample.", "Blah, blah...Daconia...blah, blah.", ">Can you write this down and I'll try and translate it?", "Blah, blah?")
        messageBox("You make a writing motion. The mage scribbles something down on a scroll.")
        if (!player.inventory.remove(Items.BARK_SAMPLE).hasSucceeded()) return false
        TheGrandTree.give(player, Items.HAZELMERES_SCROLL)
        itemMessageBox("Hazelmere has given you the scroll.", Items.HAZELMERES_SCROLL)
        return true
    }

    suspend fun QueueTask.hazelmereAgain() {
        play(Npcs.HAZELMERE, "Blah, blah...Daconia...blah, blah.", "#You still can't understand Hazelmere. The mage wrote it down for you on a scroll.")
        if (!owns(Items.HAZELMERES_SCROLL)) TheGrandTree.give(player, Items.HAZELMERES_SCROLL)
    }

    suspend fun QueueTask.gloughNews(): Boolean {
        play(
            Npcs.GLOUGH,
            ">Hello.",
            "#The gnome is munching on a worm hole.",
            "!Can I help human? Can't you see I'm eating?!",
            "#The gnome continues to eat.",
            ">The King asked me to inform you that the Daconia rocks have been taken!",
            "Surely not!",
            ">Apparently a human took them from Hazelmere. Hazelmere believed him; he had the King's seal!",
            "!I should've known! The humans are going to invade!",
            ">Never!",
            "!Your type can't be trusted! I'll take care of this! Go back to the King.",
        )
        return true
    }

    /** Stage 6: Glough has the player locked up. */
    suspend fun QueueTask.gloughAccused(): Boolean {
        play(
            Npcs.GLOUGH,
            ">Glough! I don't know what you're up to but I know you paid Charlie to get those rocks!",
            "!You're a fool human! You have no idea what's going on.",
            ">I know the Grand Tree's dying! And I think you're part of the reason.",
            "!How dare you accuse me! I'm the head tree guardian!",
            "!Guards! Guards!",
        )
        TheGrandTree.arrest(this)
        return true
    }

    suspend fun QueueTask.gloughWaits(stage: Int) {
        val npc = Npcs.GLOUGH
        when (stage) {
            in TheGrandTree.CHARLIES_ORDER..TheGrandTree.CHEST_TALK ->
                play(
                    npc,
                    ">I know what you're up to Glough!",
                    "!You have no idea human!",
                    ">You may be able to make a fleet but the tree gnomes will never follow you into battle against humans.",
                    "!So, you know more than I thought! The gnomes fear humanity more than any other race. I just need to give them a push in the right direction. There's nothing you can do traveller! Leave before it's too late!",
                    ">King Narnode won't allow it!",
                    "!The King's a fool and a coward! He'll bow to me! You'll soon be back in that cage!",
                )
            in TheGrandTree.CHEST..TheGrandTree.DEMON ->
                play(npc, ">I'm going to stop you, Glough!", "!You're becoming quite annoying traveller!", "#Glough is searching his pockets.", "Where are that darn key?", "!Leave human, before I have you put in the cage!")
            else -> gloughBefore()
        }
    }

    suspend fun QueueTask.gloughBefore() =
        play(Npcs.GLOUGH, ">Hello there!", "You shouldn't be here human!", ">What do you mean?", "The Gnome Stronghold is for gnomes alone!", ">Surely not!", "!We don't need your sort round here!")

    suspend fun QueueTask.gloughAfter() =
        play(Npcs.GLOUGH, ">Hello?", "!I warn you now, human: stay out of my affairs!", ">I've stopped you before, Glough, and I'll stop you again!")

    // ------------------------------------------------------------------------------------------------ Charlie and Anita

    suspend fun QueueTask.charliePrisoner(): Boolean {
        play(
            Npcs.CHARLIE,
            ">Tell me. Why would you want to kill the Grand Tree?",
            "What do you mean?!",
            ">Don't tell me, you just happened to be caught carrying Daconia rocks!",
            "All I know is that I did what I was asked.",
            ">I don't understand.",
            "Glough paid me to go to this gnome on a hill. I gave the gnome a seal and he gave me some rocks to give to Glough.",
            "I've been doing it for weeks, this time though Glough locked me up here! I just don't understand it.",
            ">Sounds like Glough is hiding something!",
            "I don't know what he's up to. If you want to find out you'd better search his home.",
            ">Okay. Thanks Charlie.",
            "Good luck!",
        )
        return true
    }

    /** Stage 7, behind bars: the password, then the king lets the player out. */
    suspend fun QueueTask.charlieCell(): Boolean {
        play(
            Npcs.CHARLIE,
            "So they got you as well?",
            ">It's Glough! He's trying to cover something up.",
            "I shouldn't tell you this adventurer. But if you want to get to the bottom of this you should go and talk to the Karamja Shipyard foreman.",
            ">Why?",
            "Glough sent me to Karamja to meet him. I delivered a large amount of gold. For what? I don't know. He may be able to tell you what Glough's up to. That's if you can get out of here. You'll find him in the Karamja Shipyard, east of Shilo Village.",
            "Be careful! If he discovers you're not working for Glough, there'll be trouble! The sea men use the password Ka-Lu-Min.",
            ">Thanks Charlie!",
        )
        TheGrandTree.release(this) {
            play(KING, "Traveller please accept my apologies! Glough had no right to arrest you! I just think he's scared of humans. Let me get you out of there.")
        }
        play(
            KING,
            ">I don't think you can trust Glough, your highness. He seems to have an unnatural hatred for humans.",
            "I know he can be a bit extreme at times. But he's the best tree guardian I have, he has made the gnomes paranoid about humans though.",
            "I'm afraid Glough has placed guards on the front gate to stop you escaping! Let my glider pilot fly you away until things calm down around here.",
            ">Well, OK.",
            "I'm sorry again Traveller!",
        )
        return true
    }

    /** Stage 10 (or 9): where Glough's chest key is. */
    suspend fun QueueTask.charlieKey(): Boolean {
        play(
            Npcs.CHARLIE,
            ">How are you doing Charlie?",
            "I've been better.",
            ">Glough has some plan to rule Gielinor!",
            "I wouldn't put it past him, the Gnome's crazy!",
            ">I need some proof to convince the King.",
            "Hmm... you could be in luck! Before Glough had me locked up I heard him mention that he'd left his chest key at his girlfriend's house. She lives just west of the toad swamp.",
            ">Okay, I'll see what I can find.",
        )
        return true
    }

    suspend fun QueueTask.charlieWaits(stage: Int) {
        when (stage) {
            TheGrandTree.ACCUSE -> play(Npcs.CHARLIE, ">Hello Charlie.", "Hello adventurer. Have you figured out what's going on?", ">No idea.", "To get to the bottom of this you'll need to search Glough's home.")
            TheGrandTree.SHIPYARD ->
                play(
                    Npcs.CHARLIE,
                    ">I can't figure this out Charlie!",
                    "Go and see the foreman in the Karamja jungle, there's a shipyard there, you might find some clues. Don't forget the password is Ka-Lu-Min; if they realise that you're not working for Glough there'll be trouble!",
                )
            TheGrandTree.PLANS ->
                play(
                    Npcs.CHARLIE,
                    ">You were right! I searched Glough's chest and found some invasion plans!",
                    "Go to the king and tell him! Finally you have proof. Surely King Narnode will believe you now and set me free!",
                    ">Hold tight Charlie!",
                    "I'm not going anywhere!",
                )
            else -> player.message("The prisoner is in no mood to talk.")
        }
    }

    suspend fun QueueTask.anita() {
        val npc = Npcs.ANITA
        if (owns(Items.GLOUGHS_KEY)) {
            play(npc, "Have you taken that key to Glough yet?", ">No, I'm still carrying it around.", "Oh. Please take it to Glough!")
            return
        }
        play(npc, ">Hello there.", "Oh hello, I've seen you with the King.", ">Yes, I'm helping him with a problem.", "You must know my boyfriend Glough then?", ">Indeed!", "Could you do me a favour?")
        if (pick("I suppose so.", "No, I'm busy.") != 1) return
        play(npc, "Please give this key to Glough, he left it here last night.")
        TheGrandTree.give(player, Items.GLOUGHS_KEY)
        itemMessageBox("Anita gives you a key.", Items.GLOUGHS_KEY)
        play(npc, "Thanks a lot.", ">No... thank you!")
    }

    // ------------------------------------------------------------------------------------------------ the way to Karamja

    /** Errdo at the top of the tree; true when he may take off. */
    suspend fun QueueTask.errdoFlight(): Boolean {
        val npc = Npcs.CAPTAIN_ERRDO
        play(npc, "Hi, the King said that you need to leave?", ">Apparently humans are invading!", "I find that hard to believe! I have lots of human friends.", ">I don't understand it either!", "So where to?")
        if (pick("Take me to Karamja please!", "Not anywhere for now!", said = mapOf("Take me to Karamja please!" to "Take me to Karamja please.")) != 1) {
            play(npc, "Okay. I'll be here for when you're ready.")
            return false
        }
        play(npc, "Okay, you're the boss! Hold on tight, it'll be a rough ride.")
        return true
    }

    suspend fun QueueTask.errdoCrash() =
        play(
            Npcs.CAPTAIN_ERRDO,
            "Sorry about that.",
            "That turbulence over the Karamja Volcano was a bit unexpected, and the area round here isn't well suited for emergency landing.",
            "Still! we're still alive that's the main thing. Are you okay?",
            ">I'm fine, I can't say the same for your glider!",
            "I don't think I can fix this. Looks like we'll be heading back by foot. I might see if I can find Penwie while I'm here, I believe he's charting the area.",
            ">Where's the shipyard from here?",
            "I think I saw some buildings on the coast east of here while we were crashing. I'd have a look there.",
            "Take care adventurer!",
            ">Take care little man.",
        )

    suspend fun QueueTask.errdoAgain() =
        play(Npcs.CAPTAIN_ERRDO, ">Where's the shipyard from here?", "It's east of here. I think I saw some buildings on the coast while we were crashing...")

    enum class Gate { OPEN, SHUT, FIGHT }

    /** The worker at the shipyard gate. */
    suspend fun QueueTask.shipyardGate(): Gate {
        val npc = Npcs.SHIPYARD_WORKER_675
        play(npc, "Hey you! What are you up to?", ">I'm trying to open the gate!", "I can see that! Why?")
        when (pick("I'm from the Ministry of Health and Safety.", "Glough sent me.", "I'm just looking around.")) {
            1 -> play(npc, "Never 'erd of 'em.", ">You will respect my authority!", "!Get out of here before I give you a beating!")
            2 -> {
                play(npc, "Hmm...really? What for?", ">You're wasting my time! Take me to your superior!", "OK. Password.")
                val first = pick("Ka.", "Ko.", "Ke.")
                val second = pick("Lo.", "Lu.", "Le.")
                val third = pick("Mon.", "Min.", "Men.")
                if (first < 0 || second < 0 || third < 0) return Gate.SHUT
                if (first == 1 && second == 2 && third == 2) {
                    play(npc, "Sorry to have kept you.")
                    return Gate.OPEN
                }
                play(npc, "!You have no idea!")
                return Gate.FIGHT
            }
            3 ->
                play(
                    npc,
                    "!This ain't a museum! Leave now!",
                    ">I'll leave when I choose!",
                    "Well you're not on the list so you're not coming in. Go away.",
                    ">Well I'll just stand here then until you let me in.",
                    "You do that!",
                    ">I will!",
                    "Yeah?",
                    ">Yeah!",
                    "....",
                    ">...",
                    ">So are you going to let me in then?",
                    "No.",
                    ">...",
                    "....",
                    ">You bored yet?",
                    "No. I can stand here all day.",
                    ">...",
                    "....",
                    ">Alright you win. I'll find another way in.",
                    "No you won't.",
                    ">Yes I will.",
                    "I'm not starting that again. Maybe if I ignore you you'll go away...",
                )
        }
        return Gate.SHUT
    }

    /** The fifteen small talks of the shipyard workers. */
    val WORKERS: List<List<String>> =
        listOf(
            listOf(">Hello.", ">Quite a few ships you're building!", "This is just the start! The completed fleet will be awesome!"),
            listOf(">Hello.", "No time to talk we've a fleet to build!"),
            listOf(">Hello.", "Hello matey!", ">How are you?", "Tired!", ">You shouldn't work so hard!"),
            listOf(">Hello.", ">Quite an impressive set up!", "It needs to be. There's no other way to build a fleet of this size!"),
            listOf(">Hello.", "Hello there. I haven't seen you before.", ">I'm new!", "Well it's hard work, but the pay is good."),
            listOf(">Hello!", ">How are you?", "Too busy to waste time gossiping!", ">Touchy!"),
            listOf(">Hello.", ">Looks like hard work.", "I like to keep busy."),
            listOf(">Hello!", ">So where are you sailing?", "What do you mean?", ">Don't worry, just kidding!"),
            listOf(">Hello!", "Hello there, are you too lazy to work as well?", ">Something like that.", "I'm just sun bathing!"),
            listOf(">Hello!", "No time to talk we've a fleet to build!"),
            listOf(">Hello!", ">What are you building?", "Are you serious?", ">Of course not! You're obviously building a boat."),
            listOf(">Hello!", "I'm getting tired of this!", ">What?", "Breaking my back for pennies! It's just not on!"),
            listOf(">Hello!", "What do you want?", ">Is that any way to talk to your new superior?", "Oh, I'm sorry, I didn't realise!"),
            listOf(">Hello!", "Ouch!", ">What's wrong?!", "I cut my finger!", "Do you have a bandage?", ">I'm afraid not.", "That's ok, I'll use my shirt."),
            listOf(">Hello!", "Can I help you?", ">I'm just looking around.", "Well there's plenty of work to be done, so if you don't mind...", ">Of course. Sorry to have disturbed you."),
        )

    suspend fun QueueTask.shipyardWorker(npc: Int) = play(npc, *WORKERS[player.world.random(WORKERS.indices)].toTypedArray())

    /** The foreman's questions; true when the player holds the lumber order. */
    suspend fun QueueTask.foreman(): Boolean {
        val npc = Npcs.FOREMAN
        if (owns(Items.LUMBER_ORDER)) {
            messageBox("The foreman is too busy to talk.")
            return true
        }
        if (!TheGrandTree.inOffice(player.tile)) {
            play(npc, ">Hello, are you in charge?", "That's right, and you are...?", ">Glough sent me to check on how you are doing.", "Right. Glough sent a human?", ">His gnomes are busy.", "Hmm...in that case we'd better go to my office. Follow me.")
            TheGrandTree.toOffice(this)
        }
        play(npc, "Tell me again why you're here.", ">Er...Glough sent me?", "By the way how is Glough? Still with his wife?")
        when (pick("Yes, they're getting on great.", "Always arguing as usual!", "Sadly his wife is no longer with us!")) {
            3 -> play(npc, "Right answer. I have to watch for imposters. What's Glough's favourite dish?")
            1, 2 -> return imposter("!Really? That's odd, considering she died last year. Die imposter!")
            else -> return false
        }
        when (pick("He loves tangled toads legs.", "He loves worm holes.", "He loves choc bombs.")) {
            2 -> play(npc, "OK. Just one more. What's the name of his new girlfriend?")
            1, 3 -> return imposter("!Our survey said.... Bzzzzzz! Wrong answer!")
            else -> return false
        }
        when (pick("Anita.", "Alia.", "Elena.")) {
            1 -> Unit
            2, 3 -> return imposter("!You almost had me fooled! Die imposter!")
            else -> return false
        }
        play(
            npc,
            "Well, well, you do know Glough. Sorry for the interrogation but I'm sure you understand.",
            ">Of course, security is paramount.",
            "As you can see things are going well.",
            ">Indeed.",
            "When I was asked to build a fleet large enough to invade Port Sarim and carry 300 gnome troops I said: 'If anyone can, I can.'",
            ">That's a lot of troops!",
            "True but if the gnomes are really going to take over Gielinor they'll need at least that.",
            ">Take over?",
            "Of course, why else would Glough want 30 battleships? Between you and me I don't think he stands a chance.",
            ">No?",
            "I mean, for the kind of battleships Glough's ordered I'll need tons and tons of lumber! Still, if he says he can supply the wood I'm sure he can! Anyway, here's the order for the lumber.",
        )
        TheGrandTree.give(player, Items.LUMBER_ORDER)
        itemMessageBox("The foreman has given you the lumber order.", Items.LUMBER_ORDER)
        play(npc, ">OK. I'll head off and give this order to Glough.")
        return true
    }

    private suspend fun QueueTask.imposter(line: String): Boolean {
        play(Npcs.FOREMAN, line)
        TheGrandTree.foremanAttacks(player)
        return false
    }

    // ------------------------------------------------------------------------------------------------ the gate of the stronghold

    /** A guard stops the player who wants to leave (stage 8) or come back in (until Glough falls). */
    suspend fun QueueTask.guardLeaving() =
        play(
            Npcs.GNOME_GUARD,
            "!Halt, human!",
            ">What?, why?",
            "By order of the head tree guardian! You can not leave!",
            ">That's crazy! Why?!",
            "Humans are planning to attack our stronghold. You could be a spy!",
            ">That's ridiculous!",
            "Maybe, but that's the orders, I'm sorry.",
        )

    suspend fun QueueTask.guardEntering() =
        play(Npcs.GNOME_GUARD, "I'm afraid that we have orders not to let you in.", ">Orders from who?", "The head tree guardian, he say's you're a spy!", ">Glough!", "I'm sorry but you'll have to leave.")

    /** Femi smuggles the player in (for free: nobody here ever refused to help her with her boxes). */
    suspend fun QueueTask.femi() {
        val npc = Npcs.FEMI
        play(
            npc,
            ">I can't believe they won't let me in!",
            "I don't believe all this rubbish about an invasion. If mankind wanted to, they could have invaded before now.",
            ">I really need to see King Narnode. Could you help sneak me in?",
            "Well, as you helped me I suppose I could. We'll have to be careful. If I get caught I'll be in the cage!",
            ">OK, what should I do?",
            "Jump in the back of the cart. It's a food delivery, we should be fine",
        )
        TheGrandTree.smuggle(this)
        play(npc, "Okay, traveller, you'd better get going.", ">Thanks again!", "That's okay, all the best.")
    }

    // ------------------------------------------------------------------------------------------------ Glough's pet

    suspend fun QueueTask.gloughTrap() =
        play(
            Npcs.GLOUGH,
            ">Glough?",
            "!You really are becoming a headache! Well, at least now you can die knowing you were right, it will save me having to hunt you down like all the other human filth of Gielinor!",
            ">You're crazy, Glough!",
            "!Bah! Well, soon you'll see, the gnomes are ready to fight, in three weeks this tree will be dead wood, in ten weeks it will be 30 battleships! Finally we will rid the world of the disease called humanity!",
            ">What makes you think I'll let you get away with it?",
            "!Fool... meet my little friend!",
        )

    private fun QueueTask.owns(item: Int): Boolean = Possessions.owns(player, setOf(item))
}
