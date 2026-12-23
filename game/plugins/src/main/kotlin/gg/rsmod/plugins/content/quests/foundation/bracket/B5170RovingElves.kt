package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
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

// PROJECT48 Q16: Roving Elves (bracket 51-70). OSRS Wiki: Regicide, Waterfall Quest, Agility 56 (boostable), "defeat a level 84
// enemy"; 1 QP, 10,000 Strength XP, Crystal bow or Crystal shield with 500 charges.
// ONTGR: the Crystal bow and shield are wielded after the quest (OsrsQuestRequirements.WEAR).
// QUESTS-VOLLEDIG 11: the whole route (2009scape rovingelves, OSRS Wiki) inside the four saved steps of the old short version. The way
// into Glarial's tomb and to the chalice behind the waterfall: WaterfallDungeon.kt.

private val ISLWYN_POST = Tile(2290, 3143, 0)
private val ELUNED_POST = Tile(2292, 3141, 0)
internal val GLARIAL_TOMB = Tile(2555, 9843, 0)
private val GRAVESTONE = Tile(2557, 3444, 0)
private val WATERFALL_RAFT = Tile(2510, 3494, 0)
private val PLANTING_SPOT = Tile(2603, 9911, 0)
private val SEED_SPOT = Tile(2604, 9907, 0)

object RovingElves : ShortQuest(
    name = "Roving Elves",
    startPoint = "Speak to Islwyn in Isafdar.",
    rewards = "1 Quest Point, 10,000 Strength XP, a Crystal bow or Crystal shield, the right to wield them.",
    pointReward = 1,
    questId = Varps.ROVING_ELVES_PROGRESS,
    slot = 90,
    completedValue = 5, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.ISLWYN,
    startNpcName = "Islwyn",
    startPlace = "Isafdar",
    startLocation = ISLWYN_POST,
) {
    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.AGILITY to 56),
            quests = listOf("Regicide", "Waterfall Quest"),
            boostable = setOf(Skills.AGILITY),
            extra = listOf("Must be able to defeat a level 84 enemy."),
        )

    override val recommendation = Recommendation.combat(60)

    override val reward =
        QuestReward(
            icon = Items.CRYSTAL_BOW_OSRS,
            xp = listOf(Skills.STRENGTH to 10_000.0),
            lines = listOf("10,000 Strength XP", "A Crystal bow or a Crystal shield (your choice)", "The right to wield them"),
        )

    /** In the order they are played, with the saved [step] each belongs to. */
    enum class Progress(val step: Int) { MEET_ELUNED(1), GET_SEED(2), RETURN_SEED(3), PLANT_SEED(3), REPORT(4) }

    private val progressKey = AttributeKey<String>(persistenceKey = "roving_elves_progress")

    override suspend fun QueueTask.intro(): Boolean {
        chatPlayer("Hello there. You look troubled.")
        chatNpc("A human, this deep in the forest? Then you may be the help we have been waiting for.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Glarial, my partner's grandmother, was laid to rest near the great waterfall. Humans broke into her tomb and took her ashes to King Baxtorian.", facialExpression = FacialExpression.WORRIED)
        chatPlayer("That may have been me. I meant no harm.", facialExpression = FacialExpression.WORRIED)
        chatNpc("Then it is right that you put it straight. Her new resting place must be consecrated, or her spirit will never be free.", facialExpression = FacialExpression.CALM_TALK)
        if (options("I'll help her find peace.", "Not right now.", title = "Start Roving Elves?") != 1) return false
        chatPlayer("I'll help her find peace.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Thank you. Eluned knows the old ritual; ask her what to do.", facialExpression = FacialExpression.HAPPY)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.ELUNED_2376,
                journal = listOf("I should ask ${red("Eluned")}, who travels with Islwyn, about the", "consecration ritual."),
                done = listOf("Eluned told me to take the consecration seed from Glarial's", "old tomb."),
                place = "Isafdar",
                location = ELUNED_POST,
                talk = {
                    chatPlayer("Islwyn says you can teach me how to consecrate Glarial's new tomb.")
                    chatNpc("Every elven grave holds a crystal seed that keeps it hallowed. Hers still lies in the old tomb, and a guardian watches over it.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("Defeat the guardian, take the seed and bring it to me. I will charge it for the new tomb.", facialExpression = FacialExpression.CALM_TALK)
                    chatPlayer("How do I get into the old tomb?")
                    chatNpc("With her pebble, on the gravestone east of the waterfall. She was a woman of peace: carry no weapons, armour or runes there.", facialExpression = FacialExpression.WORRIED)
                    chatNpc("If you lost the pebble, the gnome Golrie in the cave below the Tree Gnome Village may have it.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = -1,
                journal =
                    listOf(
                        "I should use ${red("Glarial's pebble")} on her gravestone, east of the",
                        "waterfall, defeat the ${red("moss guardian")} (level 84) with my bare",
                        "hands and take the consecration seed. No weapons, armour,",
                        "ammunition or runes. ${red("Golrie")} has the pebble, in the cave below",
                        "the Tree Gnome Village.",
                    ),
                done = listOf("I defeated the moss guardian and took the consecration", "seed."),
                place = "Glarial's tomb",
                location = GRAVESTONE,
                gives = listOf(Items.CONSECRATION_SEED to 1),
                tip = "Bring good food and potions: you fight without weapons or armour.",
                fight = QuestFight(XNpcs.MOSS_GUARDIAN, "moss guardian", 84, GLARIAL_TOMB, "The tomb is mine!"),
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should bring the consecration seed to ${red("Eluned")}."),
                done = listOf("Eluned charged the seed; I planted it near the chalice", "behind the waterfall."),
                place = "Isafdar",
                location = ELUNED_POST,
            ),
            QuestStep(
                npc = Npcs.ISLWYN,
                journal = listOf("I should tell ${red("Islwyn")} that Glarial's tomb is consecrated."),
                done = listOf("Islwyn thanked me with a crystal weapon."),
                place = "Isafdar",
                location = ISLWYN_POST,
                talk = {
                    chatPlayer("The seed is planted. Glarial's new tomb is hallowed ground.")
                    chatNpc("I felt it from here. She is free, and so are we. Choose one of our crystal arms as our thanks: the bow or the shield.", facialExpression = FacialExpression.HAPPY)
                    if (options("Crystal bow", "Crystal shield", title = "Choose your reward") == 1) {
                        FoundationRewards.grant(player, Items.CRYSTAL_BOW_OSRS, 1)
                    } else {
                        FoundationRewards.grant(player, Items.CRYSTAL_SHIELD_FULL, 1)
                    }
                    true
                },
            ),
        )

    // ---- progress -----------------------------------------------------------------------------------------------------------

    /** Without saved progress for this step (the old short version) the account continues at the matching point. */
    fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..4) return null
        player.attr[progressKey]?.let { saved -> Progress.values().firstOrNull { it.name == saved && it.step == stage } }?.let { return it }
        return Progress.values().first { it.step == stage }
    }

    private fun moveOn(player: Player, next: Progress) {
        player.attr[progressKey] = next.name
        if (stage(player) != next.step) setStage(player, next.step)
        player.message("Your quest journal has been updated: <col=5861e9>Roving Elves")
        QuestHelper.start(player)
    }

    private fun owns(player: Player, seed: Int): Boolean = Possessions.owns(player, setOf(seed))

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
    }

    // ---- the seed ------------------------------------------------------------------------------------------------------------

    /** Eluned while the player still has to bring or plant the seed. */
    private suspend fun QueueTask.eluned(now: Progress) {
        when {
            now == Progress.RETURN_SEED && player.inventory.contains(Items.CONSECRATION_SEED) -> {
                chatPlayer("I have the consecration seed.")
                chatNpc("Let me see it. Hold still a moment.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.HAPPY)
                if (!chargeSeed(player)) return
                messageBox("Eluned moves her lips without a sound. The seed begins to glow in her hands.")
                chatNpc("It is charged. Take a spade and plant it near the chalice in the caves behind the waterfall, where her ashes are.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.CALM_TALK)
            }
            now == Progress.RETURN_SEED && FoundationRewards.waitingInBank(player, listOf(Items.CONSECRATION_SEED)) ->
                chatNpc(FoundationRewards.IN_BANK_LINE, npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.CALM_TALK)
            now == Progress.RETURN_SEED && !owns(player, Items.CONSECRATION_SEED) -> {
                chatPlayer("I lost the consecration seed.", facialExpression = FacialExpression.WORRIED)
                chatNpc("Then it has gone back to where it belongs. Return to the old tomb; the guardian will have it again.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.WORRIED)
                moveOn(player, Progress.GET_SEED)
            }
            now == Progress.PLANT_SEED && !owns(player, Items.CONSECRATION_SEED_4206) -> {
                chatPlayer("I lost the charged seed.", facialExpression = FacialExpression.WORRIED)
                chatNpc("It found its way back to me. Please be more careful this time.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.WORRIED)
                FoundationRewards.grant(player, Items.CONSECRATION_SEED_4206, 1)
            }
            now == Progress.PLANT_SEED ->
                chatNpc("I can feel the seed with you. Plant it near the chalice behind the waterfall, and she will be free.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.CALM_TALK)
            now == Progress.REPORT ->
                chatNpc("She is at peace. Please tell Islwyn, he will want to thank you.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.HAPPY)
            else ->
                chatNpc("The seed lies in Glarial's old tomb, east of the waterfall. Her pebble opens it. Carry no weapons, armour or runes.", npc = Npcs.ELUNED_2376, facialExpression = FacialExpression.CALM_TALK)
        }
    }

    internal fun chargeSeed(player: Player): Boolean {
        if (progress(player) != Progress.RETURN_SEED || !player.inventory.remove(Items.CONSECRATION_SEED).hasSucceeded()) return false
        FoundationRewards.grant(player, Items.CONSECRATION_SEED_4206, 1)
        moveOn(player, Progress.PLANT_SEED)
        return true
    }

    /** Why the charged seed cannot be planted here and now; null when it can. */
    internal fun plantingProblem(player: Player): String? =
        when {
            progress(player) != Progress.PLANT_SEED -> "You have no reason to plant this seed."
            !player.tile.isWithinRadius(PLANTING_SPOT, 5) -> "The seed must be planted near Glarial's remains, in the caves behind the waterfall."
            !player.inventory.contains(Items.SPADE) -> "You need a spade to plant the seed."
            else -> null
        }

    internal fun finishPlanting(player: Player): Boolean {
        if (plantingProblem(player) != null || !player.inventory.remove(Items.CONSECRATION_SEED_4206).hasSucceeded()) return false
        player.world.spawn(TileGraphic(SEED_SPOT, 719, 0))
        player.message("The seed vanishes in a puff of smoke.")
        moveOn(player, Progress.REPORT)
        return true
    }

    suspend fun QueueTask.plantSeed() {
        plantingProblem(player)?.let {
            player.message(it)
            return
        }
        player.animate(830)
        player.message("You dig a small hole with your spade.")
        wait(3)
        player.faceTile(SEED_SPOT)
        player.animate(827)
        player.message("You drop the crystal seed in the hole.")
        wait(2)
        finishPlanting(player)
    }

    // ---- hints and conversations --------------------------------------------------------------------------------------------

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        if (progress(player, stage) == Progress.PLANT_SEED) {
            QuestStep(-1, listOf("Plant the charged seed near the chalice behind the waterfall."), emptyList(), "the raft at Baxtorian Falls", WATERFALL_RAFT, tip = "Bring a rope and a spade.")
        } else {
            steps.getOrNull(stage - 1)
        }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        if (progress(player, stage) != Progress.PLANT_SEED) return super.getObjective(player, stage)
        val route =
            listOf(
                "I should plant the ${red("charged seed")} near the chalice behind the",
                "waterfall, with a ${red("spade")}.",
                "Take the raft, then use a ${red("rope")} on the rock and on the tree.",
                "The key is in the crates in the east of the caves; the door",
                "is in the north-west.",
            )
        return QuestStage(steps.take(stage - 1).flatMap { it.done } + route)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val now = progress(player, stage) ?: return null
        return when {
            npc == Npcs.ELUNED_2376 && now != Progress.MEET_ELUNED -> ({ eluned(now) })
            npc == Npcs.ISLWYN && now != Progress.REPORT ->
                ({
                    chatNpc(
                        when (now) {
                            Progress.MEET_ELUNED -> "Speak with Eluned. She knows the ritual better than I do."
                            Progress.PLANT_SEED -> "The seed is charged. Plant it where Glarial's ashes are, behind the waterfall."
                            else -> "Have you found the seed? It lies in Glarial's old tomb, east of the waterfall."
                        },
                        facialExpression = FacialExpression.CALM_TALK,
                    )
                })
            else -> null
        }
    }
}
