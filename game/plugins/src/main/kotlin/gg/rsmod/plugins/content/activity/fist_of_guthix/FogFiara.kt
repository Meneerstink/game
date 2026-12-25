package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.player

/** Fiara in the Fist of Guthix cave. Dialogue: Void-634 `fist_of_guthix/Fiara.kt` (the lines of the RuneScape Wiki transcript); camera directions left out. */
object FogFiara {
    private const val NPC = 7600

    suspend fun QueueTask.talk() {
        if (!hasSeenFiaraIntroduction()) {
            firstTimeDialogue()
            setHasSeenFiaraIntroduction()
            if ((player.attr[FogTalk.TUTORIAL] ?: false)) {
                afterTutorialDialogue()
            } else {
                beforeTutorialMenu()
            }
            return
        }
        if ((player.attr[FogTalk.TUTORIAL] ?: false)) {
            afterTutorialDialogue()
        } else {
            messageBox("As you approach the...big creature thing, it lets out a hiss that sounds partly like a threat and partly like a sigh.")
            beforeTutorialMenu()
        }
    }

    private suspend fun QueueTask.firstTimeDialogue() {
        messageBox("As you approach the...big creature thing, it lets out a hiss that sounds partly like a threat and partly like a sigh.")
        if (spokenToDruid()) {
            chatPlayer("Erm, excuse me...Lady Fiara, but the druids told me to talk to you.", facialExpression = FacialExpression.CONFUSED)
            chatNpc("*Hiss* Yes...the druids. They say and do far more than they should.", npc = NPC, facialExpression = FacialExpression.ANGRY)
            chatPlayer("What's wrong with the druids? They seem to worship you.", facialExpression = FacialExpression.THINKING)
            chatNpc("They worship everything that is green or sounds even slightly magical. Not just worship - they stalk. And when they have arrived, it is impossible to get them away. They are like insects.", npc = NPC, facialExpression = FacialExpression.ANGRY)
            chatPlayer("You want to get rid of them, eh? I might be able to-", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("No, no. *Hiss* Now you're just like them. \"What can we do for you today, oh great Guardian of Guthix, Lady Fiara?\"", npc = NPC, facialExpression = FacialExpression.ANGRY)
            chatPlayer("Erm, sorry, I guess.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("*Hiss* Do not worry your feeble mind with it. What was it you wanted? Let's just get it over with.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        } else {
            chatPlayer("Hmm. What was that about?", facialExpression = FacialExpression.THINKING)
            chatNpc("*Hiss* Another human. Why do you all keep coming down here?", npc = NPC, facialExpression = FacialExpression.ANGRY)
        }
    }

    private suspend fun QueueTask.beforeTutorialMenu() = choice {
        option("What is this place?") {
            askWhatThisPlaceIs()
        }
        option("What are you?") {
            askWhatFiaraIs()
        }
        say("Never mind.", FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.askWhatThisPlaceIs() {
        chatPlayer("What is this place?", facialExpression = FacialExpression.THINKING)
        chatNpc("It is the site of the Fist of Guthix.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Fist of Guthix? What is that?", facialExpression = FacialExpression.THINKING)
        chatNpc("It is what it is. If you do not already know, it's probably best that you don't learn.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Umm, okay. What are you all doing down here then?", facialExpression = FacialExpression.THINKING)
        chatNpc("*Hiss* Three druids are mainly just walking around NOT being quiet. Another one is setting up a fortress of crates and dragging all kinds of material junk into the cave. The fifth human, who isn't a druid, showed up when the following masses swarmed the cave.", npc = NPC, facialExpression = FacialExpression.ANGRY)
        chatPlayer("I see. But...what drew them here in the first place?", facialExpression = FacialExpression.THINKING)
        chatNpc("The Fist of Guthix. And now they try to harness its power through this little business they've set up.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        if (spokenToDruid()) {
            chatPlayer("Okay, but they told me to talk to you. Why did they want that?", facialExpression = FacialExpression.THINKING)
            chatNpc("Because I am the guardian of this site and I need to make sure that their games do not get out of control.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("Alright. Can you tell me about the games, then?", facialExpression = FacialExpression.THINKING)
        } else {
            chatPlayer("Ooh, that sounds interesting. I am a fan of power, myself.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("I figured you were. After all, you are human.", npc = NPC, facialExpression = FacialExpression.ANGRY)
            chatPlayer("I guess I should talk to the druids about that business, then.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("No, you should not. I am the guardian here. I need to make sure that the rules are obeyed and that their games do not go out of control.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("Okay, you tell me about it, then.", facialExpression = FacialExpression.THINKING)
        }
        setHasCompletedFiaraWhatIsThisPlaceDialogue()
        startTutorial()
        aboutFistOfGuthixMenu()
    }

    private suspend fun QueueTask.askWhatFiaraIs() {
        chatPlayer("What are you?", facialExpression = FacialExpression.THINKING)
        chatNpc("I am Fiara, Guardian of Guthix. What are you?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            option("I am $name. What are you guarding?") {
                setFiaraIdentity(IDENTITY_PLAYER)
                chatPlayer("I am $name. What are you guarding?", facialExpression = FacialExpression.THINKING)
                chatNpc("Hello, $name. I am guarding this very site.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("And what's so special about it?", facialExpression = FacialExpression.THINKING)
                chatNpc("It is the site of the Fist of Guthix. If you do not already know that, you are probably not fit to learn.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("Is there anything else I can help you with?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                whatPlaceMenu()
            }
            option("I am $name, a Guardian of Saradomin.") {
                setFiaraIdentity(IDENTITY_SARADOMIN)
                chatPlayer("I am $name, a Guardian of Saradomin.", facialExpression = FacialExpression.THINKING)
                chatNpc("Hello, $name, blind follower of the evil good and keeper of lies. Was there anything else you wanted?", npc = NPC, facialExpression = FacialExpression.ANGRY)
                whatPlaceMenu()
            }
            option("I am $name, also a Guardian of Guthix.") {
                setFiaraIdentity(IDENTITY_GUTHIX)
                chatPlayer("I am $name, also a Guardian of Guthix.", facialExpression = FacialExpression.THINKING)
                chatNpc("Hello, $name, seer of light but bringer of lies. Was there anything else you wanted?", npc = NPC, facialExpression = FacialExpression.ANGRY)
                whatPlaceMenu()
            }
            option("I am $name, a Guardian of Zamorak.") {
                setFiaraIdentity(IDENTITY_ZAMORAK)
                chatPlayer("I am $name, a Guardian of Zamorak.", facialExpression = FacialExpression.THINKING)
                chatNpc("Hello, $name, follower of the usurper and bringer of your own demise. Was there anything else you wanted?", npc = NPC, facialExpression = FacialExpression.ANGRY)
                whatPlaceMenu()
            }
        }
    }

    private suspend fun QueueTask.whatPlaceMenu() = choice {
        option("What is this place?") {
            askWhatThisPlaceIs()
        }
        say("No, thanks.", FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.afterTutorialDialogue() {
        when (fiaraIdentity()) {
            IDENTITY_SARADOMIN -> chatNpc("Hello, blind follower of evil good and keeper of lies. Can one such as I be of any help to you?", npc = NPC, facialExpression = FacialExpression.ANGRY)
            IDENTITY_GUTHIX -> chatNpc("Hello, $name, what tales do you bring with you today? One would think you'd already know whatever I have to tell you.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            IDENTITY_ZAMORAK -> chatNpc("Hello, usurper. Should you not be raining destruction on those who want nothing to do with you?", npc = NPC, facialExpression = FacialExpression.ANGRY)
            IDENTITY_PLAYER -> chatNpc("Greetings, $name, can I be of assistance?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            else -> chatNpc("Can I help you?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        }
        aboutFistOfGuthixMenu()
    }

    private suspend fun QueueTask.aboutFistOfGuthixMenu(): Unit = choice {
        option("I have some questions about the Fist of Guthix game.") {
            gameQuestionsMenu()
        }
        option("What are you?") {
            askWhatFiaraAfterTutorial()
        }
        say("Never mind.", FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.gameQuestionsMenu(): Unit = choice {
        option("Could you tell me all about the game again?") {
            chatNpc("Okay, I will tell you. Now, listen carefully, so that you do not forget.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            startTutorial(skipIntro = true)
            chatNpc("Now, do you have any questions?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            gameQuestionsMenu()
        }
        option("How do I get charges?") {
            chatPlayer("How do I get charges?", facialExpression = FacialExpression.THINKING)
            chatNpc("You can only get charges while you are in the role of the hunted. When the game starts, look around you - there should be a stone dispenser nearby. Pick up a magical stone from there and wield it to gather charges. The closer to the centre you are, the more charges you will get.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            moreQuestionsMenu()
        }
        option("Why can't I get into the arena?") {
            chatPlayer("Why can't I get into the game?", facialExpression = FacialExpression.THINKING)
            chatNpc("There must be enough players in the waiting room for a game to start. Also, there can only be a certain amount of players in the game at any time.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            moreQuestionsMenu()
        }
        option("I keep losing all the time!") {
            chatPlayer("I keep losing all the time!", facialExpression = FacialExpression.ANGRY)
            chatNpc("That was not a question, but I will give you some tips.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Remember that the closer you are to the centre of the arena, the weaker you will become. If you find yourself getting defeated easily and that your armour does you no good, you may want to try to flee to the outer edges of the arena where you will be less weakened. This also applies to your opponent. If it is someone who appears to be a lot stronger than you, he or she will still be very weak closer to the centre - this is where you should strike. You should also know that while you are in the very centre, the energy from the Fist of Guthix will help you replenish your run energy much faster than usual.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Also, use the ruins of the past to your advantage. Hide behind rubble and make a run for it when your opponent is out of reach. Use the buildings to hide or as a means of escape.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            moreQuestionsMenu()
        }
        say("Never mind.", FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.moreQuestionsMenu() {
        chatNpc("Any more questions?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            say("I have more questions about the Fist of Guthix game.", FacialExpression.THINKING) {
                gameQuestionsMenu()
            }
            option("What are you?") {
                askWhatFiaraAfterTutorial()
            }
            say("No, thanks.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.askWhatFiaraAfterTutorial() {
        chatPlayer("What are you?", facialExpression = FacialExpression.THINKING)
        chatNpc("I am Fiara, a Guardian of Guthix.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("And you are guarding the Fist of Guthix, which, if I don't already know about, I am not fit to know about?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("That is correct. Was there anything else?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        someQuestionsMenu()
    }

    private suspend fun QueueTask.someQuestionsMenu() = choice {
        option("I have some questions about the Fist of Guthix game.") {
            gameQuestionsMenu()
        }
        say("No, thanks.", FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.startTutorial() {
        startTutorial(skipIntro = false)
    }

    private suspend fun QueueTask.startTutorial(skipIntro: Boolean) {
        if (!skipIntro) {
            chatNpc("Okay, I will tell you. Now, listen carefully so that you do not forget.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        }
        chatNpc("The passageway on my left leads into the waiting room. If you want to participate in the games, this is where you must go.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Once enough adventurers have gathered, I will pair you up one-on-one against each other, and send you into the arena. The arena is the cave of the Fist of Guthix. Allow me to show you.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Each game is divided into two rounds, and you and your opponent will take turns being the hunter and the hunted. I decide who starts as what.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("While you are the hunter, you will see the text 'Hunting' in the upper right corner of the screen.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("While you are the hunted, this text will say 'Hunted by'.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The arena is large and circular, and ancient power emanates from its centre. You will start on opposite sides of this arena.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The goal of the hunter is simple: chase down and defeat the hunted by any means necessary.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The goal of the hunted is not quite as easy. When you appear in the arena, you will find yourself close to a small stone altar - a stone dispenser. On top of this, you should see a glowing stone.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("In the role of the hunted, you must pick up a stone from the dispenser. This is what you will use to gather the powerful energy from the centre of the arena.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("While you are wielding the stone - and only while you hold it in your hands, not when it's in your backpack - it will draw energy from the Fist of Guthix. Your objective is to get as many of these charges as possible.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The amount of charges you have gathered is listed in the upper right corner.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("As the hunted, however, you must be careful. Your opponent, the hunter, is there to defeat you. While you are wielding the stone, you will be unable to fight.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Also, you may feel very strong, but in the role of the hunted, you will find your abilities severely drained, more as you get closer to the centre - someone who otherwise may be an easy opponent to defeat in combat may instead prove most dangerous.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("You can of course try to fight back against your opponent, even though it may be difficult. Also, as the hunted, you will be limited in your magical abilities as well. Only a certain spellbook can aid you in this role.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Speaking of magic, I should also mention that you will find that some spells are not as efficient in the cave as they may be in other areas.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Finally, as the hunted, you will also take periodic damage from the powerful energies in the arena.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Okay, so the hunter only has to hunt down their target?", facialExpression = FacialExpression.THINKING)
        chatNpc("That is correct.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("And the hunted will be weaker than usual, has to pick up a stone from the stone dispenser at the edge of the arena, and wield this stone in order to charge it?", facialExpression = FacialExpression.THINKING)
        chatNpc("Yes, and the closer to the centre of the arena you are, the more it will be charged.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Anything else?", facialExpression = FacialExpression.THINKING)
        chatNpc("Yes. You will find four small buildings in the arena. Their doorways are blocked by magical barriers. Only the hunted can enter through these, and, while inside, will be completely invisible to everyone else.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The barriers are dangerous, however, and will drain some of your health as you pass through them.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Inside these houses, you will find portals. You can use them to teleport from house to house - still invisible to everyone else - but be aware that the magic is very old and the portals have not been actively used for thousands of years.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("They may act a bit strangely from time to time. Also, the portals require energy to work properly, and will drain some charges from your stone. If you don't have enough charges, you won't be able to use the portal.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Okay, I will keep that in mind. So, when does the round end?", facialExpression = FacialExpression.THINKING)
        chatNpc("A round can end in four different ways.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("One: If the hunted is defeated.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Two: If the hunted completely charges their stone - which is unlikely to happen.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Three: If the time runs out - each round can take no longer than ten minutes. You can see how much time there is left in the lower left corner of the screen.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Four: If either player leaves the arena, in which case the other one will be declared the winner. The forfeiter will also be flagged as such and receive fewer tokens in the next game they play.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("When the first round has ended, the second round starts immediately and the roles switch. The one who played the hunter in the first round will now have a chance to play the hunted and gather charges.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("When both rounds have been played, the one with the most charges wins.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Ooh, what are the rewards?", facialExpression = FacialExpression.THINKING)
        chatNpc("The druids put a lot of value into the gathered energy, and you will be awarded Fist of Guthix tokens. How many tokens you get depends on your total skill level - a wide and balanced array of knowledge is something positive in the eyes of Guthix - and how many charges you've got.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The Fist of Guthix tokens can then be spent on items in the shop the druids have decided to clutter my cave with.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("You will also be awarded a rating, which is completely separate from the tokens. This will simply keep track of how well you play the game. If you win, your rating improves. If you lose, your rating will suffer.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Your rating will improve significantly if you gather a lot more charges than your opponent. Also, the rating will be further adjusted if the difference in combat levels is large.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("If you lose to someone much more capable than you in combat, your rating won't suffer as much as if you lost to someone around your own level.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Is that it?", facialExpression = FacialExpression.THINKING)
        chatNpc("Almost. Patience is a great virtue.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Finally, you cannot bring just anything you want into the game. Only items usable in combat, but no food and no potions.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("I will supply you with some means of healing and a large amount of generic runes, called elemental runes and catalytic runes, for your magic.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("These runes can be used in place of any other runes you can take with you, but do note that they can only be used in the Fist of Guthix cave.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Also, any arrows or other forms of ammunition used in the arena will be handed back to you after the game. Assuming they are still intact, of course. And don't leave anything lying around! I don't want you to completely ruin this sacred site.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        player.attr[FogTalk.TUTORIAL] = true
    }

    private fun QueueTask.fiaraIdentity(): String = (player.attr[FogTalk.IDENTITY] ?: "")

    private fun QueueTask.setFiaraIdentity(identity: String) {
        player.attr[FogTalk.IDENTITY] = identity
    }

    private fun QueueTask.hasSeenFiaraIntroduction(): Boolean = (player.attr[FogTalk.INTRODUCED] ?: false)

    private fun QueueTask.setHasSeenFiaraIntroduction() {
        player.attr[FogTalk.INTRODUCED] = true
    }

    private fun QueueTask.setHasCompletedFiaraWhatIsThisPlaceDialogue() {
        player.attr[FogTalk.PLACE_EXPLAINED] = true
    }

    private fun QueueTask.spokenToDruid(): Boolean = (player.attr[FogTalk.MET_ALRAN] ?: false) ||
        (player.attr[FogTalk.MET_GETORIX] ?: false) ||
        (player.attr[FogTalk.MET_PONTIMER] ?: false)

    private const val IDENTITY_PLAYER = "player"
    private const val IDENTITY_SARADOMIN = "saradomin"
    private const val IDENTITY_GUTHIX = "guthix"
    private const val IDENTITY_ZAMORAK = "zamorak"
}
