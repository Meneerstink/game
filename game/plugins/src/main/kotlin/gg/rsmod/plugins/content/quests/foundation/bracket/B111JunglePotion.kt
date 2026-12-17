package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

private val TRUFITUS_POST = Tile(2808, 3086, 0)

/**
 * QUESTS-VOLLEDIG 22: Jungle Potion, full version. Flow, clues and lines from 2009scape-530 (JunglePotion, TrufitusDialogue,
 * JunglePotionPlugin; Darkan-727 agrees): Trufitus gives a clue, the player searches the jungle object for the grimy herb,
 * cleans it (Herblore 3) and hands the clean herb in; five herbs, the last one in the Jogre cave behind the rocks in the
 * northern cliffs. Object tiles from the revision-667 map (tools/cache667/maplocs.py).
 */
object JunglePotion : ShortQuest(
    name = "Jungle Potion",
    startPoint = "Speak to Trufitus in Tai Bwo Wannai.",
    rewards = "1 Quest Point, 775 Herblore XP.",
    pointReward = 1,
    questId = Varps.JUNGLE_POTION_PROGRESS,
    slot = 66,
    completedValue = 11, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.TRUFITUS,
    startNpcName = "Trufitus",
    startPlace = "Tai Bwo Wannai",
    startLocation = TRUFITUS_POST,
) {
    /** The five jungle herbs in quest order: the object that hides it and the stage of its search step (hand-in = stage + 1). */
    enum class Herb(val obj: Int, val grimy: Int, val clean: Int, val stage: Int, val herbName: String, val anim: Int) {
        SNAKE_WEED(Objs.MARSHY_JUNGLE_VINE, Items.GRIMY_SNAKE_WEED, Items.CLEAN_SNAKE_WEED, 1, "Snake Weed", 2094),
        ARDRIGAL(Objs.PALM_TREE_2577, Items.GRIMY_ARDRIGAL, Items.CLEAN_ARDRIGAL, 3, "Ardrigal", -1),
        SITO_FOIL(Objs.SCORCHED_EARTH, Items.GRIMY_SITO_FOIL, Items.CLEAN_SITO_FOIL, 5, "Sito Foil", -1),
        VOLENCIA_MOSS(Objs.ROCK_2581, Items.GRIMY_VOLENCIA_MOSS, Items.CLEAN_VOLENCIA_MOSS, 7, "Volencia Moss", -1),
        ROGUES_PURSE(Objs.FUNGUS_COVERED_CAVERN_WALL, Items.GRIMY_ROGUES_PURSE, Items.CLEAN_ROGUES_PURSE, 9, "Rogues Purse", 2097),
    }

    /** 2009scape JunglePotionPlugin: the cave entrance rocks lead to 2830,9520; the hand holds back out to 2823,3120. */
    val CAVE_INSIDE = Tile(2830, 9520, 0)
    val CAVE_OUTSIDE = Tile(2823, 3120, 0)

    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.HERBLORE to 3),
            quests = listOf("Druidic Ritual"),
            boostable = setOf(Skills.HERBLORE),
            extra = listOf("Must be able to defend against level 53 Jogres and level 46 Harpie Bug Swarms."),
        )

    override val recommendation = Recommendation.combat(30)

    override val reward =
        QuestReward(
            icon = Items.CLEAN_SNAKE_WEED,
            xp = listOf(Skills.HERBLORE to 775.0),
            lines = listOf("1 Quest Point", "775 Herblore XP"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("Greetings Bwana! I am Trufitus Shakaya of the Tai", "Bwo Wannai village.")
        chatNpc("Welcome to our humble village.")
        chatPlayer("It's a nice village, where is everyone?")
        chatNpc("My people are afraid to stay in the village. They have", "returned to the jungle. I need to commune with the", "gods to see what fate befalls us.")
        chatNpc("You may be able to help with this.")
        chatPlayer("Me? How Can I help?")
        chatNpc("I need to make a special brew! A potion that helps", "to commune with the gods. For this potion, I need", "special herbs, that are only found deep in the jungle.")
        chatNpc("I can only guide you so far as the herbs are not easy", "to find. With some luck, you will find each herb in turn", "and bring it to me. I will then give you details of where", "to find the next herb.")
        chatNpc("In return for this great favour I will give you training", "in Herblore.")
        if (options("It sounds like just the challenge for me.", "Not right now.", title = "Start Jungle Potion?") != 1) return false
        chatPlayer("It sounds like just the challenge for me. And it would", "make a nice break from killing things!")
        chatNpc("That is excellent Bwana! The first herb that you need", "to gather is called Snake Weed.")
        chatNpc("It grows near vines in an area to the south west where", "the ground turns soft and the water kisses your feet.")
        return true
    }

    private fun searchStep(herb: Herb, journal: List<String>, place: String, location: Tile, tip: String? = null) =
        QuestStep(
            npc = -1,
            journal = journal,
            done = listOf("I found some ${red(herb.herbName)}."),
            place = place,
            location = location,
            tip = tip ?: "Search the ${place.removePrefix("the ")} for the herb, then clean it (Herblore 3).",
        )

    private fun handInStep(herb: Herb, next: suspend QueueTask.() -> Unit) =
        QuestStep(
            npc = Npcs.TRUFITUS,
            journal = listOf("I should clean the ${red(herb.herbName)} and bring it to ${red("Trufitus")}."),
            done = listOf("I gave Trufitus the ${herb.herbName}."),
            place = "Tai Bwo Wannai",
            location = TRUFITUS_POST,
            tip = "Clean the grimy herb (Herblore 3) before you give it to Trufitus.",
            talk = {
                if (!handIn(player, herb)) {
                    chatNpc("Hello, Bwana, do you have the ${herb.herbName}?")
                    if (options("Of course!", "Not yet, sorry, what's the clue again?") == 1) {
                        chatPlayer("Of course!")
                        chatNpc("Please, don't try to deceive me.")
                        chatNpc("I really need that ${herb.herbName} if I am to make this", "potion.")
                    } else {
                        chatPlayer("Not yet, sorry, what's the clue again?")
                        clue(herb)
                    }
                    false
                } else {
                    next()
                    true
                }
            },
        )

    /** Trufitus's clue for [herb] (2009scape JungleObjective clues). */
    suspend fun QueueTask.clue(herb: Herb) {
        when (herb) {
            Herb.SNAKE_WEED -> chatNpc("It grows near vines in an area to the south west where", "the ground turns soft and the water kisses your feet.")
            Herb.ARDRIGAL -> chatNpc("You are looking for Ardrigal. It is related to the palm", "and grows in its brothers shady profusion.")
            Herb.SITO_FOIL -> chatNpc("You are looking for Sito Foil, and it grows best where", "the ground has been blackened by the living flame.")
            Herb.VOLENCIA_MOSS -> chatNpc("You are looking for Volencia Moss. It clings to rocks", "for its existence. It is difficult to see, so you must", "search for it well.")
            Herb.ROGUES_PURSE -> chatNpc("It inhabits the darkness of the underground, and grows", "in the caverns to the north. A secret entrance to the", "caverns is set into the northern cliffs, be careful Bwana.")
        }
    }

    override val steps =
        listOf(
            searchStep(Herb.SNAKE_WEED, listOf("I should search the ${red("marshy jungle vines")} south-west of", "Tai Bwo Wannai for ${red("Snake Weed")}."),
                "the marshy jungle vines", Tile(2762, 3040, 0)),
            handInStep(Herb.SNAKE_WEED) {
                chatNpc("Great, you have the Snake Weed! Many thanks. Ok,", "the next herb is called Ardrigal. It is related to the palm", "and grows to the east in its brother's shady profusion.")
                chatNpc("To the east you will find a small peninsula, it is just", "after the cliffs come down to meet the sands, here is", "where you should search for it.")
            },
            searchStep(Herb.ARDRIGAL, listOf("I should search the ${red("palm trees")} on the peninsula east of", "Tai Bwo Wannai for ${red("Ardrigal")}."),
                "the palm trees east of Tai Bwo Wannai", Tile(2872, 3118, 0)),
            handInStep(Herb.ARDRIGAL) {
                chatNpc("Great, you have the Ardrigal! Many thanks.")
                chatNpc("You are doing well Bwana. The next herb is called Sito", "Foil, and it grows best where the ground has been", "blackened by the living flame.")
            },
            searchStep(Herb.SITO_FOIL, listOf("I should search the ${red("scorched earth")} south-west of", "Tai Bwo Wannai for ${red("Sito Foil")}."),
                "the scorched earth", Tile(2789, 3051, 0)),
            handInStep(Herb.SITO_FOIL) {
                chatNpc("Well done Bwana, just two more herbs to collect.")
                chatNpc("The next herb is called Volencia Moss. It clings to", "rocks for its existence. It is difficult to see, so you", "must search for it well.")
                chatNpc("It prefers rocks of high metal content and a frequently", "disturbed environment. There is some, I believe to the", "south east of this village.")
            },
            searchStep(Herb.VOLENCIA_MOSS, listOf("I should search the ${red("rocks")} south-east of", "Tai Bwo Wannai for ${red("Volencia Moss")}."),
                "the rocks south-east of Tai Bwo Wannai", Tile(2852, 3038, 0)),
            handInStep(Herb.VOLENCIA_MOSS) {
                chatNpc("Ah Volencia Moss, beautiful. One final herb and the", "potion will be complete.")
                chatNpc("This is the most difficult to find as it is inhabits the", "darkness of the underground. It is called Rogues", "Purse, and is only to be found in caverns")
                chatNpc("in the northern part of this island. A secret entrance to", "the caverns is set int the northern cliffs of this land.", "Take care Bwana as it may be dangerous.")
            },
            searchStep(Herb.ROGUES_PURSE, listOf("I should search the ${red("rocks")} in the northern cliffs for the", "cave entrance and find ${red("Rogues Purse")} on the cavern walls."),
                "the rocks in the northern cliffs", CAVE_OUTSIDE,
                tip = "Search the rocks for the cave entrance; the Rogues Purse grows on the fungus covered cavern walls (Jogres, level 53)."),
            handInStep(Herb.ROGUES_PURSE) {
                chatNpc("Most excellent Bwana! You have returned all the herbs", "to me and, I can finish the preparations for the potion,", "and at last divine with the gods.")
                chatNpc("Many blessings on you! I must now prepare, please", "excuse me while I make the arrangements.")
                messageBox("Trufitus shows you some techniques in Herblore. You gain some", "experience in Herblore.")
            },
        )

    /** Takes the clean [herb] when its hand-in step is open; false (nothing taken) otherwise. */
    fun handIn(p: gg.rsmod.game.model.entity.Player, herb: Herb): Boolean {
        if (isFinished(p) || stage(p) != herb.stage + 1) return false
        return p.inventory.remove(herb.clean, 1).hasSucceeded()
    }

    /** What a Search of [obj] gives now: the herb of the open search step, or again during its hand-in step when it was lost. */
    fun herbFor(p: gg.rsmod.game.model.entity.Player, obj: Int): Herb? {
        val herb = Herb.values().firstOrNull { it.obj == obj } ?: return null
        if (isFinished(p)) return null
        val st = stage(p)
        if (st == herb.stage) return herb
        if (st == herb.stage + 1 && !p.inventory.contains(herb.grimy) && !p.inventory.contains(herb.clean)) return herb
        return null
    }

    /** The Search option of a herb object (2009scape JunglePotionPlugin.search; vine and cavern wall take a few tries). */
    suspend fun search(task: QueueTask, obj: Int, objName: String) {
        val p = task.player
        val herb = herbFor(p, obj)
        if (herb == null) {
            p.message("Unfortunately, you find nothing of interest.")
            return
        }
        if (p.inventory.freeSlotCount < 1) {
            p.message("You don't have enough inventory space.")
            return
        }
        p.message("You search the ${objName.lowercase()}...")
        if (herb.anim != -1) {
            // 2009scape: one try per animation, a 1-in-3 (vine) or 1-in-4 (wall) chance; capped so a search never runs forever.
            val chance = if (herb == Herb.SNAKE_WEED) 1.0 / 3 else 0.25
            var tries = 0
            do {
                p.animate(herb.anim)
                task.wait(3)
                tries++
            } while (tries < 4 && Math.random() >= chance)
            p.animate(-1)
        }
        if (herbFor(p, obj) != herb || p.inventory.freeSlotCount < 1) return
        p.inventory.add(herb.grimy, 1)
        if (stage(p) == herb.stage) FoundationQuests.completeStep(p, this, herb.stage)
        task.itemMessageBox("You find a grimy herb.", herb.grimy, 400)
    }
}
