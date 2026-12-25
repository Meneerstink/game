package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestLamp
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q11: The Fremennik Isles (bracket 51-70). OSRS Wiki: The Fremennik Trials, Construction 20 (boostable).
// QUESTS-VOLLEDIG: the whole OSRS route (TSPS-241 TheFremennikIsles.Quest.js, OSRS Wiki) inside the five saved steps of the old short
// version: [FremennikIsles.Progress] is the finer progress, the conversations and work are in FremennikIslesTasks.kt.
// ONTGR: Helm of Neitiznot is worn after the quest (OsrsQuestRequirements.WEAR) and bought from Mawnis for 50,000 coins.

private val MORD_POST = Tile(2644, 3709, 0)
internal val GJUKI_POST = Tile(2407, 3802, 0)
internal val MAWNIS_POST = Tile(2335, 3799, 0)
internal val SLUG_POST = Tile(2336, 3811, 0)
/** On the troll island, in front of the eastern cave mouth 21584. */
val TROLL_CAVE = Tile(2401, 3887, 0)
/** The Ice Troll King's part of the cave, south of the rope bridge 21316/21317. */
internal val TROLL_KING_LAIR = Tile(2392, 10244, 1)

object FremennikIsles : ShortQuest(
    name = "The Fremennik Isles",
    startPoint = "Speak to Mord Gunnars at the northernmost dock in Rellekka.",
    rewards = "1 Quest Point, 5,000 Construction and Crafting XP, 10,000 Woodcutting XP, two lamps of 10,000 combat XP, the Helm of Neitiznot.",
    pointReward = 1,
    questId = Varbits.THE_FREMENNIK_ISLES_PROGRESS,
    slot = 118,
    completedValue = 6, // internal: steps.size + 1 (ownSteps)
    usesVarbits = true,
    startNpc = Npcs.MORD_GUNNARS,
    startNpcName = "Mord Gunnars",
    startPlace = "the northern docks of Rellekka",
    startLocation = MORD_POST,
) {
    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.CONSTRUCTION to 20),
            quests = listOf("The Fremennik Trials"),
            boostable = setOf(Skills.CONSTRUCTION),
            extra = listOf("Must be able to defeat a level 122 Ice Troll King."),
        )

    override val recommendation = Recommendation.combat(50)

    override val reward =
        QuestReward(
            icon = Items.HELM_OF_NEITIZNOT,
            xp = listOf(Skills.CONSTRUCTION to 5_000.0, Skills.CRAFTING to 5_000.0, Skills.WOODCUTTING to 10_000.0),
            lamps =
                listOf(
                    QuestLamp(10_000, listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.CONSTITUTION), 1, "Fremennik Isles combat"),
                    QuestLamp(10_000, listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.CONSTITUTION), 1, "Fremennik Isles combat"),
                ),
            items = listOf(Items.HELM_OF_NEITIZNOT to 1),
            lines = listOf("5,000 Construction and Crafting XP", "10,000 Woodcutting XP", "Two lamps of 10,000 combat XP", "The Helm of Neitiznot", "Access to the isles of Neitiznot and Jatizso"),
        )

    /** In the order they are played, with the saved [step] each belongs to; the first of a step is where an old account continues. */
    enum class Progress(val step: Int, val place: String, val tile: Tile, vararg val journal: String) {
        TUNA(1, "Jatizso", GJUKI_POST, "I should bring a ${red("raw tuna")} to ${red("King Gjuki")} on Jatizso, for his", "cat Hrafn. Mord Gunnars sails there."),
        ORES(1, "Jatizso", GJUKI_POST, "I should bring the ${red("ores")} the king asked for to ${red("Thorkel")}, beside", "his throne."),
        SLUG(2, "Neitiznot", SLUG_POST, "The king wants me to spy on Neitiznot as a jester. The outfit is", "in the ${red("chest")} beside his throne. I should wear all of it, keep my", "hands empty and meet ${red("Slug Hemligssen")} on Neitiznot."),
        PERFORM(2, "Neitiznot", MAWNIS_POST, "I should perform for ${red("Mawnis Burowgar")} in the jester outfit and", "listen to what he says."),
        REPORT_SPY(2, "Neitiznot", SLUG_POST, "I should tell ${red("Slug Hemligssen")} what I heard."),
        ROPES(2, "Neitiznot", MAWNIS_POST, "${red("Mawnis Burowgar")} needs ${red("8 ropes")} for his bridges."),
        LOGS(2, "Neitiznot", MAWNIS_POST, "${red("Thakkrad")} needs ${red("8 split logs")}: arctic pine logs, split on a", "woodcutting stump with an axe (Woodcutting 56)."),
        BRIDGES(2, "Neitiznot", MAWNIS_POST, "I should repair the ${red("two rope bridges")} north of Neitiznot. Each", "needs 4 ropes, 4 split logs, a knife and Construction 20. Then", "I should tell ${red("Mawnis")}."),
        WINDOW_TAX(2, "Jatizso", GJUKI_POST, "${red("King Gjuki")} wants a tax on windows. I should collect it from ${red("Flosi")},", "${red("Keepa")}, ${red("Vanligga")}, ${red("Skuli")} and ${red("Raum")} and return to him."),
        BEARD_TAX(2, "Jatizso", GJUKI_POST, "Now he wants a tax on beards. I should collect it from ${red("Raum")},", "${red("Flosi")}, ${red("Hring")}, ${red("Skuli")} and ${red("Keepa")} and return to ${red("King Gjuki")}."),
        PERFORM_AGAIN(2, "Neitiznot", MAWNIS_POST, "I should perform for ${red("Mawnis Burowgar")} once more, in the full", "jester outfit with empty hands."),
        REPORT_AGAIN(2, "Neitiznot", SLUG_POST, "I should tell ${red("Slug Hemligssen")} what I heard this time."),
        DECREE(2, "Jatizso", GJUKI_POST, "I should report to ${red("King Gjuki")}."),
        DELIVER_DECREE(2, "Neitiznot", MAWNIS_POST, "I should bring the ${red("royal decree")} to ${red("Mawnis Burowgar")}."),
        ARMOUR(2, "Neitiznot", MAWNIS_POST, "To become Neitiznot's champion I need ${red("yak-hide armour")}: a top", "and legs. ${red("Thakkrad")} cures yak-hides for 5 coins each; sew them", "with a needle and thread (Crafting 46 and 43)."),
        SHIELD(2, "Neitiznot", MAWNIS_POST, "I need a ${red("Neitiznot shield")}: 2 arctic pine logs, a rope and a", "bronze nail on a woodcutting stump, with a hammer", "(Woodcutting 56). Then I should show ${red("Mawnis")}."),
        TROLLS(3, "the eastern troll cave", TROLL_CAVE, "I must kill ${red("10 ice trolls")} (level 74 up to 102) in the eastern", "cave on the troll island, over the bridges."),
        KING(4, "the eastern troll cave", TROLL_CAVE, "I must defeat the ${red("Ice Troll King")} (level 122) and take his head.", "He is over the rope bridge, deep in the eastern troll cave."),
        HEAD(5, "Neitiznot", MAWNIS_POST, "I should bring the ${red("decapitated head")} to ${red("Mawnis Burowgar")}."),
    }

    private val progressKey = AttributeKey<String>(persistenceKey = "fremennik_isles_progress")

    /** Without saved progress for this step (the old short version) the account continues at the matching point. */
    fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..5) return null
        player.attr[progressKey]?.let { saved -> Progress.values().firstOrNull { it.name == saved && it.step == stage } }?.let { return it }
        return Progress.values().first { it.step == stage }
    }

    internal fun moveOn(player: Player, next: Progress) {
        player.attr[progressKey] = next.name
        if (stage(player) != next.step) setStage(player, next.step)
        player.message("Your quest journal has been updated: <col=5861e9>The Fremennik Isles")
        QuestHelper.start(player)
    }

    /** At [from] or further, or finished. */
    fun reached(player: Player, from: Progress): Boolean = isFinished(player) || (progress(player)?.let { it >= from } ?: false)

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        FremennikIslesTasks.reset(player)
    }

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("I sail to Jatizso, the isle of King Gjuki Sorvott. He has a quarrel with Neitiznot, trolls on his doorstep and nobody to run his errands.", facialExpression = FacialExpression.CALM_TALK)
        if (options("I'll go to Jatizso.", "Not right now.", title = "Start The Fremennik Isles?") != 1) return false
        chatPlayer("I'll see what I can do.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Then bring him a raw tuna. His cat gets a hearing before anyone else does.", facialExpression = FacialExpression.HAPPY)
        return true
    }

    /** Only the fight and the end are ordinary steps; everything else goes through [extraDialogue]. */
    override val steps =
        listOf(
            QuestStep(npc = -1, journal = Progress.TUNA.journal.toList(), done = listOf("I fed the king's cat and brought his ores."), place = "Jatizso", location = GJUKI_POST),
            QuestStep(
                npc = -1,
                journal = Progress.SLUG.journal.toList(),
                done = listOf("I spied on Neitiznot, repaired its bridges, collected the king's", "taxes and became the champion of Neitiznot."),
                place = "Neitiznot",
                location = MAWNIS_POST,
            ),
            QuestStep(npc = -1, journal = Progress.TROLLS.journal.toList(), done = listOf("I killed ten ice trolls in their cave."), place = "the eastern troll cave", location = TROLL_CAVE, tip = "Bork Sigmundson in the cave gives you food and potions, once."),
            QuestStep(
                npc = -1,
                journal = Progress.KING.journal.toList(),
                done = listOf("I defeated the Ice Troll King and took his head."),
                place = "the eastern troll cave",
                location = TROLL_CAVE,
                gives = listOf(Items.DECAPITATED_HEAD_10842 to 1),
                tip = "The Ice Troll King hits very hard. Bring plenty of food.",
                fight = QuestFight(Npcs.ICE_TROLL_KING, "Ice Troll King", 122, TROLL_KING_LAIR, "You dare enter my lair?"),
            ),
            QuestStep(
                npc = Npcs.MAWNIS_BUROWGAR_5503,
                journal = Progress.HEAD.journal.toList(),
                done = listOf("Mawnis took the troll king's head and gave me the Helm", "of Neitiznot."),
                place = "Neitiznot",
                location = MAWNIS_POST,
                talk = {
                    // 4197 is the head the old short version handed out.
                    val head = listOf(Items.DECAPITATED_HEAD_10842, Items.DECAPITATED_HEAD).firstOrNull { player.inventory.contains(it) }
                    if (head == null) {
                        chatNpc("Bring me proof: the Ice Troll King's head.", facialExpression = FacialExpression.CALM_TALK)
                        if (FoundationRewards.waitingInBank(player, listOf(Items.DECAPITATED_HEAD_10842))) {
                            chatNpc(FoundationRewards.IN_BANK_LINE, facialExpression = FacialExpression.CALM_TALK)
                        } else if (!FremennikIslesTasks.owns(player, Items.DECAPITATED_HEAD_10842)) {
                            chatPlayer("I lost it on the way.", facialExpression = FacialExpression.WORRIED)
                            chatNpc("One of the honour guard picked it up. Here, and hold on to it.", facialExpression = FacialExpression.CALM_TALK)
                            FoundationRewards.grant(player, Items.DECAPITATED_HEAD_10842, 1)
                        }
                        false
                    } else {
                        FoundationRewards.handOver(this, head to 1) {
                            chatNpc("The troll king is dead! Neitiznot is in your debt. Take this helm of our people, champion.", facialExpression = FacialExpression.HAPPY)
                        }
                    }
                },
            ),
        )

    override fun helperStep(player: Player, stage: Int): QuestStep? {
        val now = progress(player, stage) ?: return steps.getOrNull(stage - 1)
        return QuestStep(-1, now.journal.toList(), emptyList(), now.place, now.tile, tip = steps[stage - 1].tip)
    }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val now = progress(player, stage) ?: return super.getObjective(player, stage)
        return QuestStage(steps.take(stage - 1).flatMap { it.done } + now.journal + FremennikIslesTasks.journalExtra(player, now))
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? =
        progress(player, stage)?.let { FremennikIslesTasks.dialogue(player, it, npc) }
}
