package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q15: Regicide (bracket 51-70). OSRS Wiki: Underground Pass (+ Biohazard, Plague City), Crafting 10 (not boostable),
// Agility 56 (boostable), "defeat a level 110 Tyras guard"; 3 QP, 13,750 Agility XP, 15,000 coins.
// ONTGR: the Dragon halberd is wielded after the quest (OsrsQuestRequirements.WEAR; 60 Attack and 30 Strength stay the item's own).
// QUESTS-VOLLEDIG 10: the whole route after Darkan's regicide package, inside the six saved steps of the old short version.
// Conversations of the elves and the camp: RegicideTalk.kt; well, tracks, catapult, messenger: RegicideWorld.kt; bomb: RegicideBomb.kt.

private val LATHAS_POST_R = Tile(2575, 3297, 1)
internal val ELF_TRACKER_POST = Tile(2262, 3151, 0)
internal val IORWERTH_POST = Tile(2204, 3252, 0)
internal val TRACKS_POST = Tile(2242, 3150, 0)
internal val GUARD_TILE = Tile(2230, 3149, 0)
internal val HINING_POST = Tile(2189, 3148, 0)
private val CHEMIST_POST_R = Tile(2932, 3212, 0)

object Regicide : ShortQuest(
    name = "Regicide",
    startPoint = "Speak to King Lathas in Ardougne Castle.",
    rewards = "3 Quest Points, 13,750 Agility XP, 15,000 coins, access to Tirannwn, the Dragon halberd.",
    pointReward = 3,
    questId = Varps.REGICIDE_PROGRESS,
    slot = 89,
    completedValue = 7, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.KING_LATHAS,
    startNpcName = "King Lathas",
    startPlace = "Ardougne Castle",
    startLocation = LATHAS_POST_R,
) {
    /** In the order they are played, with the saved [step] each belongs to. */
    enum class Progress(val step: Int) {
        ENTER_ISAFDAR(1), MEET_IORWERTH(1), MEET_TRACKER(1), GET_PENDANT(1), FIND_TRACKS(1),
        REPORT_TRACKS(2),
        FOLLOW_TRACKS(3),
        FIND_CAMP(4), REPORT_CAMP(4), PREPARE_BOMB(4), DESTROY_TENT(4),
        REPORT_DEATH(5),
        RETURN_TO_LATHAS(6), DELIVER_MESSAGE(6),
    }

    /** One saved bit each (keep the order). */
    enum class Flag { KINGS_MESSAGE, STILL_LOADED }

    private val progressKey = AttributeKey<String>(persistenceKey = "regicide_progress")
    private val flagKey = AttributeKey<Int>(persistenceKey = "regicide_flags")

    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.AGILITY to 56, Skills.CRAFTING to 10),
            quests = listOf("Underground Pass"),
            boostable = setOf(Skills.AGILITY),
            extra = listOf("Must be able to defeat a level 110 Tyras guard."),
        )

    override val recommendation = Recommendation.combat(60)

    override val reward =
        QuestReward(
            icon = Items.DRAGON_HALBERD,
            xp = listOf(Skills.AGILITY to 13_750.0),
            items = listOf(Items.COINS_995 to 15_000),
            lines = listOf("13,750 Agility XP", "15,000 coins", "Access to Tirannwn", "The Dragon halberd can be wielded"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatPlayer("You sent for me, my liege?")
        chatNpc("The Well of Voyage works again. It is time to move against my brother Tyras.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The elves in the west found his camp in the woods south of their city. They will help you, but they have battles of their own.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Go through the Underground Pass, kill Tyras, find an easier road home and report back to me. You will be well rewarded.", facialExpression = FacialExpression.WORRIED)
        if (options("I will find King Tyras.", "Not right now.", title = "Start Regicide?") != 1) return false
        chatPlayer("I will find King Tyras.", facialExpression = FacialExpression.CALM_TALK)
        player.inventory.remove(Items.KINGS_MESSAGE)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = -1,
                journal = listOf("I should enter the ${red("Well of Voyage")} in Iban's temple, at the end", "of the Underground Pass."),
                done = listOf("Lord Iorwerth sent me to his tracker, who trusted me once I", "showed the crystal pendant. I found tracks at the old camp."),
                place = "the Underground Pass entrance",
                location = Tile(2438, 3313, 0),
                tip = "Bring a bow, arrows, a rope, a spade, a tinderbox, antipoison and food.",
            ),
            QuestStep(
                npc = Npcs.ELF_TRACKER,
                journal = listOf("The tracks lead into dense woodland. I should ask the ${red("elf")}", "${red("tracker")} how to follow them."),
                done = listOf("The tracker taught me how to follow tracks through dense", "woodland."),
                place = "Tyras's old camp",
                location = ELF_TRACKER_POST,
                talk = {
                    chatPlayer("I found tracks to the west, but they disappear between the trees.")
                    chatNpc("These woods are full of hidden paths. Look for flattened grass, broken twigs and disturbed leaves.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("Now that you know what to look for, you can follow them.", facialExpression = FacialExpression.CALM_TALK)
                    chatPlayer("Thanks. I'll see what I can find.")
                    true
                },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should follow the ${red("tracks")} west through the dense woodland.", "A ${red("Tyras guard")} (level 110) may be waiting there."),
                done = listOf("I defeated the Tyras guard who blocked the path."),
                place = "Tyras's old camp",
                location = TRACKS_POST,
                tip = "A level 110 Tyras guard waits behind the trees. Bring food.",
                fight = QuestFight(Npcs.TYRAS_GUARD, "Tyras guard", 110, GUARD_TILE, "I see you making nice with that elf, traitor!", behindObstacle = true),
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should find ${red("Tyras's camp")} further west."),
                done = listOf("I found Tyras's camp and destroyed his tent with a barrel bomb."),
                place = "Tyras Camp",
                location = HINING_POST,
            ),
            QuestStep(
                npc = Npcs.LORD_IORWERTH,
                journal = listOf("I should tell ${red("Lord Iorwerth")} that Tyras is dead."),
                done = listOf("Lord Iorwerth gave me a sealed message for King Lathas."),
                place = "Lord Iorwerth's camp",
                location = IORWERTH_POST,
                gives = listOf(Items.IORWERTHS_MESSAGE to 1),
                talk = {
                    chatPlayer("Lord Iorwerth, the deed is done.")
                    chatNpc("My scouts saw his tent go up in flames. Your king will want proof. Give him this letter; he trusts my word.", facialExpression = FacialExpression.HAPPY)
                    giveUnique(player, Items.IORWERTHS_MESSAGE)
                    player.message("Lord Iorwerth hands you a scroll.")
                    chatNpc("You may go home through the Arandar pass, far to the north-east of these woods. The guards will open the gate for you.", facialExpression = FacialExpression.CALM_TALK)
                    chatPlayer("Thank you, my lord.")
                    true
                },
            ),
            QuestStep(
                npc = Npcs.KING_LATHAS,
                journal = listOf("I should deliver Lord Iorwerth's message to ${red("King Lathas")} and", "act as if nothing happened."),
                done = listOf("Arianwyn showed me the truth about my employers. King Lathas", "suspects nothing."),
                place = "Ardougne Castle",
                location = LATHAS_POST_R,
                talk = {
                    chatPlayer("My lord, Tyras is dead!")
                    chatNpc("Grand news indeed! You do have proof, I hope?", facialExpression = FacialExpression.HAPPY)
                    val letter = LETTERS.firstOrNull { player.inventory.contains(it) }
                    if (letter == null) {
                        chatPlayer("No, I have nothing with me.")
                        chatNpc("In this matter I can allow no doubt. Lord Iorwerth will surely confirm your story.", facialExpression = FacialExpression.WORRIED)
                        false
                    } else {
                        chatPlayer("Yes, a letter from Lord Iorwerth.")
                        messageBox("You hand the king the message. He looks at the seal and opens it.")
                        FoundationRewards.handOver(this, letter to 1) {
                            chatNpc("Yes... good... this will do nicely. You are proving to be very useful. Here is your reward; I'll send word when I need you again.", facialExpression = FacialExpression.HAPPY)
                        }
                    }
                },
            ),
        )

    /** The letter of the full version and the one the old short version handed out. */
    val LETTERS = listOf(Items.IORWERTHS_MESSAGE, Items.MESSAGE)

    // ---- progress -----------------------------------------------------------------------------------------------------------

    /** Without saved progress for this step (the old short version) the account continues at the matching point. */
    fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..6) return null
        player.attr[progressKey]?.let { saved -> Progress.values().firstOrNull { it.name == saved && it.step == stage } }?.let { return it }
        return Progress.values().first { it.step == stage }
    }

    /** True from [point] on, also after the quest. */
    fun reached(player: Player, point: Progress): Boolean = isFinished(player) || progress(player)?.let { it >= point } == true

    fun started(player: Player): Boolean = isFinished(player) || stage(player) > 0

    /** Moves the quest forward to [next]; never back and never without the quest started. */
    fun advance(player: Player, next: Progress) {
        val now = progress(player) ?: return
        if (now >= next) return
        player.attr[progressKey] = next.name
        if (stage(player) != next.step) setStage(player, next.step)
        player.message("Your quest journal has been updated: <col=5861e9>Regicide")
        QuestHelper.start(player)
    }

    fun has(player: Player, flag: Flag): Boolean = (player.attr[flagKey] ?: 0) and (1 shl flag.ordinal) != 0

    fun mark(player: Player, flag: Flag, on: Boolean = true) {
        val bit = 1 shl flag.ordinal
        val flags = player.attr[flagKey] ?: 0
        player.attr[flagKey] = if (on) flags or bit else flags and bit.inv()
    }

    fun owns(player: Player, item: Int): Boolean = Possessions.owns(player, setOf(item))

    /** A quest item the player has nowhere yet. */
    fun giveUnique(player: Player, item: Int): Boolean {
        if (owns(player, item)) return false
        FoundationRewards.grant(player, item, 1)
        return true
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(flagKey)
        RegicideBomb.forget(player)
        RegicideWorld.forget(player)
    }

    private fun clue(npc: Int, text: String, place: String, tile: Tile) = QuestStep(npc, listOf(text), emptyList(), place, tile)

    override fun helperStep(player: Player, stage: Int): QuestStep? {
        val iorwerth = { text: String -> clue(Npcs.LORD_IORWERTH, text, "Lord Iorwerth's camp", IORWERTH_POST) }
        val tracker = { text: String -> clue(Npcs.ELF_TRACKER, text, "Tyras's old camp", ELF_TRACKER_POST) }
        return when (progress(player, stage)) {
            Progress.MEET_IORWERTH -> iorwerth("Speak to Lord Iorwerth in the north-west of Isafdar.")
            Progress.MEET_TRACKER -> tracker("Speak to the elf tracker near Tyras's old camp.")
            Progress.GET_PENDANT ->
                if (owns(player, Items.CRYSTAL_PENDANT)) tracker("Show the crystal pendant to the elf tracker.") else iorwerth("Ask Lord Iorwerth for proof that he sent you.")
            Progress.FIND_TRACKS -> clue(-1, "Search the west side of the old camp for tracks.", "Tyras's old camp", TRACKS_POST)
            Progress.REPORT_CAMP -> iorwerth("Tell Lord Iorwerth where Tyras's camp is.")
            Progress.PREPARE_BOMB -> clue(Npcs.CHEMIST, "Show the Big book of bangs to the chemist.", "Rimmington", CHEMIST_POST_R)
            Progress.DESTROY_TENT -> clue(-1, "Make a barrel bomb and fire it with the catapult.", "Tyras Camp", RegicideWorld.CATAPULT_VIEW)
            Progress.RETURN_TO_LATHAS -> clue(-1, "Take the message to King Lathas.", "Ardougne Castle", LATHAS_POST_R)
            else -> steps.getOrNull(stage - 1)
        }
    }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val now = progress(player, stage) ?: return super.getObjective(player, stage)
        val parts =
            if (now != Progress.DESTROY_TENT) {
                emptyList()
            } else {
                listOf(
                    "Quicklime: limestone in a hot furnace, ground into a pot",
                    "Ground sulphur: from the swamp in Isafdar",
                    "Naphtha: coal tar, distilled in the still in Rimmington",
                    "Fuse: a strip of cloth, woven from four balls of wool",
                    "The catapult guard longs for a cooked rabbit",
                )
            }
        return QuestStage(steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty() + parts)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val now = progress(player, stage) ?: return null
        return when (npc) {
            Npcs.KING_LATHAS ->
                when {
                    now == Progress.DELIVER_MESSAGE -> null
                    now == Progress.RETURN_TO_LATHAS && LETTERS.any { player.inventory.contains(it) } -> ({ with(RegicideTalk) { arianwyn() } })
                    else -> ({ with(RegicideTalk) { lathas(now) } })
                }
            Npcs.ELF_TRACKER -> if (now == Progress.REPORT_TRACKS) null else ({ with(RegicideTalk) { tracker(now) } })
            Npcs.LORD_IORWERTH -> if (now == Progress.REPORT_DEATH) null else ({ with(RegicideTalk) { iorwerth(now) } })
            Npcs.GENERAL_HINING -> ({ with(RegicideTalk) { hining(now) } })
            Npcs.CHEMIST -> if (now == Progress.PREPARE_BOMB || now == Progress.DESTROY_TENT) ({ with(RegicideTalk) { chemist() } }) else null
            else -> null
        }
    }
}
