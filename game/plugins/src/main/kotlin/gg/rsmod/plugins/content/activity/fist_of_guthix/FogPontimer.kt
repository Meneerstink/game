package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.player

/** Pontimer in the Fist of Guthix cave. Dialogue: Void-634 `fist_of_guthix/Pontimer.kt` (the lines of the RuneScape Wiki transcript); camera directions left out. */
object FogPontimer {
    private const val NPC = 7603

    suspend fun QueueTask.talk() {
        player.attr[FogTalk.MET_PONTIMER] = true
        if ((player.attr[FogTalk.PLACE_EXPLAINED] ?: false)) {
            postFiara()
        } else {
            chatNpc("Welcome to this grand cave of Guthix, traveller.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("So, what do I do here?", facialExpression = FacialExpression.THINKING)
            chatNpc("Ah, you should probably talk to the organ grinder not the monkey.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("What?", facialExpression = FacialExpression.THINKING)
            chatNpc("Talk to Fiara, she's in charge here.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("Which is she? None of you look female to me.", facialExpression = FacialExpression.THINKING)
            chatNpc("No, no - Fiara is the Guardian of this place. Created by Guthix to keep a watchful eye over this holy site.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("Guardian? You mean that weird looking giant earwig at the back of the cave?", facialExpression = FacialExpression.THINKING)
            chatNpc("Don't refer to a holy Guardian of Guthix like that. You can call her Lady Fiara.", npc = NPC, facialExpression = FacialExpression.ANGRY)
            chatPlayer("But she's not a lady, she's a giant earwig.", facialExpression = FacialExpression.THINKING)
            chatNpc("Don't argue, just go and talk to her. And be polite.", npc = NPC, facialExpression = FacialExpression.ANGRY)
        }
    }

    private suspend fun QueueTask.postFiara() {
        chatNpc("Welcome to this grand cave of Guthix, traveller.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        postFiaraMenu()
    }

    private suspend fun QueueTask.postFiaraMenu() = choice {
        option("So, what is this place?") {
            explainPlace()
        }
        option("Who's the weird looking giant earwig?") {
            askAboutFiara()
        }
        say("I'd better get going.", FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.explainPlace() {
        chatPlayer("So, what is this place?", facialExpression = FacialExpression.THINKING)
        chatNpc("This is a sacred site of Guthix.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Why is it sacred?", facialExpression = FacialExpression.THINKING)
        chatNpc("Guthix places guardians in places of holy power. There is one such guardian here.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("But what is special about this place?", facialExpression = FacialExpression.THINKING)
        chatNpc("It exudes a dangerous magical power that we have been entrusted to protect.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Where did this power come from?", facialExpression = FacialExpression.THINKING)
        chatNpc("It comes from the centre of the big cave.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("What's special about the centre?", facialExpression = FacialExpression.THINKING)
        chatNpc("It's very magical.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Yes, I get that. Why is it magical?", facialExpression = FacialExpression.THINKING)
        chatNpc("Something to do with the Fist of Guthix.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("And what is that, exactly?", facialExpression = FacialExpression.THINKING)
        chatNpc("The truth is, none of us really know.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("This place is special to Guthix, because Fiara is here.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("And we know it has something to do with the 'Fist of Guthix' because Fiara occasionally mentions it.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("But other than that, we only have theories. Do you want to hear about them?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            option("I suppose so...") {
                theoryMenu()
            }
            say("I'd better get going.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.theoryMenu() {
        choice {
            option("Getorix's theory.") {
                chatNpc("Well, this is Getorix's silly theory. Listen to it, if you must.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("At the end of the God Wars, Guthix returned to Gielinor and was angered by the destruction caused by the other gods in their vanity and quest for power. So, maybe he punched the ground in anger, leaving an imprint of power on the ground that has lasted ever since.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("Because he was angry at the time, the power would have been tainted with aggression, which is why he left Fiara as a guardian, to make sure the power did not escape unfettered.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Do you believe this theory?", facialExpression = FacialExpression.THINKING)
                chatNpc("No, I think it's rubbish; if it was true, that would mean Guthix's hand would be a very strange shape. The indentation in the centre of the cave doesn't look like a fist to me. Getorix has just let his imagination run away with him. My theory is better.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("Do you want to hear another theory?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                theoryMenu()
            }
            option("Pontimer's theory.") {
                chatNpc("If you want the true story, then this is it.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("After the God Wars, Guthix found something dangerous here and used his power to protect it.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("What did he find?", facialExpression = FacialExpression.THINKING)
                chatNpc("I don't know for certain, but it must be under that strange impression in the big cave. I think that mark is some sort of ward that Guthix has left to protect the site.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("So where does the Fist of Guthix come into this, then?", facialExpression = FacialExpression.THINKING)
                chatNpc("Hmmm. I'm not really sure. I think that when Fiara refers to the Fist of Guthix she is talking metaphorically about an abstract concept of fist-ness rather than the clenched right hand of Guthix itself.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("That sounds a bit...made up to me.", facialExpression = FacialExpression.CALM_TALK)
                chatNpc("Why you impudent...bah. It's better than anything that Getorix and Alran can come up with, anyway.", npc = NPC, facialExpression = FacialExpression.ANGRY)
                chatNpc("Do you want to hear another theory?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                theoryMenu()
            }
            option("Alran's theory.") {
                chatNpc("This is what Alran thinks, for what it's worth...which isn't very much, if you ask me.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("Guthix has apparently left us a test. He deliberately created this site of power as a test of individual strength and balance.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Does Guthix do that sort of thing?", facialExpression = FacialExpression.THINKING)
                chatNpc("Well, no! I agree with you entirely. This theory has so many holes that it makes no sense at all!", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                chatNpc("Do you want to hear another theory?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                theoryMenu()
            }
            say("I'd better get going.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.askAboutFiara() {
        chatPlayer("Who's the weird looking giant earwig?", facialExpression = FacialExpression.THINKING)
        chatNpc("Shhh! Give Fiara some respect! She can hear you, you know.", npc = NPC, facialExpression = FacialExpression.ANGRY)
        chatPlayer("Fiara? It has a name?", facialExpression = FacialExpression.THINKING)
        chatNpc("Of course, Guthix chooses names for all his guardians.", npc = NPC, facialExpression = FacialExpression.ANGRY)
        chatPlayer("If...err...Fiara is a Guardian, what is she guarding?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("She guards this site. It is a holy site of Guthix.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            say("So, what is this place?", FacialExpression.THINKING) {
                explainPlace()
            }
            say("How long has Fiara been here?", FacialExpression.THINKING) {
                chatNpc("Errr, ages. Since the end of the God Wars I think. She doesn't talk about that much.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                choice {
                    option("So what are you doing here?") {
                        explainPlace()
                    }
                    say("I'd better get going.", FacialExpression.CALM_TALK)
                }
            }
            say("I'd better get going.", FacialExpression.CALM_TALK)
        }
    }
}
