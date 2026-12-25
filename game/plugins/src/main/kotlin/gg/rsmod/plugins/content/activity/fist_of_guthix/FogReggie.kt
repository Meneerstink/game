package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.player

/** Reggie in the Fist of Guthix cave. Dialogue: Void-634 `fist_of_guthix/Reggie.kt` (the lines of the RuneScape Wiki transcript); camera directions left out. */
object FogReggie {
    private const val NPC = 7601

    suspend fun QueueTask.talk() {
        chatNpc("Welcome, adventurer. Have you come to have a look at my fine wares?", npc = NPC, facialExpression = FacialExpression.HAPPY_TALKING)
        menu()
    }

    private suspend fun QueueTask.menu() {
        choice {
            option("Yes, I want to see what you're selling.") {
                FogRewards.open(player)
            }
            option("No, I have some questions.") {
                questions()
            }
            say("No, I'm just passing by.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.questions() {
        choice {
            option("What currency are you trading in?") {
                chatPlayer("What currency are you trading in? It doesn't seem to be regular coins.", facialExpression = FacialExpression.THINKING)
                chatNpc("You are absolutely right, my friend. I exchange my goods for so called Fist of Guthix tokens.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
                tokenQuestions()
            }
            option("Can you recharge my items?") {
                rechargeItems()
            }
            option("Can you uncharge my items?") {
                unchargeItems()
            }
            option("Why do all of your wares degrade?") {
                degradingItems()
            }
            option("I have to leave now.") {
                chatPlayer("Sorry, I have to leave now. Goodbye.", facialExpression = FacialExpression.CALM_TALK)
            }
        }
    }

    private suspend fun QueueTask.tokenQuestions() {
        choice {
            say("How can I get hold of these tokens?", FacialExpression.THINKING) {
                gettingTokens()
            }
            option("What are Fist of Guthix tokens?") {
                whatAreTokens()
            }
            option("I have to go now.") {
                chatPlayer("Sorry, but I have to leave now. Goodbye.", facialExpression = FacialExpression.CALM_TALK)
            }
        }
    }

    private suspend fun QueueTask.gettingTokens() {
        chatNpc("We run a little business here, together with Fiara. You see, this is a holy site of Guthix and there is a great power emanating from that cave over there. We're not quite sure what it is yet, but it has to do with Guthix itself. We try to store as much as we can, so that we're ready to use it once we know what it's for.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("And what does that have to do with the tokens?", facialExpression = FacialExpression.CONFUSED)
        chatNpc("Oh, yes, the tokens. Everyone is frere to enter the contest we're running here, and the winners are rewarded with tokens which you can then trade in for my goods. If you want to know more, you should speak to Fiara.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            say("I want to see what you're trading first.", FacialExpression.THINKING) {
                FogRewards.open(player)
            }
            option("I have more questions that I want answered.") {
                questions()
            }
            say("Alright, I will do that.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.whatAreTokens() {
        chatPlayer("What are Fist of Guthix tokens?", facialExpression = FacialExpression.THINKING)
        chatNpc("Oh, they're nothing special in themselves. They are just tokens we use as currency.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            say("What are you selling?", FacialExpression.THINKING) {
                FogRewards.open(player)
            }
            say("How can I get hold of these tokens?", FacialExpression.THINKING) {
                gettingTokens()
            }
            say("I have another question.", FacialExpression.THINKING) {
                questions()
            }
        }
    }

    private suspend fun QueueTask.rechargeItems() {
        chatPlayer("Can you recharge my items?", facialExpression = FacialExpression.THINKING)
        chatNpc("By items, I assume you mean items originally acquired from me. If so, the answer is yes, my friend. I gladly spread the power of Guthix, if I am able to.", npc = NPC, facialExpression = FacialExpression.HAPPY_TALKING)
        chatPlayer("That's great.", facialExpression = FacialExpression.HAPPY_TALKING)
        chatNpc("It certainly is. The power of Guthix does not come cheaply, though. So, I'm afraid I will have to charge you some tokens for it. And I can only recharge items that have been completely depleted of their magical energy.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Sounds fair. So, how do I go about doing this?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Just hand me the item you want recharged and I'll see what I can do.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            option("I want to see what you're selling first.") {
                FogRewards.open(player)
            }
            say("How can I get hold of these tokens?", FacialExpression.THINKING) {
                gettingTokens()
            }
            option("I still have more questions.") {
                questions()
            }
            say("Okay, I'll do that.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.unchargeItems() {
        chatPlayer("Can you uncharge my items for me?", facialExpression = FacialExpression.THINKING)
        chatNpc("You don't want to keep the power of Guthix? That's strange. But yes, of course I can do this for you. Please be aware that you won't get anything in return, except the degraded item, and it will cost you tokens to have it charged again.", npc = NPC, facialExpression = FacialExpression.CONFUSED)
        chatPlayer("Yes, I will keep that in mind.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Good. In that case, just hand me the item from which you want the charge removed.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            option("I want to see what you're selling first.") {
                FogRewards.open(player)
            }
            option("I still have more questions.") {
                questions()
            }
            say("Okay, I'll do that.", FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.degradingItems() {
        chatPlayer("Why do all of your wares degrade? I have seen plenty of similar items in my days, but they all seem to last a lot longer than yours.", facialExpression = FacialExpression.THINKING)
        chatNpc("A most accurate observation, my friend. But the other items you've come across in your travels most certainly have not been directly infused with the power emanating from the Fist of Guthix.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Umm... I suppose not. But wouldn't the power of Guthix have made the items stronger?", facialExpression = FacialExpression.CONFUSED)
        chatNpc("Why, yes, they have. Keeping a shop so close to the source of this power has resulted in the items being infused with energy. This makes them stronger than they normally would have been, but, unfortunately, they are hardly suitable vessels for such divine power. As they are being used, the power will be spent, and all that will remain is an empty, weakened shell. When this happens, just come back to me and I will gladly recharge them for you.", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("...For a small fee.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Haha. Yes, my friend, for a small fee. The power of a god does not come cheaply, not even in small doses. If we were to give it out for free, we would run out of resources in an instant. Balance must be maintained.", npc = NPC, facialExpression = FacialExpression.LAUGHING)
        chatPlayer("Okay, I will keep that in mind. Thank you.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Now, is there anything else I can help you with?", npc = NPC, facialExpression = FacialExpression.CALM_TALK)
        choice {
            say("What are you selling?", FacialExpression.THINKING) {
                FogRewards.open(player)
            }
            option("I have another question.") {
                questions()
            }
            option("I have to go now.") {
                chatPlayer("Sorry, but I have to leave now. Goodbye.", facialExpression = FacialExpression.CALM_TALK)
            }
        }
    }
}
