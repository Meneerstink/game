package gg.rsmod.plugins.content.quests

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.CombatRequirement
import gg.rsmod.plugins.api.cfg.QuestRequirement
import gg.rsmod.plugins.api.cfg.SkillRequirement
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig

/**
 * @author Alycia <https://github.com/alycii>
 */

/**
 * Gets the current stage of the specified quest for the player.
 * If the quest's varbit is greater than 2384, `getVarbit` is used instead of `getVarp`.
 * @param quest The quest to get the current stage of.
 * @return The current stage of the quest for the player.
 */
fun Player.getCurrentStage(quest: Quest): Int {
    // PROJECT48 F1: a bracket mini-quest keeps its own step attribute (ShortQuest.stage reads it without calling back here).
    if (quest is gg.rsmod.plugins.content.quests.foundation.ShortQuest && quest.ownSteps) return quest.stage(this)
    return if (quest.usesVarbits) getVarbit(quest.questId) else getVarp(quest.questId)
}

/**
 * Checks if the specified [Quest] has been started by this [Player]: in progress or completed in the server's one
 * quest status ([QuestStatus]).
 *
 * @param quest The quest to check.
 * @return true if the quest has been started, false otherwise.
 */
fun Player.startedQuest(quest: Quest): Boolean = QuestStatus.isStarted(this, quest)

/**
 * Advances the player to the next stage of the specified quest.
 * If the quest's varbit is greater than 2384, `setVarbit` is used instead of `setVarp`.
 * @param quest The quest to advance the stage of.
 * @param amount The amount to advance the quest stage by (default is 1).
 */
fun Player.advanceToNextStage(
    quest: Quest,
    amount: Int = 1,
) {
    // hack way to "refresh" quest list
    toggleVarbit(4536)
    toggleVarbit(4536)

    if (quest.usesVarbits) {
        setVarbit(quest.questId, getVarbit(quest.questId).plus(amount))
    } else {
        setVarp(quest.questId, getVarp(quest.questId).plus(amount))
    }
    // PROJECT48 O1-O6: the Quest Helper panel follows the stage of the six old quests.
    if (gg.rsmod.plugins.content.quests.foundation.HelperRoutes.forSlot(quest.slot) != null) gg.rsmod.plugins.content.quests.foundation.QuestHelper.start(this)
}

/**
 * Starts the specified [Quest] for this [Player], setting the current stage
 * to the first stage in the list of stages for the quest, and sending a
 * message to the player indicating that they have started the quest.
 *
 * @param quest The quest to start.
 */
fun Player.startQuest(quest: Quest) {
    if (getCurrentStage(quest) != 0) return
    advanceToNextStage(quest)
    announceQuestStart(quest.name)
    // PROJECT48 O1-O6: the Quest Helper follows the six old quests too (HelperRoutes).
    gg.rsmod.plugins.content.quests.foundation.HelperRoutes.forSlot(quest.slot)?.let { gg.rsmod.plugins.content.quests.foundation.QuestHelper.onStarted(this, it) }
}

/** Old 667 quests finish by advancing their own varp/varbit. QuestStatus can already show them as complete. */
internal fun Player.advanceToQuestCompletion(quest: Quest, amount: Int = 1) {
    val wasPlaying = QuestList.entry(quest.slot)?.progress?.read?.invoke(this) == 1
    advanceToNextStage(quest, amount)
    // The finish handlers sync the displayed completion after rewards (e.g. Prince Ali Rescue goes from stage 8 to 9, then 110).
    if (wasPlaying) announceQuestCompletion(quest.name)
}

internal fun Player.announceQuestStart(name: String) = message("You've started a new quest: ${questChatName(name)}")

internal fun Player.announceQuestCompletion(name: String) = message("Congratulations, you've completed a quest: ${questChatName(name)}")

private fun Player.questChatName(name: String): String {
    // OSRS cache 2686, clientscript 9790: the q_mes macro has a colour for each chat background.
    val transparent = interfaces.displayMode != DisplayMode.FIXED &&
        (!ClientHudConfig.bool(this, "chatbox.enabled") || ClientHudConfig.bool(this, "chatbox.transparent"))
    val colour = if (transparent) "0ab0ff" else "081190"
    return "<col=$colour>$name</col>"
}

/**
 * Checks if the specified [Quest] has been finished by this [Player]: the server's one quest status ([QuestStatus]),
 * where every quest is completed except the permanent-choice quests the account has not picked or played.
 *
 * @param quest The quest to check.
 * @return true if the quest has been finished, false otherwise.
 */
fun Player.finishedQuest(quest: Quest): Boolean = QuestStatus.isCompleted(this, quest)

/**
 * Checks if the specified [Quest] can be started by this [Player], based
 * on the list of requirements for the quest. Returns true if all the
 * requirements are met, false otherwise.
 *
 * @param quest The quest to check.
 * @return true if the quest can be started, false otherwise.
 */
fun Player.canStartQuest(quest: Quest): Boolean {
    return quest.requirements.all { it.hasRequirement(this) }
}

/**
 * Builds and displays the quest overview for the specified quest to the player.
 *
 * @param quest The quest to build the stages for.
 */
fun Player.buildQuestOverview(quest: Quest) = buildQuestOverview(quest, quest.name, QuestStatus.state(this, quest))

fun Player.buildQuestOverview(quest: Quest, title: String, progress: QuestStatus.State) {
    setComponentText(interfaceId = 178, component = 14, text = title)
    setComponentText(interfaceId = 178, component = 52, text = quest.startPoint)
    val bracketNeeds = (quest as? gg.rsmod.plugins.content.quests.foundation.ShortQuest)?.needs?.takeUnless { it.isEmpty }
    if (bracketNeeds != null) {
        // PROJECT48 F2: a bracket mini-quest lists its real requirements (a met one struck through).
        setComponentText(interfaceId = 178, component = 55, text = bracketNeeds.overview(this))
    } else if (quest.requirements.isEmpty()) {
        setComponentText(interfaceId = 178, component = 55, text = "None.")
    } else {
        setComponentText(interfaceId = 178, component = 55, text = getRequirements(this, quest))
    }
    setComponentText(interfaceId = 178, component = 59, text = "<br>${quest.requiredItems}")
    // The short quests: the wiki's recommended level (owner 2026-10-10, ShortQuest.recommendation), not "None.".
    val combat = (quest as? gg.rsmod.plugins.content.quests.foundation.ShortQuest)?.recommendedLine() ?: quest.combat
    setComponentText(interfaceId = 178, component = 62, text = combat)
    setComponentText(interfaceId = 178, component = 66, text = "<br>${quest.rewards}")

    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 178)
    setComponentHidden(interfaceId = 275, component = 14, hidden = true)
    setComponentText(interfaceId = 275, component = 2, title)

    setComponentHidden(interfaceId = 178, component = 27, hidden = true)
    setComponentHidden(interfaceId = 178, component = 28, hidden = false)

    setComponentText(interfaceId = 178, component = 70, text = progress.journalText)
    setComponentSprite(interfaceId = 178, component = 79, sprite = quest.spriteId)
    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 178)
}

/**
 * Builds and displays the quest stages for the specified quest to the player.
 *
 * @param quest The quest to build the stages for.
 */
fun Player.buildQuestStages(quest: Quest) {
    // N475 (2026-10-31, live log): the journal of a quest not started yet (stage 0) - or a stage a quest has no page for - ran into
    // `else -> TODO()` in six quests (Cook's Assistant, Doric's Quest, Druidic Ritual, Imp Catcher, Priest in Peril, The Restless
    // Ghost) and the click did nothing. Such a journal shows the quest's start page instead, as an unstarted quest does in game.
    val stageObjective =
        try {
            quest.getObjective(this, getCurrentStage(quest))
        } catch (e: NotImplementedError) {
            null
        }
    if (stageObjective == null) {
        buildQuestOverview(quest)
        return
    }
    setComponentHidden(interfaceId = 275, component = 14, hidden = true)
    setComponentText(interfaceId = 275, component = 2, "<col=8A0808>${quest.name}")
    for (i in 16..315) {
        setComponentText(interfaceId = 275, component = i, "")
    }

    setComponentText(interfaceId = 275, component = 16, text = "<br>")

    val objectives = stageObjective.objectives
    objectives.forEachIndexed { index, string ->
        runClientScript(4265, 275 shl 16 or 17 + index, 0x000080)
        setComponentText(interfaceId = 275, component = 17 + index, text = string)
    }
    val scrollbarComponent = 275 shl 16 or 7
    val mainTextComponent = 275 shl 16 or 6
    runClientScript(id = 1208, scrollbarComponent, mainTextComponent, (objectives.size) * 25, 0)
    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 275)
}

/**
 *
 * Builds and displays a quest finish interface for the player, showing the
 * name of the completed quest, an item to represent the quest, a reward, and
 * a message displaying the player's current varp value.
 * @param quest The quest that has been completed.
 * @param item The item ID to represent the completed quest.
 * @param rewards The rewards to be given to the player upon completion of the quest.
 */
/** Interface 277 only defines components 0..18; its reward lines are the eight slots 10..17. */
private const val QUEST_FINISH_REWARD_FIRST = 10
private const val QUEST_FINISH_REWARD_LAST = 17
private const val QUEST_FINISH_REWARD_SLOTS = QUEST_FINISH_REWARD_LAST - QUEST_FINISH_REWARD_FIRST + 1

/** Interface 277 reward slots 10..17: x 162, width 213, font 495 (p12_full), centred, one line high (667 cache). */
const val QUEST_FINISH_LINE_WIDTH = 213
private const val QUEST_FINISH_FONT = "p12_full"

/** Every reward line that is wider than [QUEST_FINISH_LINE_WIDTH] word-wrapped over as many slots as it needs. */
fun wrapQuestFinishLines(rewards: List<String>, width: (String) -> Int): List<String> =
    rewards.flatMap { line ->
        if (width(line) <= QUEST_FINISH_LINE_WIDTH) return@flatMap listOf(line)
        val out = mutableListOf<String>()
        var current = ""
        for (word in line.split(' ').filter { it.isNotEmpty() }) {
            val next = if (current.isEmpty()) word else "$current $word"
            if (current.isNotEmpty() && width(next) > QUEST_FINISH_LINE_WIDTH) {
                out += current
                current = word
            } else {
                current = next
            }
        }
        if (current.isNotEmpty()) out += current
        out
    }

fun Player.buildQuestFinish(
    quest: Quest,
    item: Int,
    vararg rewardLines: String,
) {
    setComponentText(interfaceId = 277, component = 4, "You have completed ${quest.name}!")
    setComponentItem(interfaceId = 277, component = 5, item = item, amountOrZoom = 1)
    setComponentText(interfaceId = 277, component = 7, "${getVarp(Varps.QUEST_POINTS)}")
    for (i in QUEST_FINISH_REWARD_FIRST..QUEST_FINISH_REWARD_LAST) {
        setComponentText(interfaceId = 277, component = i, "")
    }
    // Owner 2026-09-20 ("when talking to oneiromancer and if u select one of the option the client crashes"):
    // Recipe for Disaster passes 13 reward lines, so the old loop wrote to components 18..22, which interface
    // 277 does not define - the client threw on the first missing component and dropped the connection. Never
    // address a component the interface does not have: show the first slots here and send the rest to the
    // chatbox, so any caller with any number of rewards is safe.
    // QUEST-BELONING-TEKST-1712: a reward line wider than its 213 px slot (Scorpion Catcher "Thormac can enchant battlestaves for
    // 40,000 coins") was drawn centred past the slot, half under the quest item on the left. Long lines wrap over two slots,
    // the way OSRS writes such rewards as two short lines on its quest scroll.
    val rewards = wrapQuestFinishLines(rewardLines.toList()) { gg.rsmod.plugins.content.quests.tab.N108Ui.textWidth(world, QUEST_FINISH_FONT, it) }
    val shown = if (rewards.size > QUEST_FINISH_REWARD_SLOTS) QUEST_FINISH_REWARD_SLOTS - 1 else rewards.size
    rewards.take(shown).forEachIndexed { index, string ->
        setComponentText(interfaceId = 277, component = QUEST_FINISH_REWARD_FIRST + index, text = string)
    }
    val overflow = rewards.drop(shown)
    if (overflow.isNotEmpty()) {
        setComponentText(
            interfaceId = 277,
            component = QUEST_FINISH_REWARD_FIRST + shown,
            text = "...and ${overflow.size} more rewards (see your chatbox)",
        )
        message("Rewards for completing ${quest.name}:")
        overflow.forEach { message("- $it") }
    }
    openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 277)
    // Every quest completion shares this one scroll, so the jingle lives here too (2026-09-22: no quest played one).
    // Void donor quest.jingles.toml: quest_complete_1 = 152, the jingle its quest scripts use for these quests.
    playJingle(QUEST_COMPLETE_JINGLE)
}

const val QUEST_COMPLETE_JINGLE = 152

fun getRequirements(
    player: Player,
    quest: Quest,
): String {
    val requirementList = mutableListOf<String>()
    quest.requirements.forEach {
        when (it) {
            is QuestRequirement -> {
                requirementList.add(
                    if (player.finishedQuest(it.quest)) {
                        striked(it.quest.name)
                    } else {
                        it.quest.name
                    },
                )
            }

            is SkillRequirement -> {
                val skillString = "${it.level} ${Skills.getSkillName(world = player.world, skill = it.skill)}"
                requirementList.add(
                    if (player.skills.getMaxLevel(it.skill) >= it.level) {
                        striked(skillString)
                    } else {
                        skillString
                    },
                )
            }

            is CombatRequirement -> {
                val combatString = "Combat level ${it.combatLevel}"
                requirementList.add(
                    if (player.combatLevel >= it.combatLevel) {
                        striked(combatString)
                    } else {
                        combatString
                    },
                )
            }
        }
    }
    return requirementList.joinToString(separator = ", ")
}

fun red(text: String) = "<col=8A0808>$text</col>"

fun blue(text: String) = "<col=08088A>$text</col>"

fun striked(text: String) = "<str>$text</str>"
