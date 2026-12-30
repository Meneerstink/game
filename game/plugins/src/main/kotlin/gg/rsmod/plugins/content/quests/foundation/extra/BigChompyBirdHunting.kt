package gg.rsmod.plugins.content.quests.foundation.extra

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.*
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.*

/**
 * DIARIES-OSRS 29-32: the quest in front of chompy bird hunting. Order, conditions and lines: OSRS Wiki "Transcript:Big Chompy Bird
 * Hunting"; the 2009scape-530 quest (feldip/quest/chompybird) for the tiles, the spit-roast varbit 1770 and the rewards.
 * The hunt itself (bellows, toads, birds) is [gg.rsmod.plugins.content.activity.chompy.ChompyHunting].
 */
object BigChompyBirdHunting : ShortQuest(
    name = "Big Chompy Bird Hunting", startPoint = "Speak to Rantz in the east of the Feldip Hills.",
    rewards = "2 Quest Points, 262 Fletching XP, 1,470 Cooking XP, 735 Ranged XP, an ogre bow and chompy bird hunting.", pointReward = 2,
    questId = Varps.BIG_CHOMPY_BIRD_HUNTING_PROGRESS, slot = 20, completedValue = 8, usesVarbits = false,
    startNpc = Npcs.RANTZ, startNpcName = "Rantz", startPlace = "the east of the Feldip Hills",
    startLocation = Tile(2631, 2981, 0),
) {
    const val ARROWS = 1
    const val FATSY_TOAD = 2
    const val PLACE_TOAD = 3
    const val RANTZ_SHOOTS = 4
    const val GET_BOW = 5
    const val HUNT = 6
    const val COOK = 7

    const val ARROWS_NEEDED = 6
    val POST = Tile(2631, 2981, 0)
    /** "Over dere by der no tree's place": the clearing south of Rantz (2009scape TOAD_LOCATION). */
    val CLEARING = Tile(2636, 2966, 0)
    val CAVE_INSIDE = Tile(2646, 9378, 0)
    val CAVE_OUTSIDE = Tile(2630, 2997, 0)
    val BUGS_POST = Tile(2650, 9393, 0)

    /** Ogre arrows the player fletched himself since the quest started: Rantz takes no others. */
    private val MADE = AttributeKey<Int>(persistenceKey = "chompy_arrows_made")
    /** Bits: 1 = Bugs sold his tools, 2 = Fycie sold her feathers, 4/8/16 = which of their two foods Rantz, Fycie and Bugs want. */
    private val FLAGS = AttributeKey<Int>(persistenceKey = "chompy_quest_flags")
    private const val TOOLS_SOLD = 1
    private const val FEATHERS_SOLD = 2

    override val ownSteps = true
    override val showStartedInList = true
    override val needs = QuestRequirements(skills = listOf(Skills.FLETCHING to 5, Skills.COOKING to 30, Skills.RANGED to 30))
    override val reward = QuestReward(Items.OGRE_BOW,
        xp = listOf(Skills.FLETCHING to 262.0, Skills.COOKING to 1_470.0, Skills.RANGED to 735.0),
        lines = listOf("262 Fletching XP", "1,470 Cooking XP", "735 Ranged XP", "Ogre bow", "Ability to make ogre arrows"))

    override fun onReset(player: Player) {
        player.attr.remove(MADE)
        player.attr.remove(FLAGS)
    }

    fun inClearing(tile: Tile): Boolean = tile.height == 0 && tile.isWithinRadius(CLEARING, 5)

    fun madeArrows(p: Player, count: Int) {
        if (!isFinished(p) && stage(p) == ARROWS) p.attr[MADE] = (p.attr[MADE] ?: 0) + count
    }

    fun rantzFood(p: Player) = if (flag(p, 4)) Items.POTATO else Items.ONION
    fun fycieFood(p: Player) = if (flag(p, 8)) Items.TOMATO else Items.DOOGLE_LEAVES
    fun bugsFood(p: Player) = if (flag(p, 16)) Items.CABBAGE else Items.EQUA_LEAVES
    fun foods(p: Player) = listOf(rantzFood(p), fycieFood(p), bugsFood(p))
    private fun flag(p: Player, bit: Int) = (p.attr[FLAGS] ?: 0) and bit != 0
    private fun setFlag(p: Player, bit: Int) { p.attr[FLAGS] = (p.attr[FLAGS] ?: 0) or bit }
    private fun name(p: Player, item: Int) = p.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).name.lowercase()

    private suspend fun QueueTask.rantz(vararg lines: String) = chatNpc(*lines, npc = Npcs.RANTZ)
    private suspend fun QueueTask.fycie(vararg lines: String) = chatNpc(*lines, npc = Npcs.FYCIE)
    private suspend fun QueueTask.bugs(vararg lines: String) = chatNpc(*lines, npc = Npcs.BUGS)

    override suspend fun QueueTask.intro(): Boolean {
        rantz("Hey you creature! Make me some stabbers! I wanna hunt da chompy?")
        chatPlayer("Stabbers?")
        rantz("For da stabbie chucker, I's wanna hunt da chompy! Da chompy is der bestest yummies for Rantz, Fycie and Bugs!")
        rantz("Creature knows what Rantz wants... flyin' to stabbie da chompy!")
        itemMessageBox("The ogre shows you a huge but crude bow and then starts to nod energetically in an effort to help you understand.", Items.OGRE_BOW)
        chatPlayer("I think I understand. You want me to make some arrows for you?")
        rantz("Yeah, is what Rantz sayed, make da stabbers for da stabby chucker!")
        if (options("Yes.", "No.", title = "Start the Big Chompy Bird Hunting quest?") != 1) {
            chatPlayer("Er, make your own 'stabbers'!")
            rantz("When I make 'stabbers', I pretend you chompy and practice on you!")
            return false
        }
        chatPlayer("OK, I'll make you some 'stabbers'.")
        rantz("Good you creature, you need sticksies from achey tree and stabbies from dog bones.")
        return true
    }

    override val steps = listOf(
        QuestStep(Npcs.RANTZ, listOf("Fletch 6 ogre arrows and bring them to Rantz: achey logs", "into shafts, 4 feathers on each, and tips from wolf bones."),
            listOf("I made 'stabbers' for Rantz."), place = startPlace, location = POST,
            tip = "Bring: knife, chisel, achey tree logs, feathers, wolf bones. Fycie sells feathers, Bugs sells the tools.", talk = { giveArrows() }),
        QuestStep(Npcs.RANTZ, listOf("Get ogre bellows from the locked chest in Rantz's cave, fill them at", "the swamp bubbles, blow up a swamp toad and show it to Rantz."),
            listOf("I showed Rantz a 'fatsy toady'."), place = startPlace, location = POST,
            tip = "Chest: in the cave just north of Rantz. Swamp with toads: west of Rantz.", talk = { showToad() }),
        // The next two happen in the clearing itself (npc -1: the Quest Helper points there and not at Rantz; his own words: [waiting]).
        QuestStep(-1, listOf("Place the bloated toad in the clearing south of Rantz."), listOf("I placed the bait for the chompy."),
            place = "the clearing south of Rantz", location = CLEARING, tip = "Use Drop on the bloated toad in the clearing."),
        QuestStep(-1, listOf("Wait for a chompy bird to land. Place more toads", "in the clearing when they are gone."), listOf("Rantz shot at a chompy bird and missed."),
            place = "the clearing south of Rantz", location = CLEARING),
        QuestStep(Npcs.RANTZ, listOf("Rantz keeps missing the chompy bird. I should talk to him."), listOf("Rantz lent me his ogre bow."),
            place = startPlace, location = POST, talk = { askBow() }),
        QuestStep(Npcs.RANTZ, listOf("Bait a chompy bird with bloated toads, shoot it with the ogre bow,", "pluck it and bring the raw chompy to Rantz."),
            listOf("I shot a chompy bird and showed it to Rantz."), place = startPlace, location = POST,
            tip = "Bring: ogre arrows, ogre bellows. Any ogre area works now.", talk = { showChompy() }),
        QuestStep(Npcs.RANTZ, listOf("Ask Rantz, Fycie and Bugs what they want with it, cook the raw chompy", "on the spit-roast next to Rantz and give it to him."),
            listOf("I cooked the seasoned chompy for the ogre family."), place = startPlace, location = POST,
            tip = "Carry the three ingredients when you use the raw chompy on the spit-roast.", talk = { giveMeal() }),
    )

    private suspend fun QueueTask.giveArrows(): Boolean {
        val p = player
        rantz("Hey you creature... Have you made me da stabbers? I wanna stick da chompy?")
        val held = p.inventory.getItemCount(Items.OGRE_ARROW)
        if (held == 0) {
            chatPlayer("Er not exactly?")
            rantz("You do stabbers quick quick! Or Rantz make stabbers for Rantz and then practice for chompy sticking on creature!")
            howToMake()
            return false
        }
        chatPlayer("Well, yes actually, as you asked so nicely. Here you go! Here's your 'stabbers'.")
        if (held < ARROWS_NEEDED) {
            rantz("Dat's not enough, me's an good shot, but need some for practice. Bring more than fingers on hand...")
            return false
        }
        if ((p.attr[MADE] ?: 0) < ARROWS_NEEDED) {
            rantz("Hey, 'dee'se stabbers no good! Did you make dem you's self? YOU go make dem arrows for ME creature!")
            howToMake()
            return false
        }
        if (p.inventory.remove(Items.OGRE_ARROW, ARROWS_NEEDED, assureFullRemoval = true).completed != ARROWS_NEEDED) return false
        itemMessageBox("Rantz takes six ogre arrows off you.", Items.OGRE_ARROW, 15)
        rantz("Ahh, der creature has dem... goodly, goodly. Now us can stick der chompy bird...")
        rantz("But da chompy not coming without da fatsy toadies... Godda get der fatsy toadies to get da chompys. Den we put it over de're and sneaky, sneaky stick da chompy.")
        toadQuestions()
        return true
    }

    private suspend fun QueueTask.howToMake() {
        if (options("How do I make the 'stabbers' again?", "Ok, I'll make the 'stabbers' for you.") == 1) {
            chatPlayer("How do I make the 'stabbers' again?")
            rantz("Grrr creature... you's no good stabber maker! You's make da stabbie bit from da dog bones, and get da sticksies from da Achey tree... simple see?")
            rantz("Oh and da flufsies from da flappers as well!")
            chatPlayer("Oh, so I need logs from the achey tree, bones from a canine... and feathers?")
            rantz("Is just what Rantz sayed!", "~ The hulking ogre nods excitedly. ~")
        } else {
            chatPlayer("Ok, I'll make the 'stabbers' for you.")
            rantz("Good creature, quickly, hurry bring da stabbers!")
        }
    }

    private suspend fun QueueTask.toadQuestions() {
        while (true) {
            when (options("How do we make the chompys come?", "What are 'fatsy toadies'?", "Where do we put the fatsy toadies?",
                "What do you mean 'sneaky..sneaky, stick da chompy?'", "Ok, thanks.")) {
                1 -> {
                    chatPlayer("How do we make the chompys come?")
                    rantz("Chompys love da fatsy toadies. Toadies get big on der swamp gas and der chompys are licking der lips for em as me is licking lips for da chompy.")
                    rantz("Da chompys don't like da smaller toadies from nearby swampy. Dey's fussie eaters just like Rantz.")
                    rantz("Fycie an' Bugs play with toadies and blower dey's all times making fatsy toadies.")
                }
                2 -> {
                    chatPlayer("What are 'fatsy toadies'?")
                    rantz("Fatsy toadies are da chompy burds bestest yumms. But da toadies here are too small for da chompy. You've godda make da toadies big and round!")
                }
                3 -> {
                    chatPlayer("Where do we put the 'fatsy toadies'?")
                    rantz("Over der!")
                    messageBox("The ogre points to a small clearing to da south.")
                    rantz("Ok creature? You got dat? Over dere by der no tree's place.")
                }
                4 -> {
                    chatPlayer("What do you mean 'sneaky..sneaky, stick the chompy?'")
                    rantz("Duh! You creature is a bit stoopid yes? Us needs to sneaky, sneaky and stick da chompy! Den we can eat da chompy!")
                }
                else -> { chatPlayer("Ok, thanks."); return }
            }
        }
    }

    private suspend fun QueueTask.showToad(): Boolean {
        rantz("Hey you creature, you still here?")
        rantz("Da chompy still not coming! We need da fatsy toady to get da chompy, do you got it? Do you got da fatsy toady? Then we can sneaky, sneaky stick da chompy.")
        if (!player.inventory.contains(Items.BLOATED_TOAD)) {
            chatPlayer("No I haven't got the 'fatsy toady' yet!")
            rantz("Dat's a pidy... but maybe Rantz can help da creature?")
            toadQuestions()
            return false
        }
        chatPlayer("Yes, I have a 'fatsy toady' for you, here look!")
        itemMessageBox("You show the bloated toad to Rantz. He nods with approval.", Items.BLOATED_TOAD)
        rantz("Dat's a good fatsy toady, now we's need to put it for da chompy to come.")
        chatPlayer("Where should I put the 'fatsy toadies'?")
        rantz("Over 'dere creature, put da toadies over der!", "~ The ogre points to a clearing to the south. ~")
        return true
    }

    private suspend fun QueueTask.askBow(): Boolean {
        chatPlayer("Hey there, you keep missing the chompy bird.")
        rantz("I knows, I keeps missing... because your stabbers are worserer at flying than a dead dog.")
        if (options("Oh, keep trying then... you might hit one through pure luck.", "Come on, let me have a go...") != 2) {
            chatPlayer("Oh, keep trying then... you might hit one through pure luck.")
            rantz("Grrrr... You lookin' like a chompy!")
            return false
        }
        chatPlayer("Come on, let me have a go...")
        rantz("No, is Rantz stabby thrower... you too weedy...")
        if (options("I'm actually quite strong... please let me try.", "Oh suit yourself, you'll just have to go hungry.") != 1) {
            chatPlayer("Oh suit yourself, you'll just have to go hungry.")
            rantz("Or I eat you instead!")
            return false
        }
        chatPlayer("I'm actually quite strong... please let me try.")
        rantz("Oh, ok...I lend you other stabby thrower... but creature don't better cry when it hurts itself.")
        if (stage(player) != GET_BOW) return false
        FoundationRewards.grant(player, Items.OGRE_BOW, 1)
        itemMessageBox("Rantz hands over an ogre bow. It's huge! You can barely draw back the string!", Items.OGRE_BOW)
        return true
    }

    /** A lost ogre bow: Rantz sells another one for 500-549 coins, during and after the quest. */
    suspend fun offerBow(task: QueueTask) {
        val p = task.player
        if (ExtraQuests.held(p, Items.OGRE_BOW)) return
        val cost = p.world.random(500..549)
        with(task) {
            chatPlayer("Hey, Rantz, I've lost the 'stabbie chucker', do you have another one please?")
            rantz("Mee's has, but is not for freeness, dis one cost $cost of da gold coinses. Does you wants it?")
            if (options("Yes, I'll buy the bow.", "No thanks...") != 1) { chatPlayer("No thanks..."); return }
            chatPlayer("Yes, I'll buy the bow.")
            if (p.inventory.getItemCount(Items.COINS_995) < cost) { rantz("Hey you don't got da coins...come back when you have."); return }
            // The coins may be the whole stack: their slot is free then.
            if (!p.inventory.hasSpace && p.inventory.getItemCount(Items.COINS_995) > cost) { p.message("You don't have enough inventory space."); return }
            if (p.inventory.remove(Items.COINS_995, cost, assureFullRemoval = true).completed != cost) return
            p.inventory.add(Items.OGRE_BOW, 1)
            itemMessageBox("You hand over the coins... and Rantz hands over the bow.", Items.OGRE_BOW)
            chatPlayer("Thanks.")
        }
    }

    private suspend fun QueueTask.showChompy(): Boolean {
        val p = player
        rantz("Hey You! Got da chompy yet?")
        if (!p.inventory.contains(Items.RAW_CHOMPY)) {
            chatPlayer("Not yet!")
            rantz("Well hurry up and get some, we is hungry!")
            offerBow(this)
            return false
        }
        chatPlayer("Yep, here's your chompy Bird!")
        itemMessageBox("You show Rantz the freshly plucked chompy carcass.", Items.RAW_CHOMPY)
        // What each of them wants is drawn once.
        val base = (p.attr[FLAGS] ?: 0) and 3
        p.attr[FLAGS] = base or (p.world.random(7) shl 2)
        rantz("Dat's a great chompy, you musta got a lucky shot wiv da stabbie chucker.")
        orderMeal()
        return true
    }

    private suspend fun QueueTask.orderMeal() {
        rantz("Okay's now you's needs to cook da chompy! Slurp! You's can cook it's over der!", "~ Rantz points to a nearby spit roast. ~")
        rantz("But's we's particular about our chompy yumms. Me's wants ${name(player, rantzFood(player))} wiv mine! Fycie and Bugs want something wiv der's as well, go and ask 'em wat dey want.")
        chatPlayer("What! Now I've got the chompy bird, you expect me to cook it as well?")
        rantz("Yep, da spit's over der! Last time Rantz did yummies, got very bad, did bad things to food... and belly.")
        chatPlayer("HUH!")
    }

    private suspend fun QueueTask.giveMeal(): Boolean {
        val p = player
        if (!p.inventory.contains(Items.SEASONED_CHOMPY)) { orderMeal(); return false }
        rantz("Hey creature, did you's get da cooked chompy yet? I smelled something cooking and it mades me 'ungry. Hand over da chompy if ya know what's good for ya.")
        chatPlayer("Yes, here you go, here's your cooked chompy bird.")
        if (stage(p) != COOK || !p.inventory.remove(Items.SEASONED_CHOMPY, 1).hasSucceeded()) return false
        itemMessageBox("You hand over the cooked chompy bird to Rantz.", Items.SEASONED_CHOMPY)
        rantz("Hey hey! We got da delicious chompy bird - yay! This looks really tasty as well!")
        rantz("Tank's very much for da chompy... Fycie an Bugs like very much da chompy yumms!")
        messageBox("~ The family of ogres sit down together and enjoy your well cooked chompy bird. ~")
        chatPlayer("It's my pleasure!")
        return true
    }

    /** Raw chompy on the spit-roast. */
    suspend fun cook(task: QueueTask) {
        val p = task.player
        val wanted = foods(p)
        if (isFinished(p) || stage(p) != COOK) { p.message("Nothing interesting happens."); return }
        if (!wanted.all { p.inventory.contains(it) }) {
            task.messageBox("You don't have all the ingredients yet to cook the chompy bird for the ogre family.")
            task.messageBox("Remember what the Ogre family wanted? Rantz wanted ${name(p, wanted[0])}. Fycie wanted ${name(p, wanted[1])}. Bugs wanted ${name(p, wanted[2])}.")
            return
        }
        if (!p.inventory.remove(Items.RAW_CHOMPY, 1).hasSucceeded()) return
        wanted.forEach { p.inventory.remove(it, 1) }
        p.inventory.add(Items.SEASONED_CHOMPY, 1)
        p.animate(Anims.SPIN_SPINNING_WHEEL)
        // The bird on the spit, for this player only (multiloc 6895).
        p.setVarbit(Varbits.VARBIT_1770, 1)
        p.message("You carefully place the chompy bird on the spit-roast.")
        p.message("You add the other ingredients and cook the food.")
        p.world.queue {
            wait(4)
            if (p.isOnline) p.setVarbit(Varbits.VARBIT_1770, 0)
        }
        task.wait(4)
        task.itemMessageBox("You use the ${name(p, wanted[0])}, ${name(p, wanted[1])} and the ${name(p, wanted[2])} with the chompy bird to make a seasoned chompy.", Items.SEASONED_CHOMPY)
    }

    // --------------------------------------------------------------------------------------------------------- Fycie and Bugs

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val talk: suspend QueueTask.() -> Unit = when (npc) {
            Npcs.FYCIE -> { { fycieTalk(stage) } }
            Npcs.BUGS -> { { bugsTalk(stage) } }
            Npcs.RANTZ -> if (stage == PLACE_TOAD || stage == RANTZ_SHOOTS) ({ waiting(stage) }) else return null
            else -> return null
        }
        return talk
    }

    /** Rantz while the toad has to be placed and while he waits for the bird. */
    private suspend fun QueueTask.waiting(stage: Int) {
        if (stage == PLACE_TOAD) {
            chatPlayer("Where should I put the 'fatsy toadies'?")
            rantz("Over 'dere creature, put da toadies over der!", "~ The ogre points to a clearing to the south. ~")
            return
        }
        chatPlayer("There you go, I've placed the bait.")
        rantz("Goodz, me now waits for da chompy! It shouldn't be long now. Sneaky... sneaky...")
        chatPlayer("Yes, I know... stick da chompy!")
        rantz("Hey, you's creature, is da fatsy toady still dere? Go get more fatsy toadies if dey all gone!")
        chatPlayer("What? I have to get more bait if there's none there? Does this Chompy Bird even exist I wonder?")
    }

    private suspend fun QueueTask.fycieTalk(stage: Int) {
        val p = player
        when (stage) {
            ARROWS -> {
                if (flag(p, FEATHERS_SOLD)) {
                    fycie("I's sorry creature, I don't got no more flufsies! But I got lots of bright pretties! Hope you's get da stabbers for Dad soonly!")
                    return
                }
                fycie("Hey you Creature, I know's what you is You's a 'uman!")
                chatPlayer("That's right... and I'm making some 'stabbers' for Rantz.")
                fycie("Dat's great...Dad want's to hunt da chompy... Da chompy is our bestest yumms! You needsing flufsies for stabbers, Fycie have some but I is wanting some bright pretties for em!")
                itemMessageBox("Fycie shows you the flufsies...you count 25 of them.", Items.FEATHER, 25)
                chatPlayer("How many 'bright pretties' do you want?")
                fycie("Mee's wants lots of bright pretties, this many!", "~ It looks like she wants 50 gold coins. ~")
                if (options("Ok, I'll give you 50 bright pretties.", "Er, sorry, I can't give you that many...") != 1) {
                    chatPlayer("Er, sorry, I can't give you that many...")
                    fycie("Well, you not have da flufsies den!")
                    return
                }
                chatPlayer("Ok, I'll give you 50 bright pretties.")
                when (buy(p, 50, listOf(Item(Items.FEATHER, 25)), FEATHERS_SOLD)) {
                    Sale.NO_COINS -> fycie("You's not got da bright pretties... I wants da bright pretties..you not get no flufsies wid'out da bright pretties.")
                    Sale.NO_SPACE -> p.message("You don't have enough inventory space.")
                    Sale.DONE -> {
                        itemMessageBox("You offer the 50 coins for the 25 flufsies.", Items.FEATHER, 25)
                        fycie("Ok, dat's a good 'un, I got da bright pretties and you got da flufsies!")
                    }
                }
            }
            FATSY_TOAD -> {
                chatPlayer("Rantz said that you play with the 'fatsy toadies', what are they?")
                fycie("Oh we sometimes is using blower on da toadies but Dad don't let us get in da locksy bocksy no more. He, he, big chuklees when make da toadies fat on da swampy gas.")
            }
            COOK -> if (p.inventory.contains(Items.SEASONED_CHOMPY)) fycie("Go talk to Dad, him chasey sneaky chompy.")
                else fycie("Dad say's you's roastling da chompy for us! Slurp! Me's wants ${name(p, fycieFood(p))} wiv mine! Yummy, can't wait to eats it.")
            else -> fycie("You's better talk to Dad, him chasey sneaky chompy.")
        }
    }

    private suspend fun QueueTask.bugsTalk(stage: Int) {
        val p = player
        when (stage) {
            ARROWS -> {
                if (flag(p, TOOLS_SOLD)) {
                    bugs("I's sorry creature, I don't got no more scratchers! But I got lots of bright pretties! Hope you's get da stabbers for Dad soonly!")
                    return
                }
                bugs("Hey you Creature, Dad says you's is gonna get da stabbers!")
                chatPlayer("That's right... I'm making some 'stabbers' for Rantz.")
                bugs("Dat's great...Dad want's to hunt da chompy... Da chompy is our bestest yumms! Yous needies da scratchers for makin' dem huh? I's wants some bright pretties for em!")
                doubleItemMessageBox("Bugs shows you a chisel and a knife.", Items.CHISEL, Items.KNIFE)
                chatPlayer("How many 'bright pretties' do you want?")
                bugs("Bugs wants lots of bright pretties, this many!", "~ It looks like he wants 10 gold coins. ~")
                if (options("Ok, I'll give you 10 bright pretties.", "Er, sorry, I can't give you that many...") != 1) {
                    chatPlayer("Er, sorry, I can't give you that many...")
                    bugs("Well, you not have da scratchers den!")
                    return
                }
                chatPlayer("Ok, I'll give you 10 bright pretties.")
                when (buy(p, 10, listOf(Item(Items.CHISEL), Item(Items.KNIFE)), TOOLS_SOLD)) {
                    Sale.NO_COINS -> bugs("You's not got da bright pretties... I wants da bright pretties..you not get no scratchers wid'out da bright pretties.")
                    Sale.NO_SPACE -> p.message("You don't have enough inventory space.")
                    Sale.DONE -> {
                        doubleItemMessageBox("You offer the 10 coins for the tools.", Items.CHISEL, Items.KNIFE)
                        bugs("Ok, dat's a good 'un, I got da bright pretties and you got da scratchers!")
                    }
                }
            }
            FATSY_TOAD -> {
                chatPlayer("Rantz said that you play with the 'fatsy toadies', what are they?")
                bugs("Oh we sometimes use da blower on da toadies but Dad don't let us get in da locked box no more. He, he, it was good fun making da toadies fat on da swamp gas.")
            }
            COOK -> if (p.inventory.contains(Items.SEASONED_CHOMPY)) bugs("Have you talked to Dad, he might have something for you to do.")
                else bugs("Dad say's you's making da chompy for us! Slurp! Me's has to have ${name(p, bugsFood(p))} wiv mine! Chompy is our favourite yummms!")
            else -> bugs("You's better talk to Dad, he might have something for you to do.")
        }
    }

    enum class Sale { NO_COINS, NO_SPACE, DONE }

    /** Once per quest: [items] for [coins]; no dialogue between the checks and the trade. */
    fun buy(p: Player, coins: Int, items: List<Item>, flag: Int): Sale {
        if (p.inventory.getItemCount(Items.COINS_995) < coins) return Sale.NO_COINS
        if (flag(p, flag) || p.inventory.freeSlotCount < items.size) return Sale.NO_SPACE
        if (p.inventory.remove(Items.COINS_995, coins, assureFullRemoval = true).completed != coins) return Sale.NO_COINS
        items.forEach { p.inventory.add(it) }
        setFlag(p, flag)
        return Sale.DONE
    }
}
