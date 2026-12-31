package gg.rsmod.plugins.content.activity.penguin_hide_and_seek

import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.getInteractingNpc

/**
 * Q-056 (part 3/3): Penguin Hide and Seek. See `PenguinData.kt`/`PenguinHideAndSeekHandler.kt`
 * for sourcing notes and disclosed simplifications.
 */

on_world_init {
    PenguinHideAndSeekHandler.ensureCurrentWeek(world)
    world.timers[PenguinHideAndSeekHandler.PenguinRotationTimer] = 1
}

on_timer(PenguinHideAndSeekHandler.PenguinRotationTimer) {
    PenguinHideAndSeekHandler.ensureCurrentWeek(world)
    world.timers[PenguinHideAndSeekHandler.PenguinRotationTimer] = 100 * 60 * 60
}

fun updateWeekIfNeeded(player: gg.rsmod.game.model.entity.Player) {
    val week = PenguinHideAndSeekHandler.currentWeekNumber()
    if (player.attr.getOrDefault(PenguinWeek, -1) != week) {
        player.attr[PenguinWeek] = week
        player.attr[PenguinFoundMask] = 0
    }
}

PenguinDisguise.values().forEach { disguise ->
    on_npc_option(npc = disguise.npcId, option = "Spy-on") {
        val npc = player.getInteractingNpc()
        PenguinHideAndSeekHandler.ensureCurrentWeek(world) // a new week moves the penguins first, or last week's one pays twice
        val index = PenguinHideAndSeekHandler.indexOf(npc)
        if (index == -1) {
            return@on_npc_option
        }
        updateWeekIfNeeded(player)
        val mask = player.attr.getOrDefault(PenguinFoundMask, 0)
        val bit = 1 shl index
        if (mask and bit != 0) {
            player.filterableMessage("You've already spotted this penguin spy.")
        } else {
            player.attr[PenguinFoundMask] = mask or bit
            val spot = PenguinHideAndSeekHandler.activeSpots[index]
            // The hard places are worth two points (2011 RuneScape Wiki "Penguin Hide and Seek"; Void: every hidden_penguin above 4).
            gg.rsmod.game.model.attr.PointBalance.add(player.attr, PenguinPoints, if (spot in PenguinHardSpots) 2 else 1) // N106: one balance helper
            player.filterableMessage(
                "You spy on the penguin. You now have ${player.attr.getOrDefault(PenguinPoints, 0)} Penguin Points.",
            )
        }
    }
}

// Larry in the Ardougne Zoo (Void Larry.kt): the hints, and the only place that takes Penguin Points. Until the audit of 30-12 he said nothing.
on_npc_option(npc = Npcs.LARRY_5424, option = "Talk-to") {
    player.queue {
        chatNpc("Do you have news? Have you found more?")
        when (
            options(
                "I'm having trouble finding the penguins; can I have a hint?",
                "I want to claim my reward.",
                "What do I need to do?",
                "Never mind.",
            )
        ) {
            1 -> {
                chatPlayer("I'm having trouble finding the penguins; can I have a hint?")
                updateWeekIfNeeded(player)
                val hint = PenguinRewards.hint(player.attr.getOrDefault(PenguinFoundMask, 0), PenguinHideAndSeekHandler.activeSpots)
                chatNpc(if (hint != null) "I've heard there's a penguin located $hint." else "You have found every one of them this week. Come back when they have moved.")
            }
            2 -> claimPenguinPoints(this)
            3 -> {
                chatNpc("There are spies everywhere. I'm recruiting brave adventurers to find these penguins and tell me of their locations.")
                chatNpc("They hide as barrels, bushes, cacti, crates, rocks and toadstools. Spy on them and you earn Penguin Points. Every week they move around.")
            }
            4 -> chatNpc("FINE. Be that way.")
        }
    }
}

suspend fun claimPenguinPoints(it: gg.rsmod.game.model.queue.QueueTask) {
    val player = it.player
    val points = player.attr.getOrDefault(PenguinPoints, 0)
    if (points <= 0) {
        it.chatNpc("You have no Penguin Points saved up. Keep looking!")
        return
    }
    it.chatNpc("Well, you need rewarding for your hard work. You have $points Penguin Point${if (points == 1) "" else "s"}.")
    it.chatNpc("I can either reward you with coins or experience. Which would you prefer?")
    when (it.options("Show me the money!", "Experience, all the way!")) {
        1 -> {
            it.chatPlayer("I want the cash reward.")
            val coins = PenguinRewards.coins(player, points)
            if (coins <= 0) {
                it.messageBox("You don't have enough room in your backpack for the coins.")
                return
            }
            it.messageBox("You have been awarded ${"%,d".format(java.util.Locale.US, coins)} coins!")
        }
        2 -> {
            it.chatPlayer("I want the experience reward.")
            val skills = (0 until player.skills.maxSkills).toList()
            val names = skills.map { skill -> Skills.getSkillName(player.world, skill) }.toTypedArray()
            val choice = it.options(*names, title = "Which skill would you like to train?")
            if (choice !in 1..skills.size) return
            val experience = PenguinRewards.experience(player, points, skills[choice - 1])
            if (experience <= 0) return
            it.messageBox("You have been awarded ${"%,d".format(java.util.Locale.US, experience)} ${names[choice - 1]} experience!")
        }
        else -> return
    }
    it.chatNpc("Well done finding those penguins. Keep up the hard work, they'll keep moving around.")
}
