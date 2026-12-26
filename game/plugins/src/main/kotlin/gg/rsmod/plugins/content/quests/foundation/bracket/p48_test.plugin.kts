package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.quests.QuestList
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestBrackets
import gg.rsmod.plugins.content.quests.foundation.QuestChoices

/*
 * PROJECT48 F6: test commands of the bracket mini-quests - TEST SERVER ONLY (same guard as ::armageddonquests).
 *   ::p48 status <slot>         state, step, requirements met/missing
 *   ::p48 step <slot> <n>       sets the step (n = steps+1 completes the list entry without a reward)
 *   ::p48 reset <slot>          back to not started, reward record removed (the quest can be played and rewarded again)
 *   ::p48 cohort <legacy|choice|armageddon>
 *   ::p48 req <slot>            gives the quest's skill levels and completes its prerequisite quests
 *   ::p48 list                  slots of all registered bracket quests
 */
on_command("p48", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) return@on_command player.message("Only on the test server.")
    val args = player.getCommandArgs()
    val sub = args.getOrNull(0) ?: return@on_command player.message("p48 status|step|reset|cohort|req|list ...")
    if (sub == "cohort") {
        val cohort = args.getOrNull(1)
        if (cohort !in listOf(QuestChoices.LEGACY, QuestChoices.CHOICE, QuestChoices.ARMAGEDDON)) return@on_command player.message("p48 cohort legacy|choice|armageddon")
        player.attr[QuestChoices.COHORT] = cohort!!
        QuestStatus.sync(player)
        return@on_command player.message("p48: cohort = $cohort")
    }
    if (sub == "barrowschest") {
        // X6 His Faithful Servants: the real Barrows chest loot (reward, kill count, Deadman Tasks and the quest's icon hook).
        gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows.loot(player)
        return@on_command player.message("p48: barrows chest looted.")
    }
    if (sub == "qhcheck") {
        // O29: every quest the Quest Helper knows has a step for each stage before completion (stages 1 .. completedValue-1).
        // Played short quests only reach stages 1..steps.size (completeStep); the old 667 quests (RouteQuest) write every raw value.
        val gaps = gg.rsmod.plugins.content.quests.foundation.FoundationQuests.HELPERS.filterIsInstance<gg.rsmod.plugins.content.quests.foundation.RouteQuest>()
            .filter { q -> (1 until q.completedValue).any { q.helperStep(player, it) == null } }
        return@on_command player.message(
            "p48 qhcheck: ${gg.rsmod.plugins.content.quests.foundation.FoundationQuests.HELPERS.size} quests, gaps=" +
                gaps.joinToString(", ") { q -> q.name + " " + (1 until q.completedValue).filter { q.helperStep(player, it) == null } }.ifEmpty { "none" }.take(400),
        )
    }
    if (sub == "list") {
        return@on_command player.message("p48 quests: " + BracketQuests.ALL.joinToString(", ") { "${it.slot}=${it.name}" }.take(480))
    }
    val slot = args.getOrNull(1)?.toIntOrNull() ?: return@on_command player.message("p48 $sub <slot>")
    if (sub == "open") {
        // Old full quests (Druidic Ritual ...): a max-level bot would get them from its bracket as 'completed'; open = play it for real (this session).
        BracketQuests.setTestOpen(player, slot, true)
        QuestStatus.sync(player)
        return@on_command player.message("p48: slot $slot opened for play (state=${QuestStatus.state(player, slot)}).")
    }
    val quest = BracketQuests.bySlot(slot) ?: gg.rsmod.plugins.content.quests.foundation.extra.ExtraQuests.bySlot(slot)
        ?: return@on_command player.message("p48: slot $slot is not a short quest (p48 list).")
    when (sub) {
        "status" -> {
            val lines = quest.needs.lines(player).joinToString("; ") { (if (it.met) "ok " else "MISSING ") + it.text }
            player.message(
                "p48 ${quest.name}: state=${QuestStatus.state(player, quest)} step=${quest.stage(player)}/${quest.steps.size} " +
                    "rewarded=${FoundationRewards.isRewarded(player, quest)} cohort=${QuestChoices.cohort(player)} req=[$lines]",
            )
        }
        "step" -> {
            val n = args.getOrNull(2)?.toIntOrNull() ?: return@on_command player.message("p48 step <slot> <n>")
            quest.setStage(player, n)
            QuestStatus.sync(player)
            // A reset stops the helper timer (nothing in progress); a set step starts it again, as a real quest start does.
            if (gg.rsmod.plugins.content.quests.foundation.QuestHelper.needsTimer(player)) {
                gg.rsmod.plugins.content.quests.foundation.QuestHelper.start(player)
            }
            player.message("p48 ${quest.name}: step set to $n (now ${quest.stage(player)}).")
        }
        "next" -> {
            // AUDIT-2612: what the open stage asks for, in one readable line (the quest bots walk every quest with it).
            val stage = quest.stage(player)
            val s = quest.helperStep(player, stage)
            fun at(tile: gg.rsmod.game.model.Tile?) = tile?.let { "${it.x},${it.z},${it.height}" } ?: "-"
            fun items(list: List<Pair<Int, Int>>?) = list.orEmpty().joinToString("+") { "${it.first}x${it.second}" }.ifEmpty { "-" }
            player.message(
                "p48 next slot=$slot stage=$stage/${quest.steps.size} state=${QuestStatus.state(player, quest)} start=${quest.startNpc}@${at(quest.startLocation)} " +
                    "npc=${s?.npc ?: "-"} loc=${at(s?.location)} travel=${at(s?.travel)} search=${at(s?.search?.tile)} needs=${items(s?.search?.needs)} tools=${items(s?.search?.tools)} " +
                    "gives=${items(s?.gives)} fight=${s?.fight?.npc ?: "-"}@${at(s?.fight?.tile)} trigger=${s?.fight?.trigger?.let { "${it.item}>${it.obj}" } ?: "-"} " +
                    "challenge=${s?.fight?.challenge ?: false} line=${s?.journal?.joinToString(" ")}",
            )
        }
        "reset" -> {
            player.attr.remove(FoundationRewards.rewardedKey(quest))
            // Open for play even when the bracket / legacy account would have it completed (this session only).
            BracketQuests.setTestOpen(player, slot, true)
            quest.setStage(player, 0)
            QuestStatus.sync(player)
            player.message("p48 ${quest.name}: reset (state=${QuestStatus.state(player, quest)}).")
        }
        "req" -> {
            quest.needs.skills.forEach { (skill, level) -> if (player.skills.getMaxLevel(skill) < level) player.skills.setBaseLevel(skill, level) }
            // Transitive: a real player meeting the needs has also done the prerequisites' prerequisites (X1: Brundt otherwise opens The Fremennik Trials first).
            val seen = mutableSetOf<String>()
            fun completeChain(name: String) {
                if (!seen.add(name)) return
                BracketQuests.ALL.firstOrNull { it.name == name }?.needs?.quests?.forEach { completeChain(it) }
                QuestList.ENTRIES.firstOrNull { it.name == name }?.progress?.complete?.invoke(player)
            }
            quest.needs.quests.forEach { completeChain(it) }
            if (quest.needs.questPoints > 0) QuestList.ENTRIES.filter { it.points > 0 }.forEach { if (QuestStatus.points(player) < quest.needs.questPoints) it.progress.complete(player) }
            QuestStatus.sync(player)
            player.message("p48 ${quest.name}: requirements given (met=${quest.needs.met(player)}).")
        }
        "maxreq" -> {
            // Q42 tests: every other quest done and every skill 99, so the part-by-part gates of Recipe for Disaster pass.
            QuestList.ENTRIES.filter { it.slot != slot }.forEach { it.progress.complete(player) }
            (0 until player.skills.maxSkills).forEach { player.skills.setBaseLevel(it, 99) }
            QuestStatus.sync(player)
            player.message("p48 ${quest.name}: all other quests done, skills 99 (qp=${QuestStatus.points(player)}).")
        }
        else -> player.message("p48 status|step|reset|cohort|req|list ...")
    }
}
