package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.slayerData
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable

/**
 * @author Alycia <https://github.com/alycii>
 */

/**
 * Every Slayer master the server knows ([SlayerMaster]) gets the same routes, from this one list: Talk-to, Get-task,
 * Trade (Slayer Equipment) and Rewards (points shop, `slayer_rewards.plugin.kts`). 2026-09-22 npc census: Chaeldar,
 * Sumona, Duradel and Kuradal advertised Get-task/Trade/Rewards in the cache with nothing bound, and Chaeldar/Sumona/
 * Duradel only answered Talk-to with the generic one-line fallback greeting.
 */
/** PROJECT48 S63 Sigil of Slaughter: the price of choosing a task (OSRS Wiki). */
val SLAUGHTER_COST = 60

val npcIds = SlayerMaster.npcIds.toTypedArray()

// Sumona is spawned as her varbit-transforming wrapper npc 7779 (-> 7780); bind the wrapper too, so her options work
// whichever id the click resolves to.
val SUMONA_WRAPPER = 7779

fun hasOption(npcId: Int, option: String): Boolean =
    world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, npcId).options.any { it.equals(option, ignoreCase = true) }

(npcIds + SUMONA_WRAPPER).distinct().forEach { npcId ->
    if (!hasOption(npcId, "talk-to")) return@forEach
    val slayerMaster = if (npcId == SUMONA_WRAPPER) SlayerMaster.SUMONA else SlayerMaster.getMaster(npcId)
    slayerMaster?.let {

        listOf("get-task", "assignment").filter { hasOption(npcId, it) }.forEach { option ->
            on_npc_option(npc = npcId, option = option) {
                player.queue { giveTask(this, slayerMaster) }
            }
        }

        on_npc_option(npc = npcId, option = "talk-to") {
            player.queue {
                // PROJECT48 (Animal Magnetism): Turael takes part in a bracket mini-quest; the quest talk comes first when a step is open.
                if (gg.rsmod.plugins.content.quests.foundation.FoundationQuests.talk(this, npcId)) return@queue
                // OSRS Wiki Transcript:Konar quo Maten: her own greeting, the longer one before your first task.
                if (slayerMaster != SlayerMaster.KONAR) chatNpc("'Ello, and what are you after then?")
                else if (player.attr.has(STARTED_SLAYER)) chatNpc("Bringer of death, have you come to serve the balance?", wrap = true)
                else chatNpc("I see we have a new arrival. A bringer of death. Tell me, have you come to serve the balance?", wrap = true)
                val firstOption =
                    when (player.attr.has(STARTED_SLAYER)) {
                        true -> "I need another assignment"
                        false -> "Who are you?"
                    }

                when (options(firstOption, "Do you have anything for trade?", "Er... Nothing...")) {
                    FIRST_OPTION -> {
                        if (player.attr.has(STARTED_SLAYER)) {
                            giveTask(this, slayerMaster)
                        } else {
                            chatPlayer("Who are you?")
                            chatNpc("I'm one of the elite Slayer Masters.")
                            when (options("What's a slayer?", "Never heard of you...")) {
                                FIRST_OPTION -> {
                                    chatPlayer("What's a slayer?")
                                    chatNpc("Oh dear, what do they teach you in school?")
                                    chatPlayer("Well.. er...")
                                    chatNpc(
                                        "I suppose I'll have to educate you then. A slayer is",
                                        "someone who is trained to fight specific creatures. They",
                                        "know these creatures' every weakness and strength. As",
                                        "you can guess it makes killing them a lot easier.",
                                    )
                                    tutorialDialogue(this, slayerMaster)
                                }

                                SECOND_OPTION -> {
                                    chatPlayer("Never heard of you...")
                                    chatNpc(
                                        "That's because my foe never lives to tell of me. We",
                                        "slayers are a dangerous bunch.",
                                    )
                                    tutorialDialogue(this, slayerMaster)
                                }
                            }
                        }
                    }

                    SECOND_OPTION -> {
                        chatPlayer("Do you have anything for trade?")
                        chatNpc("I have a wide selection of Slayer equipment; take a look!")
                        player.openShop("Slayer Equipment")
                    }
                }
            }
        }
    }
}

suspend fun tutorialDialogue(
    it: QueueTask,
    slayerMaster: SlayerMaster,
) {
    when (it.options("Wow, can you teach me?", "Sounds useless to me..")) {
        FIRST_OPTION -> {
            it.chatPlayer("Wow, can you teach me?")
            it.chatNpc("Hmm well I'm not so sure...")
            it.chatPlayer("Pleeeaasssse!")
            it.chatNpc(
                "Oh okay then, you twisted my arm. You'll have to train",
                "against specific groups of creatures.",
            )
            it.chatPlayer("Okay, what's first?")
            giveTask(it, slayerMaster)
        }
        SECOND_OPTION -> {
            it.chatPlayer("Sounds useless to me.")
            it.chatNpc("Suit yourself.")
        }
    }
}

suspend fun tipsDialogue(it: QueueTask) {
    // TODO: Find all the slayer tip dialogues
    when (it.options("Got any tips for me?", "Okay, great!")) {
        FIRST_OPTION -> {
            it.chatPlayer("Got any tips for me?")
            it.chatNpc("As you're a beginner, I recommend bringing food", "and a good weapon of your choice.")
            it.chatPlayer("Great, thanks!")
        }
        SECOND_OPTION -> {
            it.chatPlayer("Okay, great!")
        }
    }
}

suspend fun giveTask(
    it: QueueTask,
    slayerMaster: SlayerMaster,
) {
    val player = it.player
    if (!player.attr.has(SLAYER_ASSIGNMENT) && !SlayerPartners.prepare(it)) return

    if (player.attr[SlayerBossTasks.PENDING] == true) {
        val boss = SlayerBossTasks.current(player) ?: return
        val amount = it.inputInt("How many ${boss.assignment.identifier} would you like to slay? (${boss.amount.first}-${boss.amount.last})")
        if (SlayerBossTasks.finish(player, amount)) player.message("Your task is to kill $amount ${boss.assignment.identifier}.")
        return
    }

    if (player.attr.has(SLAYER_ASSIGNMENT)) {
        if (slayerMaster == SlayerMaster.TURAEL && SlayerMaster.getMaster(player.attr[SLAYER_MASTER] ?: -1) != SlayerMaster.SPRIA &&
            SlayerMaster.getMaster(player.attr[SLAYER_MASTER] ?: -1) != SlayerMaster.TURAEL &&
            SlayerTaskTable.eligible(player, slayerMaster).none { it.assignment == player.getSlayerAssignment() }) {
            it.chatNpc("Although, it's not an assignment that I'd normally give... I guess I could give you a new assignment, if you'd like.", wrap = true)
            // OSRS Krystilia: a Turael replacement resets the Wilderness streak, never the standard streak.
            val oldTask = player.attr[SLAYER_ASSIGNMENT]
            val wild = Krystilia.active(player)
            val streak = if (wild) player.attr[Krystilia.STREAK] ?: 0 else player.attr[CONSECUTIVE_SLAYER_TASKS] ?: 0
            if (it.options("Yes, please.", "No, thanks.", title = "Reset your ${if (wild) "Wilderness " else ""}task streak of $streak?") != 1) return
            if (player.attr[SLAYER_ASSIGNMENT] != oldTask || Krystilia.active(player) != wild) return
            if (wild) player.attr[Krystilia.STREAK] = 0 else player.attr[CONSECUTIVE_SLAYER_TASKS] = 0
            player.removeSlayerAssignment()
        } else {
        val konarArea = Konar.area(player)
        if (konarArea != null && slayerMaster == SlayerMaster.KONAR) {
            it.chatNpc("You're still bringing balance to ${player.getSlayerAssignment()!!.identifier.lowercase()} in ${konarArea.place}; you have ${player.attr[SLAYER_AMOUNT]} to go. Come back when you're finished.", wrap = true)
            return
        }
        it.chatNpc(
            "You're still hunting ${player.getSlayerAssignment()!!.identifier.lowercase()}, you have ${player.attr[SLAYER_AMOUNT]} to go. Come back when you've finished your task.",
            wrap = true,
        )
        return
        }
    }

    // K03 N410: the Slayer cape "Allows bypassing combat level requirements for new tasks" (OSRS Wiki "Cape of Accomplishment").
    val slayerCape = gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.SLAYER)
    if (!SlayerTasks.canUse(player, slayerMaster)) {
        if (slayerMaster == SlayerMaster.KONAR) {
            it.chatNpc("A guardian of life, and a bringer of death. There must always be a balance.", wrap = true)
            it.chatNpc("There is a Slayer Master in Burthorpe, he goes by the name of Turael.", wrap = true)
            return
        }
        it.chatNpc(
            "You are not yet experienced enough to receive my tasks. Come back when you're stronger.",
            facialExpression = FacialExpression.CHEERFUL,
            wrap = true,
        )
        return
    }

    val validAssignments = SlayerTaskTable.eligible(player, slayerMaster)

    if (validAssignments.isNotEmpty()) {
        // K03 N410: the Slayer cape gives a "10% chance to be offered the option to pick the previous task" (OSRS Wiki). CUSTOM wording.
        val previous = player.attr[SLAYER_PREVIOUS_TASK]?.let { last -> validAssignments.firstOrNull { it.assignment.identifier == last } }
        val repeat =
            previous != null && slayerCape && world.randomDouble() < 0.1 &&
                it.options("Yes, ${previous.assignment.identifier.lowercase()} again.", "No, a new task.", title = "Repeat your previous task?") == 1
        // PROJECT48 S63 Sigil of Slaughter (OSRS Wiki: "Pay 60 Slayer Points to choose your own Slayer Task"; owner 22-11 choice A:
        // a dialogue choice at the Slayer master, no window). Offered only while the sigil is attuned and 60 points are held.
        var chosen: gg.rsmod.plugins.content.skills.slayer.data.Assignment? = null
        if (!repeat && gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.effective(player, gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.SLAUGHTER) &&
            player.getSlayerPointsCount() >= SLAUGHTER_COST &&
            it.options("Choose my own task ($SLAUGHTER_COST Slayer points).", "Give me a random task.", title = "Sigil of Slaughter") == 1
        ) {
            val pick = it.options(*validAssignments.map { a -> a.assignment.identifier }.toTypedArray(), title = "Choose your Slayer task")
            if (pick !in 1..validAssignments.size) return
            chosen = validAssignments[pick - 1]
        }
        val selectedAssignment =
            if (repeat) {
                previous!!
            } else if (chosen != null) {
                chosen
            } else {
                val totalWeight = validAssignments.sumOf { it.weight }
                var weightSum = 0.0
                val randomWeight = Math.random() * totalWeight
                validAssignments.first { assignment ->
                    weightSum += assignment.weight
                    weightSum >= randomWeight
                }
            }

        val amount = SlayerTaskTable.amount(player, selectedAssignment, slayerMaster)
        if (selectedAssignment.assignment == gg.rsmod.game.model.combat.SlayerAssignment.BOSS) {
            val bosses = SlayerBossTasks.eligible(player, slayerMaster)
            if (bosses.isEmpty()) return
            val boss = bosses[world.random(bosses.size - 1)]
            if (!SlayerBossTasks.reserve(player, slayerMaster, boss, if (chosen != null) SLAUGHTER_COST else 0)) return
            val count = it.inputInt("How many ${boss.assignment.identifier} would you like to slay? (${boss.amount.first}-${boss.amount.last})")
            if (SlayerBossTasks.finish(player, count)) {
                gg.rsmod.plugins.content.diaries.Diaries.event(player, "slayer_task:${slayerMaster.name.lowercase()}")
                player.message("Your task is to kill $count ${boss.assignment.identifier}.")
            }
            return
        }
        val jad = selectedAssignment.assignment == gg.rsmod.game.model.combat.SlayerAssignment.TZHAAR &&
            !player.attr.has(SlayerPartners.PARTNER) && it.options("TzHaar", "One TzTok-Jad", title = "Would you prefer to fight TzTok-Jad?") == 2
        if (!SlayerTasks.assign(player, slayerMaster, selectedAssignment, world.random(amount), if (chosen != null) SLAUGHTER_COST else 0)) return
        if (jad) {
            player.attr[SlayerJad.ACTIVE] = true
            player.attr[SLAYER_AMOUNT] = 1
            player.message("Defeat one TzTok-Jad in the Fight Cave. Leaving or dying cancels this task for free.")
        }
        if (chosen != null) player.message("You pay $SLAUGHTER_COST Slayer points to choose your own task.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "slayer_task:${slayerMaster.name.lowercase()}") // DIARIES-OSRS Varrock medium 9 (Vannaka)
        SlayerPartners.companion(player)?.takeIf { it.attr[SLAYER_ASSIGNMENT] == player.attr[SLAYER_ASSIGNMENT] }?.let { partner ->
            gg.rsmod.plugins.content.diaries.Diaries.event(partner, "slayer_task:${slayerMaster.name.lowercase()}")
        }

        if (!player.attr.has(STARTED_SLAYER)) {
            player.inventory.add(Item(Items.ENCHANTED_GEM))
            it.chatNpc(
                Konar.area(player)?.let { area -> "You are to bring balance to ${player.attr[SLAYER_AMOUNT]} ${selectedAssignment.assignment.identifier.lowercase()} in ${area.place}." }
                    ?: "We'll start you off hunting ${selectedAssignment.assignment.identifier.lowercase()}, you'll need to kill ${player.attr[SLAYER_AMOUNT]} of them.",
                wrap = true
            )
            it.chatNpc(
                "You'll also need this enchanted gem, it allows Slayer Masters like myself to contact you and update you on your progress. Don't worry if you lose it, you can buy another from any Slayer Master.",
                wrap = true
            )
            player.attr[STARTED_SLAYER] = true
            tipsDialogue(it)
        } else {
            it.chatNpc(
                Konar.area(player)?.let { area -> "You are to bring balance to ${player.attr[SLAYER_AMOUNT]} ${selectedAssignment.assignment.identifier.lowercase()} in ${area.place}." }
                    ?: "Excellent, you're doing great. Your new task is to kill ${player.attr[SLAYER_AMOUNT]} ${selectedAssignment.assignment.identifier}.",
                npc = player.attr[SLAYER_MASTER]!!,
                wrap = true,
            )
            tipsDialogue(it)
        }
    } else {
        it.chatNpc("It seems I don't have any tasks for you right now. Please check back later.")
    }
}
