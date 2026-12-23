package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red
import gg.rsmod.plugins.content.quests.striked

// PROJECT48 Q10: The Fremennik Trials (bracket 51-70). OSRS Wiki: no skill requirements; 3 QP; 2,812.4 XP in ten skills.
// ONTGR: the four Fremennik helms need this quest to wear (items\osrs\OsrsQuestRequirements.WEAR).

private val BRUNDT_POST = Tile(2658, 3667, 0)
private val SIGLI_POST = Tile(2660, 3653, 0)
private val THORVALD_POST = Tile(2666, 3693, 0)
private val DRAUGEN_HUNT = Tile(2672, 3640, 0)

/** The cellar under Thorvald's ladder 34286. */
internal val KOSCHEI_ARENA = Tile(2663, 10092, 2)

object FremennikTrials : ShortQuest(
    name = "The Fremennik Trials",
    startPoint = "Speak to Brundt the Chieftain in the longhall in Rellekka.",
    rewards = "3 Quest Points, 2,812 XP in ten skills, access to Neitiznot, Jatizso, Miscellania and Etceteria, the Fremennik helms.",
    pointReward = 3,
    questId = Varps.THE_FREMENNIK_TRIALS_PROGRESS,
    slot = 49,
    completedValue = 6, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.BRUNDT_THE_CHIEFTAIN,
    startNpcName = "Brundt the Chieftain",
    startPlace = "the longhall in Rellekka",
    startLocation = BRUNDT_POST,
) {
    override val ownSteps: Boolean get() = true

    override val reward =
        QuestReward(
            icon = Items.BERSERKER_HELM,
            xp =
                listOf(
                    Skills.AGILITY, Skills.ATTACK, Skills.CRAFTING, Skills.DEFENCE, Skills.FISHING,
                    Skills.FLETCHING, Skills.CONSTITUTION, Skills.STRENGTH, Skills.THIEVING, Skills.WOODCUTTING,
                ).map { it to 2_812.4 },
            lines = listOf("2,812 XP in ten skills", "Access to Neitiznot, Jatizso, Miscellania and Etceteria", "The Fremennik helms can be worn"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc(
            "You are an outlander. If you wish to be one",
            "of us you must win the votes of the council",
            "of Rellekka. Prove yourself in the trials.",
            facialExpression = FacialExpression.CALM_TALK,
        )
        if (options("I'll prove myself.", "Not right now.", title = "Start The Fremennik Trials?") != 1) return false
        chatPlayer("I will win your votes.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Seven of us must vote for you: Manni, Olaf, Sigmund, Sigli, Swensen, Peer and Thorvald. Take their trials in any order you like.", facialExpression = FacialExpression.HAPPY)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.SIGLI_THE_HUNTSMAN,
                journal = listOf("I should speak to ${red("Sigli the Huntsman")} in Rellekka."),
                done = listOf("Sigli sent me to hunt the Draugen."),
                place = "Rellekka",
                location = SIGLI_POST,
                talk = {
                    chatNpc("Hunt the Draugen, the beast that stalks the fells", "east of town, and I will give you my vote.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.SIGLI_THE_HUNTSMAN,
                journal = listOf("I must defeat the ${red("Draugen")} (level 69) near Rellekka."),
                done = listOf("I slew the Draugen."),
                place = "east of Rellekka",
                location = DRAUGEN_HUNT,
                tip = "The Draugen hits hard. Bring food.",
                fight = QuestFight(Npcs.THE_DRAUGEN, "Draugen", 69, DRAUGEN_HUNT, "Raaah!"),
                talk = {
                    chatNpc("The Draugen haunts the land east of town.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.THORVALD_THE_WARRIOR,
                journal = listOf("I should speak to ${red("Thorvald the Warrior")} in Rellekka."),
                done = listOf("Thorvald told me to face Koschei the Deathless."),
                place = "Rellekka",
                location = THORVALD_POST,
                talk = {
                    chatNpc("Show me your courage: fight Koschei the Deathless", "in the cellar below the longhall.", facialExpression = FacialExpression.ANGRY)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.THORVALD_THE_WARRIOR,
                journal = listOf("I must defeat ${red("Koschei the Deathless")} (level 0) three times, each time stronger."),
                done = listOf("I defeated Koschei the Deathless."),
                place = "the cellar below the longhall",
                location = THORVALD_POST,
                tip = "Koschei comes back stronger twice; beat his third form to pass.",
                fight =
                    QuestFight(
                        Npcs.KOSCHEI_THE_DEATHLESS, "Koschei the Deathless", 0, KOSCHEI_ARENA, "You cannot kill me!",
                        chain =
                            listOf(
                                Npcs.KOSCHEI_THE_DEATHLESS_1291 to "I am still here!",
                                Npcs.KOSCHEI_THE_DEATHLESS_1292 to "Fool - I cannot die!",
                                // The fourth form (1293) only shows itself: QuestFights.FINALE (owner 22-11: passed after form 3).
                            ),
                    ),
                talk = {
                    chatNpc("Koschei waits in the cellar.", "Fight him bare-handed.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.BRUNDT_THE_CHIEFTAIN,
                journal = listOf("I should return to ${red("Brundt the Chieftain")} in the longhall."),
                done = listOf("Brundt declared me a Fremennik."),
                place = "the longhall in Rellekka",
                location = BRUNDT_POST,
                talk = {
                    chatNpc("You have the votes of the council. From today you", "are a Fremennik. Rellekka is open to you.", facialExpression = FacialExpression.HAPPY)
                    true
                },
            ),
        )

    // ---- the seven votes (FremennikCouncil) ---------------------------------------------------------------------------------------

    override fun onReset(player: Player) {
        FremennikCouncil.reset(player)
    }

    override fun onStepDone(player: Player, stage: Int) {
        when (stage) {
            2 -> {
                FremennikCouncil.set(player, "DRAUGEN_SLAIN")
                FremennikTasks.swap(player, listOf(Items.HUNTERS_TALISMAN), listOf(Items.HUNTERS_TALISMAN_3697))
            }
            4 -> FremennikCouncil.vote(player, FremennikCouncil.Trial.THORVALD)
        }
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? = FremennikCouncil.dialogue(player, npc)

    override fun helperStep(player: Player, stage: Int): QuestStep? {
        val trial = FremennikCouncil.next(player) ?: return steps.last()
        return QuestStep(trial.npc, listOf("${trial.title}: ${trial.task}."), emptyList(), "Rellekka", trial.post)
    }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        if (stage !in 1..5) return super.getObjective(player, stage)
        val lines = mutableListOf("I must win seven votes of the council of Rellekka.", "")
        for (trial in FremennikCouncil.Trial.values()) {
            val line = "${trial.title}: ${trial.task}."
            lines += if (FremennikCouncil.voted(player, trial)) striked(line) else line
        }
        if (FremennikCouncil.next(player) == null) lines += listOf("", "I have all the votes. I should return to ${red("Brundt the Chieftain")}.")
        return QuestStage(lines)
    }
}
