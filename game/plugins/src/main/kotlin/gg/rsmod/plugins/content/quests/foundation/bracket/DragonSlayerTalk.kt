package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.pvp.DangerWarning
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards

/** QUESTS-VOLLEDIG/18: the conversations of [DragonSlayer] (donors Darkan quests/dragonslayer, 2009scape varrock/quest/dragonslayer). */
object DragonSlayerTalk {
    private const val FADE_IN = 115
    private const val FADE_OUT = 170

    private suspend fun QueueTask.me(vararg lines: String, mood: FacialExpression = FacialExpression.CALM_TALK) = chatPlayer(*lines, facialExpression = mood)

    private suspend fun QueueTask.say(npc: Int, vararg lines: String, mood: FacialExpression = FacialExpression.CALM_TALK) =
        chatNpc(*lines, npc = npc, facialExpression = mood)

    // ------------------------------------------------------------------------------------------------ the Guildmaster

    private const val GM = Npcs.GUILDMASTER

    suspend fun QueueTask.guildmasterStart(): Boolean {
        me("Can I have a quest?")
        say(GM, "Aha! Yes! A mighty and perilous quest fit only for the", "most powerful champions! And, at the end of it, you", "will earn the right to wear the legendary rune", "platebody!", mood = FacialExpression.HAPPY)
        if (options("So, what is this quest?", "Maybe later.", title = "Start Dragon Slayer?") != 1) {
            me("On second thoughts, maybe later.")
            say(GM, "Very well. Return when you are ready.")
            return false
        }
        me("So, what is this quest?")
        say(GM, "You'll have to speak to Oziach, the maker of rune", "armour. He sets the quests that champions must", "complete in order to wear it.")
        say(GM, "Oziach lives in a hut, by the cliffs to the west of", "Edgeville. He can be a little... odd... sometimes, though.")
        return true
    }

    suspend fun QueueTask.guildmasterWaits() {
        me("Can I have a quest?")
        say(GM, "You're already on a quest for me, if I recall correctly.", "Have you talked to Oziach yet?")
        me("No, not yet.")
        say(GM, "Well, he's the only one who can grant you the right to", "wear rune platemail. He lives in a hut, by the cliffs", "west of Edgeville.")
        me("Okay, I'll go and talk to him.")
        with(DragonSlayer) { offerClue() }
    }

    /** Step 2: true once the player has asked about all six subjects. */
    suspend fun QueueTask.guildmasterBriefing(): Boolean {
        if ((0..5).none { DragonSlayer.knowsTopic(player, it) }) {
            me("I talked to Oziach and he gave me a quest.")
            say(GM, "Oh? What did he tell you to do?")
            me("Defeat the dragon of Crandor.")
            say(GM, "The dragon of Crandor?", mood = FacialExpression.SHOCK)
            me("Um, yes...")
            say(GM, "Goodness, he hasn't given you an easy job, has he?", mood = FacialExpression.WORRIED)
            me("What's so special about this dragon?")
            say(GM, "Thirty years ago, Crandor was a thriving community", "with a great tradition of mages and adventurers. Many", "Crandorians even earned the right to be part of the", "Champions' Guild!")
            say(GM, "One of their adventurers went too far, however. He", "descended into the volcano in the centre of Crandor", "and woke the dragon Elvarg.")
            say(GM, "He must have fought valiantly against the dragon", "because they say that, to this day, she has a scar down", "her side, but the dragon still won the fight.")
            say(GM, "She emerged and laid waste to the whole of Crandor", "with her fire breath! Some refugees managed to escape", "in fishing boats.", mood = FacialExpression.SAD)
            say(GM, "They landed on the coast, north of Rimmington, and", "set up camp, but the dragon followed them and burned", "the camp to the ground.", mood = FacialExpression.SAD)
            say(GM, "Out of all of the people of Crandor there were only", "three survivors: a trio of wizards who used magic to", "escape. Their names were Thalzar, Lozar and Melzar.")
        }
        say(GM, "If you're serious about taking on Elvarg, first you'll", "need to get to Crandor. The island is surrounded by", "dangerous reefs, so you'll need a ship capable of", "getting through them and a map to show you the way.")
        say(GM, "When you reach Crandor, you'll also need some kind", "of protection against the dragon's breath.")
        topics()
        return DragonSlayer.fullyBriefed(player)
    }

    suspend fun QueueTask.guildmasterAgain() {
        me("About my quest to kill the dragon...")
        topics()
        with(DragonSlayer) { offerClue() }
    }

    suspend fun QueueTask.guildmasterDone() {
        me("I killed the dragon!", mood = FacialExpression.HAPPY)
        say(GM, "Really? That's amazing! You are a true hero. There's", "no way that Oziach can refuse to sell you rune", "platemail now. You should tell him at once!", mood = FacialExpression.HAPPY)
        with(DragonSlayer) { offerClue() }
    }

    private const val ROUTE = 0
    private const val THALZAR = 1
    private const val LOZAR = 2
    private const val MELZAR = 3
    private const val SHIP = 4
    private const val BREATH = 5

    private suspend fun QueueTask.topics() {
        while (!terminated) {
            val choices = mutableListOf<Pair<Int, String>>()
            if (!DragonSlayer.knowsTopic(player, ROUTE)) {
                choices += ROUTE to "How can I find the route to Crandor?"
            } else {
                choices += MELZAR to "Where is Melzar's map piece?"
                choices += THALZAR to "Where is Thalzar's map piece?"
                choices += LOZAR to "Where is Lozar's map piece?"
            }
            choices += SHIP to "Where can I find the right ship?"
            choices += BREATH to "How can I protect myself from the dragon's breath?"
            choices += -1 to "Okay, I'll get going!"
            // What has not been asked yet comes first, so nobody searches the menu for the last subject.
            val ordered = choices.sortedBy { if (it.first < 0) 2 else if (DragonSlayer.knowsTopic(player, it.first)) 1 else 0 }
            val (topic, line) = ordered.getOrNull(options(*ordered.map { it.second }.toTypedArray()) - 1) ?: return
            me(line)
            when (topic) {
                ROUTE -> {
                    say(GM, "Only one map exists that shows the route through the", "reefs of Crandor. That map was split into three pieces", "by Melzar, Thalzar and Lozar, the wizards who escaped", "from the dragon. Each of them took one piece.")
                }
                THALZAR -> {
                    say(GM, "Thalzar was the most paranoid of the three wizards. He", "hid his map piece and took the secret of its location", "to his grave.")
                    say(GM, "I don't think you'd be able to find out where it is by", "ordinary means. You'll need to talk to the Oracle on", "Ice Mountain.")
                }
                LOZAR -> {
                    say(GM, "A few weeks ago, I'd have told you to speak to Lozar", "herself, in her house across the river from Lumbridge.")
                    say(GM, "Unfortunately, goblin raiders killed her and stole", "everything. One of the goblins from the Goblin Village", "probably has the map piece now.", mood = FacialExpression.SAD)
                }
                MELZAR -> {
                    say(GM, "Melzar built a castle on the site of the Crandorian", "refugee camp, north of Rimmington. He's locked himself", "in there and no one's seen him for years.")
                    say(GM, "The inside of his castle is like a maze, and is populated", "by undead monsters. Maybe, if you could get all the", "way through the maze, you could find his piece of", "the map.")
                    if (!player.inventory.contains(Items.MAZE_KEY)) {
                        if (player.inventory.freeSlotCount < 1) {
                            say(GM, "I'd give you the key to Melzar's Maze, but you have", "no room for it. Come back when you do.")
                            continue
                        }
                        say(GM, "Adventurers sometimes go in there to prove themselves,", "so I can give you this key to Melzar's Maze.")
                        FoundationRewards.grant(player, Items.MAZE_KEY, 1)
                        itemMessageBox("The Guildmaster hands you a key.", item = Items.MAZE_KEY)
                    }
                }
                SHIP -> {
                    say(GM, "Even if you find the right route, only a ship made to", "the old Crandorian design would be able to navigate", "through the reefs to the island.")
                    say(GM, "If there's still one in existence, it's probably in", "Port Sarim. Then, of course, you'll need to find a", "captain willing to sail to Crandor, and I'm not sure", "where you'd find one of them!")
                }
                BREATH -> {
                    say(GM, "That part shouldn't be too difficult, actually. I believe", "the Duke of Lumbridge has a special shield in his", "armoury that is enchanted against dragon's breath.")
                }
                else -> return
            }
            DragonSlayer.hearTopic(player, topic)
            // Step 2 ends with the last subject: no searching the menu for the way out.
            if (DragonSlayer.stage(player) == DragonSlayer.GUILDMASTER && DragonSlayer.fullyBriefed(player)) {
                me("Okay, I'll get going!", mood = FacialExpression.HAPPY)
                return
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ Oziach

    private const val OZ = Npcs.OZIACH

    suspend fun QueueTask.oziachTask(): Boolean {
        me("Good day to you.")
        say(OZ, "Aye, 'tis a fair day, my friend.")
        when (options("Can you sell me a rune platebody?", "I'm not your friend.", "Yes, it's a very nice day.")) {
            1 -> Unit
            2 -> {
                me("I'm not your friend.")
                say(OZ, "I'm surprised if you're anyone's friend with those kind", "of manners.", mood = FacialExpression.ANNOYED)
                return false
            }
            else -> {
                me("Yes, it's a very nice day.")
                say(OZ, "Aye, may the gods walk by yer side. Now leave me", "alone.")
                return false
            }
        }
        me("Can you sell me a rune platebody?")
        say(OZ, "So, how does thee know I 'ave some?")
        val told = options("The Guildmaster of the Champions' Guild told me.", "I am a master detective.")
        if (told == 1) {
            me("The Guildmaster of the Champions' Guild told me.")
            say(OZ, "Yes, I suppose he would, wouldn't he? He's always", "sending you fancy-pants 'heroes' up to bother me.", "Telling me I'll give them a quest or sommat like that.", mood = FacialExpression.ANNOYED)
        } else {
            me("I am a master detective.")
            say(OZ, "Well, however you found out about it...")
        }
        say(OZ, "Well, I'm not going to let just anyone wear my rune", "platemail. It's only for heroes. So leave me alone.", mood = FacialExpression.ANNOYED)
        if (options("I thought you were going to give me a quest.", "That's a pity. I'm not a hero.") != 1) {
            me("That's a pity. I'm not a hero.")
            say(OZ, "Aye, I ken tell!")
            return false
        }
        me("I thought you were going to give me a quest.")
        say(OZ, "*sigh* All right, I'll give ye a quest. I'll let ye wear", "my rune platemail if ye...")
        say(OZ, "Slay the dragon of Crandor!", mood = FacialExpression.ANGRY)
        if (options("A dragon, that sounds like fun.", "I don't think I'm up to dragon-killing yet.") != 1) {
            me("I may be a champion, but I don't think I'm up to", "dragon-killing yet.", mood = FacialExpression.WORRIED)
            say(OZ, "Yes, I can understand that. Yer a coward.")
            return false
        }
        me("A dragon, that sounds like fun.", mood = FacialExpression.HAPPY)
        say(OZ, "Hah, yes, you are a typical reckless adventurer, aren't", "you? Now go kill the dragon and get out of my face.")
        me("But how can I defeat the dragon?")
        say(OZ, "Go talk to the Guildmaster in the Champions' Guild.", "He'll help ye out if yer so keen on doing a quest. I'm", "not going to be handholding any adventurers.")
        return true
    }

    suspend fun QueueTask.oziachWaits() {
        me("Good day to you.")
        say(OZ, "Have ye slayed that dragon yet?")
        me("Um... no.")
        say(OZ, "Be off with ye then.")
        with(DragonSlayer) { offerClue() }
    }

    suspend fun QueueTask.oziachReport(): Boolean {
        me("Good day to you.")
        say(OZ, "Have ye slayed that dragon yet?")
        // An account that beat Elvarg before 27-12-2026 never got her head.
        me(if (player.inventory.contains(Items.ELVARGS_HEAD)) "Yes, I have her head here." else "Yes, Elvarg is dead.", mood = FacialExpression.HAPPY)
        say(OZ, "You actually did it?", mood = FacialExpression.SHOCK)
        say(OZ, "I underestimated ye, adventurer. I apologise. Yer a true", "hero, and I'd be happy to sell ye rune platebodies.", mood = FacialExpression.HAPPY)
        return true
    }

    // ------------------------------------------------------------------------------------------------ the map pieces

    suspend fun QueueTask.oracle() {
        val npc = Npcs.ORACLE
        me("I seek a piece of the map to the island of Crandor.")
        say(npc, "The map's behind a door below,", "but entering is rather tough.", "This is what you need to know:", "you must use the following stuff.")
        say(npc, "First, a drink used by a mage.", "Next, some worm string, changed to sheet.", "Then, a small crustacean cage.", "Last, a bowl that's not seen heat.")
        DragonSlayer.oracleAnswered(player)
        me("A wizard's mind bomb, silk, a lobster pot and an unfired", "bowl. I should use them all on the magic door in the", "Dwarven Mine.", mood = FacialExpression.THINKING)
        with(DragonSlayer) { offerClue() }
    }

    suspend fun QueueTask.wormbrain() {
        val npc = Npcs.WORMBRAIN
        say(npc, "Whut you want?", mood = FacialExpression.ANNOYED)
        me("I believe you've got a piece of a map that I need.")
        say(npc, "So? Why should I be giving it to you? What you do", "for Wormbrain?")
        when (
            options(
                "I suppose I could pay you for the map piece...",
                "I'll let you live. I could just kill you.",
                "Where did you get the map piece from?",
                "I'm not going to do anything for you. Forget it.",
            )
        ) {
            1 -> {
                me("I suppose I could pay you for the map piece. Say, 500", "coins?")
                say(npc, "Me not stoopid, it worth at least 10,000 coins!", mood = FacialExpression.ANGRY)
                if (options("Alright then, 10,000 it is.", "You must be joking! Forget it.") != 1) {
                    me("You must be joking! Forget it.")
                    say(npc, "Fine, you not get map piece.")
                    return
                }
                me("Alright then, 10,000 it is.")
                if (player.inventory.getItemCount(Items.COINS_995) < DragonSlayer.WORMBRAIN_PRICE) {
                    me("Darn, I don't have that.", mood = FacialExpression.SAD)
                    say(npc, "No map for you!")
                    return
                }
                if (!DragonSlayer.buyFromWormbrain(player)) return
                itemMessageBox("You buy the map piece from Wormbrain.", item = DragonSlayer.LOZAR_PIECE)
                say(npc, "Fank you very much! Now me can bribe da guards,", "hehehe.", mood = FacialExpression.HAPPY)
                with(DragonSlayer) { offerClue() }
            }
            2 -> {
                me("I'll let you live. I could just kill you.", mood = FacialExpression.ANGRY)
                say(npc, "Ha! Me in here and you out dere. You not get map", "piece.", mood = FacialExpression.LAUGHING)
            }
            3 -> {
                me("Where did you get the map piece from?")
                say(npc, "We rob house of stupid wizard. She very old, not put", "up much fight at all. Hahaha!", mood = FacialExpression.LAUGHING)
                me("Uh... Hahaha.", mood = FacialExpression.WORRIED)
                say(npc, "Her house full of pictures of a city on island and old", "pictures of people. Me not recognise island. Me find", "map piece. Me not know what it is, but it in locked box", "so me figure it important.")
                say(npc, "But, by the time me get box open, other goblins gone.", "Then me not run fast enough and guards catch me. But", "now you want map piece so must be special! What do", "for me to get it?")
            }
            4 -> {
                me("I'm not going to do anything for you. Forget it.")
                say(npc, "Be dat way then.", mood = FacialExpression.ANGRY)
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the ship and her crew

    suspend fun QueueTask.klarense() {
        val npc = Npcs.KLARENSE
        if (!DragonSlayer.gathering(player)) {
            say(npc, "The Lady Lumbridge is for sale, in case you're interested.")
            if (DragonSlayer.reachedCrandor(player)) say(npc, "It's a miracle! She washed up back over here. She has", "a hole in her hull again, though.", mood = FacialExpression.SHOCK) else me("No, thank you.")
            return
        }
        if (DragonSlayer.shipMended(player) && DragonSlayer.ownsShip(player)) {
            say(npc, "Hello, captain! Here to take your new ship for a spin?", mood = FacialExpression.HAPPY)
            me("Yes, I will be headed to Crandor soon.")
            with(DragonSlayer) { offerClue() }
            return
        }
        if (DragonSlayer.ownsShip(player)) {
            say(npc, "Hello, captain! Here to inspect your new ship? Just a", "little work and she'll be seaworthy again.", mood = FacialExpression.HAPPY)
            me("So, what needs fixing on this ship?")
            say(npc, "Well, the big gaping hole in the hold is the main", "problem. You'll need a few planks, hammered in with", "steel nails.")
            return
        }
        say(npc, "So, are you interested in buying a ship? Now, I'll be", "straight with you: she's not quite seaworthy right now,", "but give her a bit of work and she'll be the nippiest", "ship this side of Port Khazard.")
        while (!terminated) {
            when (
                options(
                    "I'd like to buy her.",
                    "Would you take me to Crandor when she's ready?",
                    "Why is she damaged?",
                    "Do you know when she will be seaworthy?",
                    "Ah well, never mind.",
                )
            ) {
                1 -> {
                    me("I'd like to buy her.")
                    say(npc, "Of course! I'm sure the work needed to do on it wouldn't", "be too expensive. How does 2,000 coins sound? I'll even", "throw in my cabin boy, Jenkins, for free!", mood = FacialExpression.HAPPY)
                    if (options("Yep, sounds good.", "I'm not paying that much for a broken boat!") != 1) {
                        me("I'm not paying that much for a broken boat!")
                        say(npc, "That's fair enough, I suppose.")
                        return
                    }
                    if (player.inventory.getItemCount(Items.COINS_995) < DragonSlayer.SHIP_PRICE) {
                        me("...Except I don't have that much money on me.", mood = FacialExpression.SAD)
                        say(npc, "That's too bad...")
                        return
                    }
                    me("Yep, sounds good.")
                    if (!DragonSlayer.buyShip(player)) return
                    say(npc, "Okey dokey, she's all yours!", mood = FacialExpression.HAPPY)
                    return
                }
                2 -> {
                    me("Would you take me to Crandor when she's ready?")
                    say(npc, "Crandor? You're joking, right?", mood = FacialExpression.SHOCK)
                    me("No. I want to go to Crandor.")
                    say(npc, "Then you must be crazy. That island is surrounded by", "reefs that would rip this ship to shreds. Even if you", "found a map, you'd need an experienced captain.")
                    say(npc, "And even if I could get to it, there's no way I'm going", "any closer to that dragon than I have to. They say it", "can destroy whole ships with one bite.", mood = FacialExpression.WORRIED)
                }
                3 -> {
                    me("Why is she damaged?")
                    say(npc, "Oh, there was no particular accident. It's just years of", "wear and tear. The Lady Lumbridge is an old Crandorian", "fishing ship - the last one of her kind, as far as I", "know.")
                    say(npc, "She happened to be somewhere else when Crandor was", "destroyed, and she's had several owners since then. Not", "all of them looked after her too well, but once she's", "patched up, she'll be good as new!")
                }
                4 -> {
                    me("Do you know when she will be seaworthy?")
                    say(npc, "No, not really. Port Sarim's shipbuilders aren't very", "efficient, so it could be quite a while.")
                }
                else -> {
                    me("Ah well, never mind.")
                    return
                }
            }
        }
    }

    suspend fun QueueTask.jenkins() {
        val npc = Npcs.CABIN_BOY_JENKINS
        if (DragonSlayer.reachedCrandor(player)) {
            say(npc, "You are the worst captain ever! I could have died!", mood = FacialExpression.ANGRY)
            me("But you didn't...")
            say(npc, "Aye, I didn't.", mood = FacialExpression.ANNOYED)
            return
        }
        val mine = DragonSlayer.ownsShip(player)
        say(npc, if (mine) "Ahoy! What d'ye think of yer ship then?" else "Ahoy! What d'ye think of the ship then?", mood = FacialExpression.HAPPY)
        if (options("I'd like to inspect her some more.", "Can you sail this ship to Crandor?") != 2) {
            me("I'd like to inspect her some more.")
            say(npc, "Aye.")
            return
        }
        me("Can you sail this ship to Crandor?")
        if (DragonSlayer.nedWaits(player)) {
            say(npc, "Not me, sir! I'm just an 'umble cabin boy. You'll need", "to talk to Cap'n Ned.")
            return
        }
        say(npc, "Not me, sir! I'm just an 'umble cabin boy. You'll need", "a proper cap'n.")
        me("Where can I find a captain?")
        say(npc, "The cap'ns round 'ere seem to be a mite scared of", "Crandor. I ask 'em why and they just say it was afore", "my time, but there is one cap'n I reckon might 'elp.")
        say(npc, "I 'eard there's a retired 'un who lives in Draynor", "Village who's so desperate to sail again 'e'd take any", "job. I can't remember 'is name, but 'e lives in Draynor", "Village an' makes rope.")
    }

    suspend fun QueueTask.nedStroll() {
        say(Npcs.NED, "I just came here for a little stroll...")
        me("Oh, well, carry on then...")
    }

    private suspend fun QueueTask.nedPersuaded() {
        me("You're a sailor? Could you take me to Crandor?")
        say(Npcs.NED, "Well, I was a sailor. I've not been able to get work at", "sea these days, though. They say I'm too old.", mood = FacialExpression.SAD)
        say(Npcs.NED, "Sorry, where was it you said you wanted to go?")
        me("To the island of Crandor.")
        say(Npcs.NED, "Crandor? You've got to be out of your mind!", mood = FacialExpression.SHOCK)
        say(Npcs.NED, "But... it would be a chance to sail a ship once more. I'd", "sail anywhere if it was a chance to sail again.")
        say(Npcs.NED, "Then again, no captain in his right mind would sail to", "that island...", mood = FacialExpression.WORRIED)
        say(Npcs.NED, "Ah, you only live once! I'll do it!", "So, where's your ship?", mood = FacialExpression.HAPPY)
    }

    /** Before there is a ship and a map to show him. */
    suspend fun QueueTask.nedAsked() {
        nedPersuaded()
        if (!DragonSlayer.ownsShip(player)) {
            me("I'm still looking...")
            say(Npcs.NED, "Well, come back when you've found one!")
        } else {
            me("It's the Lady Lumbridge, in Port Sarim.")
            say(Npcs.NED, "That old pile of junk? Last I heard, she wasn't", "seaworthy.")
            if (DragonSlayer.shipMended(player)) {
                me("I fixed her up!", mood = FacialExpression.HAPPY)
                say(Npcs.NED, "You did? Excellent! Just show me the map and we can", "get ready to go!", mood = FacialExpression.HAPPY)
                me("I don't have the whole map yet.")
            } else {
                me("Oh, I'd better go and repair her.")
            }
        }
        with(DragonSlayer) { offerClue() }
    }

    /** Step 6: Ned gets the map ([DragonSlayer.nedTakesMap]). */
    suspend fun QueueTask.nedHired() {
        nedPersuaded()
        me("It's the Lady Lumbridge, in Port Sarim.")
        say(Npcs.NED, "That old pile of junk? Last I heard, she wasn't", "seaworthy.")
        me("I fixed her up!", mood = FacialExpression.HAPPY)
        say(Npcs.NED, "You did? Excellent! Just show me the map and we can", "get ready to go!", mood = FacialExpression.HAPPY)
        if (!player.inventory.contains(Items.CRANDOR_MAP)) {
            if (DragonSlayer.PIECES.all { player.inventory.contains(it) }) DragonSlayer.joinPieces(player)
        }
        if (!player.inventory.contains(Items.CRANDOR_MAP)) {
            me("I don't have the map with me. I'll have to go and get", "it.")
            say(Npcs.NED, "You do that, then.")
            return
        }
        me("Here you go.")
        if (!DragonSlayer.nedTakesMap(player)) return
        itemMessageBox("You hand the map to Ned.", item = Items.CRANDOR_MAP)
        say(Npcs.NED, "Excellent! I'll meet you at the ship, then.", mood = FacialExpression.HAPPY)
        with(DragonSlayer) { offerClue() }
    }

    suspend fun QueueTask.nedMeet() {
        me("So will you take me to Crandor now, then?")
        say(Npcs.NED, "I said I would, and old Ned is a man of his word! I'll", "meet you on board the Lady Lumbridge in Port Sarim.", mood = FacialExpression.HAPPY)
        with(DragonSlayer) { offerClue() }
    }

    suspend fun QueueTask.nedAboard() {
        say(Npcs.NED, "Ah, it's good to be on board a ship again! No matter", "how long I live on land, a ship will always seem better.", "Are you ready to depart?", mood = FacialExpression.HAPPY)
        if (options("Yes, let's go!", "No, I'm not quite ready yet.") != 1) {
            me("No, I'm not quite ready yet.")
            say(Npcs.NED, "Well, you go do whatever you need to do. I'll wait here", "for you until you're ready.")
            return
        }
        me("Yes, let's go!", mood = FacialExpression.HAPPY)
        voyage()
    }

    /** The voyage. Owner 27-09: a Dangerous landing always asks first; nothing is lost when the player stays. */
    private suspend fun QueueTask.voyage() {
        if (!DangerWarning.confirmQuestTravel(this, DragonSlayer.CRANDOR_BEACH)) return
        say(Npcs.NED, "Ah, it's good to feel the salt spray on my face once", "again! And this is a mighty fine ship. She don't look", "much but she handles like a dream.", mood = FacialExpression.HAPPY)
        me("How much longer until we reach Crandor?")
        say(Npcs.NED, "Not long now! According to the chart, we'd be able to", "see Crandor if it wasn't for the clouds on the horizon.", mood = FacialExpression.HAPPY)
        messageBox("Clouds surround the ship.")
        say(Npcs.CABIN_BOY_JENKINS, "Looks like there's a storm coming up, cap'n. Soon we", "won't be able to see anything!", mood = FacialExpression.WORRIED)
        me("Did you see that? I thought I saw something above us.", mood = FacialExpression.SCARED)
        say(Npcs.NED, "It's the dragon!", mood = FacialExpression.SCARED)
        say(Npcs.CABIN_BOY_JENKINS, "We're going to sink!", mood = FacialExpression.SCARED)
        if (!DragonSlayer.nedWaits(player)) return
        val before = player.lock
        player.lock = LockState.FULL
        terminateAction = {
            player.resetCamera()
            player.lock = LockState.NONE
        }
        player.shakeCamera(frequency = 12, index = 3, time = 25, center = 12, amplitude = 25)
        wait(3)
        player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.resetCamera()
        // NOT-QUEST-TRAVEL: confirmQuestTravel asked at the start of the voyage.
        player.moveTo(DragonSlayer.CRANDOR_BEACH)
        DragonSlayer.wrecked(player)
        player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.closeMainInterface()
        terminateAction = null
        player.lock = before
        messageBox("You are knocked unconscious and later awake on an ash-strewn", "beach.")
        me("The volcano must be the way down to Elvarg's lair.", mood = FacialExpression.THINKING)
    }

    // ------------------------------------------------------------------------------------------------ the Duke

    suspend fun QueueTask.duke() {
        val npc = Npcs.DUKE_HORACIO
        me("I seek a shield that will protect me from dragonbreath.")
        say(npc, "A knight going on a dragon quest, hmm? What dragon", "do you intend to slay?")
        me("Elvarg, the dragon of Crandor island!")
        say(npc, "Elvarg? Are you sure?", mood = FacialExpression.SHOCK)
        me("Yes!")
        say(npc, "Well, you're braver than I!")
        if (player.inventory.freeSlotCount < 1) {
            say(npc, "But you have no room for the shield. Come back when", "you do.")
            return
        }
        say(npc, "If you really think you're up to it then perhaps you", "are the one who can kill this dragon.")
        DragonSlayer.giveShield(player)
        itemMessageBox("The Duke hands you a heavy orange shield.", item = Items.ANTIDRAGON_SHIELD)
        say(npc, "Take care out there. If you kill it, for Saradomin's", "sake make sure it's really dead!")
        with(DragonSlayer) { offerClue() }
    }
}
