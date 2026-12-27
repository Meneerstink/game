package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q23 + QUESTS-VOLLEDIG/15: Hazeel Cult with both sides, as in OSRS (donor: Darkan quests/hazeel_cult, 667 map).
// OSRS Wiki: no requirements, a level 13 cultist on Ceril's side; 1 QP, 1,500 Thieving XP, 2,000 coins on either side.
// Carnillean side: Clivet -> sewer valves + raft -> kill Alomone -> armour to Ceril (5 coins) -> proof in Jones's wardrobe.
// Hazeel side: poison in the cellar range -> Hazeel's mark -> valves + raft -> Alomone -> key (crate), secret wall, chest,
// scroll -> Alomone revives Hazeel.

private val CERIL_POST = Tile(2565, 3268, 0)
private val CLIVET_POST = Tile(2567, 9683, 0)
private val ALOMONE_FIGHT = Tile(2609, 9670, 0)

/** The Hazeel Cult sequence; the stored stage stays 1..3 (old saves), the place inside it is [Progress]. */
object HazeelCult : ShortQuest(
    name = "Hazeel Cult",
    startPoint = "Speak to Ceril Carnillean in East Ardougne, just north of the Clock Tower.",
    rewards = "1 Quest Point, 1,500 Thieving XP, 2,000 coins.",
    pointReward = 1,
    questId = Varps.HAZEEL_CULT_PROGRESS,
    slot = 59,
    completedValue = 4, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.CERIL_CARNILLEAN,
    startNpcName = "Ceril Carnillean",
    startPlace = "East Ardougne",
    startLocation = CERIL_POST,
) {
    enum class Progress { CLIVET, ALOMONE, ARMOUR, EVIDENCE, POISON, REPORT, HIDEOUT, SCROLL, RETURN_SCROLL, LEGACY_FINISH }

    private const val CULT = "CULT"
    private const val CARNILLEAN = "CARNILLEAN"
    private val progressKey = AttributeKey<String>(persistenceKey = "hazeel_cult_progress")
    private val sideKey = AttributeKey<String>(persistenceKey = "hazeel_cult_side")
    private val valveKey = AttributeKey<Int>(persistenceKey = "hazeel_cult_valves")
    private val alomone = AttributeKey<Npc>()

    /** The five sewer valves from west to east, and whether "right" is the direction the amulet shows. */
    val valves = listOf(
        Objs.SEWER_VALVE to true,
        Objs.SEWER_VALVE_2845 to true,
        Objs.SEWER_VALVE_2846 to false,
        Objs.SEWER_VALVE_2847 to true,
        Objs.SEWER_VALVE_2848 to true,
    )
    val caveEntry = Tile(2571, 9682, 0)
    val caveExit = Tile(2586, 3237, 0)
    val raftStart = Tile(2567, 9679, 0)

    /** Where the raft stops with 1..5 valves set right; the fifth is the hideout. */
    val raftStops = listOf(Tile(2578, 9687), Tile(2593, 9694), Tile(2616, 9725), Tile(2599, 9711), Tile(2607, 9692))
    val hideout = ALOMONE_FIGHT
    val kitchenRange = Tile(2564, 9671, 0)
    val keyCrate = Tile(2571, 9669, 0)
    val jonesWardrobe = Tile(2572, 3267, 1)
    val secretWallSouth = Tile(2566, 3274, 1)
    val secretWallNorth = Tile(2566, 3275, 1)
    val scrollChest = Tile(2565, 3272, 2)
    private const val VALVE_TIP = "Sewer valves, west to east: right, right, left, right, right. Then board the raft."

    override val ownSteps: Boolean get() = true

    override val needs = QuestRequirements(extra = listOf("Ceril's side: must be able to defeat a level 13 cultist (Alomone)."))

    override val recommendation = Recommendation.combat(15)

    override val reward =
        QuestReward(
            icon = Items.CARNILLEAN_ARMOUR,
            xp = listOf(Skills.THIEVING to 1_500.0),
            items = listOf(Items.COINS_995 to 2_000),
            lines = listOf("1 Quest Point", "1,500 Thieving XP", "2,000 coins"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatPlayer("Hello there.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Blooming, thieving, weirdo cultists! Why don't they leave me alone? String 'em all up, that's what I say!", facialExpression = FacialExpression.ANGRY)
        chatPlayer("What's wrong?", facialExpression = FacialExpression.THINK)
        chatNpc(
            "There's some kind of crazy cult, dressed all in black, who hang out near the cave entrance in the forest south of here. The freaks keep breaking into my house!",
            facialExpression = FacialExpression.ANNOYED,
        )
        chatNpc("They first broke in months ago and stole a suit of armour. Perhaps you would be able to assist me in returning it? For a modest cash reward, of course!", facialExpression = FacialExpression.CALM_TALK)
        if (options("Yes, of course. I'd be happy to help.", "Not right now.", title = "Start Hazeel Cult?") != 1) {
            chatNpc("No wonder I'm the one with the big house, and you're the one on the streets.", facialExpression = FacialExpression.ANNOYED)
            return false
        }
        chatPlayer("Yes, of course. I'd be happy to help.")
        chatNpc("Excellent! I suggest you start looking near the cave entrance, in the forest south of here. That's where they hang out.")
        chatPlayer("How do you know that?", facialExpression = FacialExpression.THINK)
        chatNpc("My old butler, Higson, once followed them to their hideout there. Unfortunately, the next night he died in his sleep.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("A replacement arrived the next day. He's been great: cooks an excellent broth!")
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.CLIVET,
                journal = listOf("I should find ${red("Clivet")} in the caves south of the Carnillean", "manor."),
                done = listOf("I refused to join Clivet's cult. He fled on his raft."),
                place = "the caves south of the manor",
                location = CLIVET_POST,
                talk = { chooseSide() },
            ),
            QuestStep(
                npc = Npcs.CLIVET,
                journal = listOf("I must set the ${red("sewer valves")}, take the ${red("raft")} and defeat", "${red("Alomone")} (level 13) in the cult's hideout."),
                done = listOf("I defeated Alomone and took the Carnillean armour."),
                place = "the cult's hideout",
                location = ALOMONE_FIGHT,
                tip = "Alomone is only level 13: normal food is enough. $VALVE_TIP",
                gives = listOf(Items.CARNILLEAN_ARMOUR to 1),
                fight = QuestFight(Npcs.ALOMONE, "Alomone", 13, ALOMONE_FIGHT, "You will never leave here alive!"),
                talk = {
                    chatNpc("Oh no... not you again. You will never find our hideout!", facialExpression = FacialExpression.ANGRY)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.CERIL_CARNILLEAN,
                journal = listOf("I should return the ${red("Carnillean armour")} to ${red("Ceril Carnillean")}."),
                done = listOf("I returned the Carnillean armour to Ceril."),
                place = "East Ardougne",
                location = CERIL_POST,
                // An account that stood on this stage before the full quest existed: the old hand-in still finishes it.
                talk = {
                    if (!player.inventory.contains(Items.CARNILLEAN_ARMOUR)) {
                        chatNpc("You have not brought the armour yet.", facialExpression = FacialExpression.WORRIED)
                        false
                    } else {
                        chatNpc("My family's armour! Thank you - take these 2,000 coins as a reward.", facialExpression = FacialExpression.HAPPY)
                        true
                    }
                },
            ),
        )

    fun isCult(player: Player): Boolean = player.attr[sideKey] == CULT

    fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..3) return null
        val saved = player.attr[progressKey]?.let { name -> Progress.values().firstOrNull { it.name == name } }
        val fits = when (stage) {
            1 -> saved == Progress.CLIVET
            2 -> saved == Progress.ALOMONE
            else -> saved != null && saved != Progress.CLIVET && saved != Progress.ALOMONE
        }
        if (fits) return saved
        return when (stage) {
            1 -> Progress.CLIVET
            2 -> Progress.ALOMONE
            else -> Progress.LEGACY_FINISH
        }
    }

    private fun advance(player: Player, next: Progress, step: Int = stage(player)) {
        player.attr[progressKey] = next.name
        if (stage(player) != step) setStage(player, step)
        player.message("Your quest journal has been updated: Hazeel Cult.")
        QuestHelper.start(player)
    }

    override fun onStepDone(player: Player, stage: Int) {
        when (stage) {
            1 -> {
                player.attr[sideKey] = CARNILLEAN
                player.attr[progressKey] = Progress.ALOMONE.name
            }
            2 -> player.attr[progressKey] = Progress.ARMOUR.name
        }
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(sideKey)
        player.attr.remove(valveKey)
        dismissAlomone(player)
    }

    private fun clue(npc: Int, line: String, place: String, tile: Tile, tip: String? = null) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = tip)

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            Progress.CLIVET -> steps[0]
            Progress.ALOMONE -> steps[1]
            Progress.ARMOUR, Progress.LEGACY_FINISH -> steps[2]
            Progress.EVIDENCE -> clue(-1, "Search the butler's wardrobe upstairs for proof against Jones.", "the Carnillean manor, first floor", jonesWardrobe)
            Progress.POISON -> clue(-1, "Use Clivet's poison on the range in the manor's cellar kitchen.", "the Carnillean cellar", kitchenRange)
            Progress.REPORT -> clue(Npcs.CLIVET, "Tell Clivet the poison is in the food.", "the caves south of the manor", CLIVET_POST)
            Progress.HIDEOUT -> clue(Npcs.ALOMONE, "Set the sewer valves and take the raft to Alomone.", "the cult's hideout", hideout, VALVE_TIP)
            Progress.SCROLL -> if (player.inventory.contains(Items.CHEST_KEY_2404)) {
                clue(-1, "Knock at the wall upstairs, climb the ladder and open the chest.", "the Carnillean manor, top floor", scrollChest)
            } else {
                clue(-1, "Search the crate in the manor's cellar kitchen for a key.", "the Carnillean cellar", keyCrate)
            }
            Progress.RETURN_SCROLL -> clue(Npcs.ALOMONE, "Bring Hazeel's scroll to Alomone.", "the cult's hideout", hideout, VALVE_TIP)
            null -> super.helperStep(player, stage)
        }

    /** What is behind the player on the side they chose, for the journal. */
    private fun history(player: Player, stage: Int): List<String> {
        val current = progress(player, stage) ?: return emptyList()
        if (!isCult(player)) {
            return steps.take(stage - 1).flatMap { it.done } +
                if (current == Progress.EVIDENCE) listOf("Ceril took the armour, but he does not believe that Jones is a cultist.") else emptyList()
        }
        val lines = mutableListOf("I joined Clivet and the cult of Hazeel.")
        if (current.ordinal >= Progress.REPORT.ordinal) lines += "I poisoned the Carnilleans' food."
        if (current.ordinal >= Progress.HIDEOUT.ordinal) lines += "Clivet gave me the Mark of Hazeel."
        if (current.ordinal >= Progress.SCROLL.ordinal) lines += "Alomone asked me to find Hazeel's scroll in the manor."
        if (current.ordinal >= Progress.RETURN_SCROLL.ordinal) lines += "I found Hazeel's scroll in a hidden chest."
        return lines
    }

    override fun getObjective(player: Player, stage: Int): QuestStage =
        if (stage in 1 until completedValue) {
            QuestStage(history(player, stage) + helperStep(player, stage)?.journal.orEmpty())
        } else {
            super.getObjective(player, stage)
        }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val current = progress(player, stage) ?: return null
        return when (npc) {
            Npcs.CERIL_CARNILLEAN -> when (current) {
                Progress.ARMOUR -> ({ returnArmour() })
                Progress.EVIDENCE -> ({
                    chatNpc("What do you want now, you scoundrel?", facialExpression = FacialExpression.ANGRY)
                    chatPlayer("I need evidence that Jones is involved with the cult.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("Then don't return until you have some!", facialExpression = FacialExpression.ANNOYED)
                })
                Progress.POISON -> ({
                    chatNpc("Have you had any luck yet?", facialExpression = FacialExpression.THINK)
                    chatPlayer("I'm still working on it.", facialExpression = FacialExpression.CALM_TALK)
                })
                Progress.REPORT, Progress.HIDEOUT, Progress.SCROLL -> ({
                    chatNpc("Oh, cruel world! Scruffy...I knew you well. I just don't think I can go on without...", facialExpression = FacialExpression.SAD)
                    chatPlayer("Loosen up already! It was only a dog.", facialExpression = FacialExpression.ANNOYED)
                })
                Progress.RETURN_SCROLL -> ({
                    chatPlayer("Hello, Ceril. How's things?", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("SIR Ceril! SIR! And I'm not sure, but I think the thieves have been back in my house.", facialExpression = FacialExpression.ANNOYED)
                    chatPlayer("Oh - heh - okay then.", facialExpression = FacialExpression.CALM_TALK)
                })
                else -> null
            }
            Npcs.CLIVET -> when (current) {
                Progress.POISON -> ({ poisonMission() })
                Progress.REPORT -> ({ giveMark() })
                Progress.HIDEOUT, Progress.SCROLL, Progress.RETURN_SCROLL -> ({ clivetAsCultist() })
                Progress.EVIDENCE -> ({ chatNpc("Oh no... not you again. You will never find our hideout!", facialExpression = FacialExpression.ANGRY) })
                else -> null
            }
            Npcs.ALOMONE -> when (current) {
                Progress.ALOMONE -> ({ chatNpc("You have crossed my path too many times. Prepare to die!", facialExpression = FacialExpression.ANGRY) })
                Progress.HIDEOUT -> ({ alomoneBriefing() })
                Progress.SCROLL -> ({
                    chatPlayer("Hello Alomone.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("Hazeel has waited long enough to return! It is IMPERATIVE you find that spell!", facialExpression = FacialExpression.ANNOYED)
                    chatPlayer("Yeah, yeah, I'm on it.", facialExpression = FacialExpression.ANNOYED)
                })
                Progress.RETURN_SCROLL -> ({ reviveHazeel() })
                else -> null
            }
            Npcs.BUTLER_JONES -> if (isCult(player) && (current == Progress.SCROLL || current == Progress.RETURN_SCROLL)) {
                ({
                    chatNpc("Hello again, friend. Our cause is one and the same; the sooner Lord Hazeel is avenged the better!")
                    chatPlayer("Do you know where the scroll with the enchantment is?", facialExpression = FacialExpression.THINK)
                    chatNpc("No idea. I KNOW it's somewhere in this house, but I've searched high and low!", facialExpression = FacialExpression.CALM_TALK)
                    if (this.player.inventory.contains(Items.HAZEEL_SCROLL)) chatNpc("You have it! Quick, get it back to our hideout!")
                })
            } else {
                null
            }
            else -> null
        }
    }

    // ------------------------------------------------------------------------------------------------ Clivet

    /** Step 1: true when the player refuses the cult (Ceril's side, the step is done); joining writes the cult side itself. */
    private suspend fun QueueTask.chooseSide(): Boolean {
        chatPlayer("Do you know the Carnilleans?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("You mind your business, I'll mind mine.", facialExpression = FacialExpression.ANNOYED)
        chatPlayer("Look, I KNOW you're hiding something. I've heard there's a cult hideout down here.", facialExpression = FacialExpression.ANNOYED)
        chatNpc("That two-faced snob has made you fall for his propaganda. There is a lot more to the Carnilleans than meets the eye. Do you want to know the truth?", facialExpression = FacialExpression.ANNOYED)
        if (options("What do you mean?", "Not just now, thanks.") != 1) {
            chatNpc("Then leave, fool!", facialExpression = FacialExpression.ANGRY)
            return false
        }
        chatNpc("The Carnillean home was built by Lord Hazeel, one of the Mahjarrat followers of Zamorak.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Saradominists stormed his home, tortured and butchered his loyal followers, then the Carnilleans claimed it as their own.", facialExpression = FacialExpression.ANGRY)
        chatNpc("Lord Hazeel prepared for his return. Join us and assist in his restoration, and you will be bestowed with treasures.", facialExpression = FacialExpression.CALM_TALK)
        if (options("I will never help you.", "So, what would I have to do?") == 1) return refuseCult()
        chatPlayer("So what would I have to do?", facialExpression = FacialExpression.THINK)
        chatNpc("You must prove your loyalty. Killing one of the Carnillean household should be sufficient proof.", facialExpression = FacialExpression.CALM_TALK)
        if (options("No. I won't do it.", "Okay, count me in.") == 1) return refuseCult()
        chatPlayer("Okay, count me in.", facialExpression = FacialExpression.CALM_TALK)
        if (!player.inventory.hasSpace) {
            chatNpc("Clear some space in your inventory, and I shall tell you.", facialExpression = FacialExpression.ANNOYED)
            return false
        }
        if (progress(player) != Progress.CLIVET) return false
        chatNpc("Excellent. It takes a rare character to see through the cursed Carnillean lies.")
        joinCult(player)
        itemMessageBox("Clivet gives you some poison.", Items.POISON)
        chatNpc("Pour it into their food and, once the deed is done, return here.", facialExpression = FacialExpression.CALM_TALK)
        return false
    }

    private suspend fun QueueTask.refuseCult(): Boolean {
        chatPlayer("I will never help you.", facialExpression = FacialExpression.ANGRY)
        chatNpc("Then you are a fool. You will never know the glories you could have tasted as one of us!", facialExpression = FacialExpression.ANGRY)
        messageBox("Clivet will not help you. The cult's hideout lies up the sewer: set the five sewer valves above ground and take his raft.")
        return progress(player) == Progress.CLIVET
    }

    /** "Okay, count me in": the cult side skips the fight step (stage 2) for good. */
    fun joinCult(player: Player) {
        player.attr[sideKey] = CULT
        if (Possessions.count(player, Items.POISON) == 0) FoundationRewards.grant(player, Items.POISON, 1)
        advance(player, Progress.POISON, 3)
    }

    private suspend fun QueueTask.poisonMission() {
        chatPlayer("Hello there.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("You have a mission with us. Go to the Carnillean household and poison their meal to prove your loyalty.", facialExpression = FacialExpression.ANNOYED)
        if (Possessions.count(player, Items.POISON) == 0) {
            chatPlayer("I need some more poison.", facialExpression = FacialExpression.WORRIED)
            chatNpc("Fool! Be more careful with it this time.", facialExpression = FacialExpression.ANGRY)
            FoundationRewards.grant(player, Items.POISON, 1)
            itemMessageBox("Clivet gives you some poison.", Items.POISON)
        }
    }

    private suspend fun QueueTask.giveMark() {
        chatPlayer("I poured the poison into the Carnilleans' meal as requested.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("We heard all about it. The food was fed to the family dog rather than one of the family members.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Nonetheless, you have proved your loyalty and will be rewarded when Hazeel is revived!")
        chatPlayer("So what's next?", facialExpression = FacialExpression.THINK)
        chatNpc("Wear this amulet. It is the Mark of Hazeel, and the key to finding our hideout.", facialExpression = FacialExpression.CALM_TALK)
        if (progress(player) != Progress.REPORT) return
        if (Possessions.count(player, Items.HAZEELS_MARK) == 0) FoundationRewards.grant(player, Items.HAZEELS_MARK, 1)
        advance(player, Progress.HIDEOUT)
        itemMessageBox("Clivet gives you the Mark of Hazeel.", Items.HAZEELS_MARK)
        chatNpc("Set each sewer valve to follow the amulet's design, then take the raft to Alomone.", facialExpression = FacialExpression.CALM_TALK)
    }

    private suspend fun QueueTask.clivetAsCultist() {
        chatPlayer("Hello.", facialExpression = FacialExpression.CALM_TALK)
        if (player.inventory.contains(Items.HAZEEL_SCROLL)) {
            chatNpc("At last! Quickly, take the scroll to Alomone so that we may begin the ritual!")
        } else {
            chatNpc("All we need is Hazeel's magical scroll to bring him forth once more to this world.", facialExpression = FacialExpression.CALM_TALK)
        }
        if (Possessions.count(player, Items.HAZEELS_MARK) == 0) {
            chatPlayer("I've lost my Mark of Hazeel.", facialExpression = FacialExpression.WORRIED)
            FoundationRewards.grant(player, Items.HAZEELS_MARK, 1)
            chatNpc("Here, take this.", facialExpression = FacialExpression.CALM_TALK)
        }
    }

    // ------------------------------------------------------------------------------------------------ Ceril (his side)

    private suspend fun QueueTask.returnArmour() {
        if (!player.inventory.contains(Items.CARNILLEAN_ARMOUR)) {
            chatNpc("Have you recovered my armour?", facialExpression = FacialExpression.THINK)
            chatPlayer("I defeated Alomone, but I don't have the armour with me.", facialExpression = FacialExpression.WORRIED)
            if (FoundationRewards.waitingInBank(player, listOf(Items.CARNILLEAN_ARMOUR))) chatNpc(FoundationRewards.IN_BANK_LINE)
            return
        }
        chatPlayer("I've killed the cult leader, and he dropped your armour!")
        chatNpc("Well done! I must say that I am very impressed. Come on, hand it over.")
        chatNpc("Before we send you on your way with your payment, I'll just get Jones to whip you up a batch of his special broth.", facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("I'd rather not. I overheard the cultists talking, and apparently Jones is in league with them.", facialExpression = FacialExpression.WORRIED)
        chatNpc("JONES! Get over here! We're going to blooming-well sort this out, once and for all!", facialExpression = FacialExpression.ANGRY)
        chatNpc("It wasn't me, m'lud. I am, as you know, a loyal servant.", npc = Npcs.BUTLER_JONES, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("I cannot fathom why this scoundrel would accuse you of such a crime without evidence to back it up.", facialExpression = FacialExpression.ANNOYED)
        chatNpc("I gave my word to reward you, but I must also compensate Jones for this terrible slander.", facialExpression = FacialExpression.CALM_TALK)
        if (progress(player) != Progress.ARMOUR || !player.inventory.remove(Items.CARNILLEAN_ARMOUR).hasSucceeded()) return
        FoundationRewards.grant(player, Items.COINS_995, 5)
        advance(player, Progress.EVIDENCE)
        messageBox("Sir Ceril gives you 5 coins.", "Sir Ceril gives Jones 1,995 coins.")
        chatNpc("Now take it and leave, you scoundrel! Don't darken my doorstep again!", facialExpression = FacialExpression.ANGRY)
        chatNpc("Don't worry, m'lud, this fool won't be bothering us any more.", npc = Npcs.BUTLER_JONES)
        messageBox("Jones smirks at you.", "You are going to need more than words to prove his treachery.")
    }

    /** The wardrobe in the butler's room: the proof that ends Ceril's side. */
    fun openWardrobe(player: Player, tile: Tile) {
        if (!tile.sameAs(jonesWardrobe) || isCult(player) || progress(player) != Progress.EVIDENCE) {
            player.message("You search the wardrobe but find nothing of interest.")
            return
        }
        player.queue { exposeJones() }
    }

    private suspend fun QueueTask.exposeJones() {
        messageBox("You search the wardrobe thoroughly.", "You find a bottle of poison and a mysterious amulet.")
        chatPlayer("Ceril!", facialExpression = FacialExpression.SHOCK)
        chatNpc("What do you want now, you scoundrel?", npc = Npcs.CERIL_CARNILLEAN, facialExpression = FacialExpression.ANGRY)
        chatPlayer("Look what I've found in the wardrobe!", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("I don't believe it! Poison! JONES!", npc = Npcs.CERIL_CARNILLEAN, facialExpression = FacialExpression.SHOCK)
        chatNpc("P-p-poison? Oh, it's for killing rats. I am but a loyal butler, sir.", npc = Npcs.BUTLER_JONES, facialExpression = FacialExpression.WORRIED)
        chatNpc("Rats, eh? Fair enough. Sorry to have doubted you, old boy.", npc = Npcs.CERIL_CARNILLEAN, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Then how about this amulet?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("I've seen this before! The thieves that broke in wore identical amulets! Jones! We trusted you!", npc = Npcs.CERIL_CARNILLEAN, facialExpression = FacialExpression.SHOCK)
        chatNpc("You senile old fool. It was all too easy! I should have killed you and your pathetic family weeks ago!", npc = Npcs.BUTLER_JONES, facialExpression = FacialExpression.ANGRY)
        chatNpc("Guard! Take him away. Attempted murder and burglary.", npc = Npcs.CERIL_CARNILLEAN, facialExpression = FacialExpression.ANGRY)
        chatNpc("You and your family will pay dearly for this. Glory to Hazeel! All praise Zamorak!", npc = Npcs.BUTLER_JONES, facialExpression = FacialExpression.ANGRY)
        chatNpc("It looks like I am indebted to you! I apologise for my harshness before.", npc = Npcs.CERIL_CARNILLEAN)
        if (progress(player) != Progress.EVIDENCE) return
        FoundationQuests.completeStep(player, HazeelCult, 3)
    }

    // ------------------------------------------------------------------------------------------------ sewer

    /** Bit n = valve n (west to east) stands the way the amulet shows. */
    fun valvesSet(player: Player): Int = Integer.bitCount(player.attr[valveKey] ?: 0)

    fun turnValve(player: Player, obj: Int, right: Boolean) {
        val index = valves.indexOfFirst { it.first == obj }
        if (index < 0) return
        if (stage(player) == 0) {
            player.message("You have no reason to alter the sewer flow.")
            return
        }
        val mask = player.attr[valveKey] ?: 0
        val bit = 1 shl index
        player.attr[valveKey] = if (right == valves[index].second) mask or bit else mask and bit.inv()
        player.message("You turn the valve to the ${if (right) "right" else "left"}. Beneath your feet you hear the sudden sound of rushing water.")
    }

    fun boardRaft(player: Player, raft: Tile) {
        if (!raft.isWithinRadius(raftStart, 4)) {
            player.message("The raft flows back to the cave entrance.")
            player.moveTo(raftStart) // NOT-QUEST-TRAVEL: the raft and the passage inside the sewer
            return
        }
        if (stage(player) < 2) {
            player.message("You should speak to Clivet before using his raft.")
            return
        }
        val set = valvesSet(player)
        if (set == 0) {
            player.message("The current is flowing against the raft. It won't move.")
            return
        }
        if (set == 5) {
            player.message("The raft washes up the sewer until it reaches the end of the passage.")
        } else {
            val island = listOf("first", "second", "fourth", "third")[set - 1]
            player.message("The raft washes up the sewer and stops at the $island island. You'll need to find the right combination of the five sewer valves above if you want to go further.")
        }
        player.moveTo(raftStops[set - 1]) // NOT-QUEST-TRAVEL: the raft and the passage inside the sewer
    }

    // ------------------------------------------------------------------------------------------------ Hazeel's side

    fun pourPoison(player: Player) {
        if (!isCult(player) || progress(player) != Progress.POISON) {
            player.message("That's not what you need to put in the food.")
            return
        }
        if (!player.inventory.remove(Items.POISON).hasSucceeded()) return
        advance(player, Progress.REPORT)
        player.queue { itemMessageBox("You pour the poison into the pot. The poison dissolves into the soup. The chef does not seem to be paying attention.", Items.POISON) }
    }

    /** Alomone as a cultist's own, peaceful npc in the hideout (Ceril's side meets him as the quest fight). */
    fun revealAlomone(player: Player) {
        if (!isCult(player) || player.tile.height != hideout.height || !player.tile.isWithinRadius(hideout, 32)) return
        val current = progress(player)
        if (!isFinished(player) && current != Progress.HIDEOUT && current != Progress.SCROLL && current != Progress.RETURN_SCROLL) return
        val standing = player.attr[alomone]
        if (standing != null && standing.isSpawned() && standing.isAlive()) return
        val actor = Npc(player, Npcs.ALOMONE, hideout, player.world).apply { respawnOverride = false }
        if (player.world.spawn(actor)) player.attr[alomone] = actor
    }

    fun dismissAlomone(player: Player) {
        val actor = player.attr[alomone]
        if (actor?.isSpawned() == true) player.world.remove(actor)
        player.attr.remove(alomone)
    }

    private suspend fun QueueTask.alomoneBriefing() {
        chatPlayer("Hi there.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Clivet told me of your desire to join our glorious attempt to revive the mighty Hazeel.")
        chatNpc("We require the ancient words that will restore his weakened body. Hazeel hid a powerful magical scroll within his home.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The words are hidden within the Carnillean mansion. Our agent Jones has been unable to locate the scroll.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Go back to the mansion and find the enchantment so that we can restore Hazeel!", facialExpression = FacialExpression.CALM_TALK)
        if (progress(player) == Progress.HIDEOUT) advance(player, Progress.SCROLL)
    }

    private fun seeksScroll(player: Player): Boolean =
        isCult(player) && progress(player).let { it == Progress.SCROLL || it == Progress.RETURN_SCROLL }

    fun searchCrate(player: Player, tile: Tile) {
        if (!tile.sameAs(keyCrate) || !seeksScroll(player)) {
            player.message("You search the crate but find nothing interesting.")
            return
        }
        if (Possessions.count(player, Items.CHEST_KEY_2404) > 0 || Possessions.count(player, Items.HAZEEL_SCROLL) > 0) {
            player.message("You search the crate but find nothing else.")
            return
        }
        FoundationRewards.grant(player, Items.CHEST_KEY_2404, 1)
        player.message("You find a small key hidden at the bottom of the crate.")
        QuestHelper.start(player)
    }

    fun knockWall(player: Player, tile: Tile) {
        if (tile.height != secretWallSouth.height || tile.x != secretWallSouth.x || tile.z !in secretWallSouth.z..secretWallNorth.z || !seeksScroll(player)) {
            player.message("You knock on the wall. It sounds solid.")
            return
        }
        player.message("You find a secret passageway.")
        player.moveTo(if (player.tile.z <= secretWallSouth.z) secretWallNorth else secretWallSouth) // NOT-QUEST-TRAVEL: the raft and the passage inside the sewer
    }

    fun openChest(player: Player, tile: Tile) {
        if (!tile.sameAs(scrollChest) || !seeksScroll(player)) {
            player.message("The chest is locked.")
            return
        }
        if (Possessions.count(player, Items.HAZEEL_SCROLL) > 0) {
            player.message("The chest is empty.")
            return
        }
        if (!player.inventory.remove(Items.CHEST_KEY_2404).hasSucceeded()) {
            player.message("The chest is locked. You need a key to open it.")
            return
        }
        FoundationRewards.grant(player, Items.HAZEEL_SCROLL, 1)
        if (progress(player) == Progress.SCROLL) advance(player, Progress.RETURN_SCROLL)
        player.queue { itemMessageBox("You unlock the chest and find Hazeel's scroll inside.", Items.HAZEEL_SCROLL) }
    }

    private suspend fun QueueTask.reviveHazeel() {
        chatNpc("Have you brought me the scroll of restoration to complete the ritual?", facialExpression = FacialExpression.THINK)
        if (!player.inventory.contains(Items.HAZEEL_SCROLL)) {
            chatPlayer("Nope, sorry.", facialExpression = FacialExpression.WORRIED)
            chatNpc("You must find it and bring it to me! Without it we cannot revive Hazeel!", facialExpression = FacialExpression.ANGRY)
            return
        }
        chatPlayer("Yep. Got it right here.")
        itemMessageBox("You show Alomone the scroll of Hazeel.", Items.HAZEEL_SCROLL)
        chatNpc("Yes...YES! With the words in this scroll, our Lord shall return and bring destruction to our enemies!")
        chatNpc("Lord Hazeel...Lord Zamorak...I call upon the powers of evil, the forces of chaos, the strength of hatred...", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Dintenta! Sententa! Retenta! Q'exjta! Ia! Dysmenta junque fammatio svelken! SOLOMENT!", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("My loyal followers. I have pride in you all. Never did I expect to return to this land.", npc = Npcs.HAZEEL, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Adventurer, your cunning and treachery mark you as a friend to the Mahjarrat. I offer you my thanks.", npc = Npcs.HAZEEL, facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("Can I have a reward now too?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Your insolence shall be overlooked this time. I shall reward you with wealth such as you deserve.", npc = Npcs.HAZEEL, facialExpression = FacialExpression.ANNOYED)
        chatNpc("Now I must join my fellow Mahjarrat in the north to regain my strength and powers. Much blood shall flow across these lands!", npc = Npcs.HAZEEL, facialExpression = FacialExpression.CALM_TALK)
        if (progress(player) != Progress.RETURN_SCROLL || !player.inventory.remove(Items.HAZEEL_SCROLL).hasSucceeded()) return
        FoundationQuests.completeStep(player, HazeelCult, 3)
    }

    // ------------------------------------------------------------------------------------------------ small talk

    /** Alomone with no quest business left (a cultist after the quest). */
    suspend fun QueueTask.alomoneIdle() {
        chatPlayer("Hello again.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Now Lord Hazeel is returned unto us, we await his strength so that we may smite our enemies!", npc = Npcs.ALOMONE)
    }

    suspend fun QueueTask.jonesIdle() {
        if (isFinished(player) && isCult(player)) {
            chatPlayer("Hello Jones.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("It's an honour to be in your presence again, adventurer. I hope things are well.", npc = Npcs.BUTLER_JONES)
            return
        }
        chatPlayer("Hello. What is this building?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("This is the home of Sir Ceril Carnillean. You're welcome to look around, but I'll have to keep an eye on you.", npc = Npcs.BUTLER_JONES, facialExpression = FacialExpression.CALM_TALK)
        chatNpc("We've been having a problem with thieves and strange cultists coming out of the forest.", npc = Npcs.BUTLER_JONES, facialExpression = FacialExpression.CALM_TALK)
    }
}
