package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.content.scrolls.TreasureTrailSherlock as ClueTasks

import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.skills.summoning.SummoningBoosts

import gg.rsmod.game.model.attr.learnedBarbarianRod
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.util.Misc.formatWithIndefiniteArticle

object Fishing {
    private const val waitTime = 2
    private const val DRAGON_HARPOON_BOOST = 1.2
    private const val DRAGON_HARPOON_ANIM = Anims.FISH_HARPOON

    /** Void-634 BarbarianTraining.NOT_STARTED_MESSAGE. */
    const val BARBARIAN_NOT_STARTED = "You must begin the relevant section of Otto Godblessed's barbarian training."

    /** First missing (skill, level) for the leaping-fish spot, or null (Void-634 BarbarianFishing: 48 Fishing, 15 Strength, 15 Agility). */
    fun barbarianLevelMissing(fishing: Int, strength: Int, agility: Int): Pair<String, Int>? = when {
        fishing < 48 -> "Fishing" to 48
        strength < 15 -> "Strength" to 15
        agility < 15 -> "Agility" to 15
        else -> null
    }

    suspend fun fish(
        task: QueueTask,
        fishingSpot: Npc,
        tool: FishingTool,
    ) {
        val player = task.player

        // Fishing Contest (QUESTS-VOLLEDIG 24): the Hemenster contest spots belong to the quest during its contest step.
        if (tool.option.equals("Bait", ignoreCase = true) &&
            gg.rsmod.plugins.content.quests.foundation.extra.FishingContest.fishContest(task, fishingSpot)) {
            return
        }

        if (!canFish(player, tool, fishingSpot)) {
            return
        }

        player.message(introMessage(tool))
        player.playSound(Sfx.FISHING_CAST, delay = 25)
        while (canFish(player, tool, fishingSpot)) {
            val dragon = dragonHarpoon(player, tool)
            player.animate(if (dragon) DRAGON_HARPOON_ANIM else tool.animation)
            task.wait(waitTime)
            // Invisible familiar boost: raises the success roll only, never a requirement.
            val fishingLevel = SummoningBoosts.effectiveLevel(player, Skills.FISHING)
            val strengthLevel = player.skills.getCurrentLevel(Skills.STRENGTH)
            val agilityLevel = player.skills.getCurrentLevel(Skills.AGILITY)
            for (fish in tool.relevantFish(fishingLevel, strengthLevel, agilityLevel)) {
                if (fish.roll(fishingLevel, if (dragon) DRAGON_HARPOON_BOOST else 1.0)) {
                    handleFishCaught(player, tool, fish)
                    break
                }
            }
            task.wait(waitTime)
        }
        player.animate(Anims.RESET)
    }

    private fun canFish(
        player: Player,
        tool: FishingTool,
        fishingSpot: Npc,
    ): Boolean {
        // TODO: are these the correct messages?

        if (!fishingSpot.tile.isWithinRadius(player.tile, 1)) {
            return false
        }

        // HERC-BARBARIAN-OTTO-1812: the old check only showed a box (inverted, no return). Donor Void-634 BarbarianFishing.kt:
        // the spot needs Otto's rod lesson first, then Fishing 48 + Strength 15 + Agility 15 (leaping trout).
        if (fishingSpot.id == Npcs.BARBARIAN_FISHING_SPOT) {
            if (!player.attr.has(learnedBarbarianRod)) {
                player.queue { messageBox(BARBARIAN_NOT_STARTED) }
                return false
            }
            val missing = barbarianLevelMissing(
                player.skills.getCurrentLevel(Skills.FISHING),
                player.skills.getCurrentLevel(Skills.STRENGTH),
                player.skills.getCurrentLevel(Skills.AGILITY),
            )
            if (missing != null) {
                player.message("You need to have a${if (missing.first == "Agility") "n" else ""} ${missing.first} level of ${missing.second}.")
                return false
            }
        }

        if (!hasItem(player, tool.id) && !dragonHarpoon(player, tool)) {
            player.queue {
                messageBox("You need a ${tool.identifier.lowercase()} to catch these fish.")
            }
            return false
        }

        if (!hasItems(player, tool.baitId)) {
            player.message("You don't have bait to fish here.")
            return false
        }

        if (player.skills.getCurrentLevel(Skills.FISHING) < tool.level) {
            player.message("You need a fishing level of ${tool.level} to fish here.")
            return false
        }

        if (player.inventory.isFull) {
            player.message("You don't have enough space in your inventory.")
            return false
        }

        return true
    }

    /** Dragon harpoon (OSRS Wiki): from 61 Fishing, held or carried, 20% more catches than a harpoon. */
    fun dragonHarpoon(player: Player, tool: FishingTool): Boolean =
        tool.option == "harpoon" && player.skills.getCurrentLevel(Skills.FISHING) >= 61 &&
            (player.inventory.contains(KourendItems.DRAGON_HARPOON) || player.equipment.contains(KourendItems.DRAGON_HARPOON))

    private fun hasItem(
        player: Player,
        itemId: Int?,
    ) = itemId == null || player.inventory.contains(itemId)

    private fun hasItems(
        player: Player,
        itemId: List<Int>?,
    ) = itemId == null || itemId.any { player.inventory.contains(it) }

    private fun handleFishCaught(
        player: Player,
        tool: FishingTool,
        fish: Fish,
    ) {
        player.filterableMessage(caughtMessage(fish))
        player.playSound(id = Sfx.FISH_SWIM)

        val firstBaitIdInInventory = tool.baitId?.firstOrNull { baitId -> player.inventory.contains(baitId) }

        firstBaitIdInInventory?.let { player.inventory.remove(it) }
        val caught = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling.give(player, fish.id)
        if (caught.hasSucceeded() && fish.id == gg.rsmod.plugins.api.cfg.Items.RAW_SHARK) ClueTasks.succeeded(player, ClueTasks.Action.SHARK)
        gg.rsmod.plugins.content.skills.summoning.SkillingPets.fishing(player, fish)
        gg.rsmod.plugins.content.scrolls.ClueSkilling.fishing(player, fish)

        player.addXp(Skills.FISHING, fish.xp, checkBrawlingGloves = true)
        fish.strengthXp?.let { player.addXp(Skills.STRENGTH, it) }
        fish.agilityXp?.let { player.addXp(Skills.AGILITY, it) }
    }

    private fun introMessage(tool: FishingTool) =
        if (tool == FishingTool.SMALL_FISHING_NET) {
            "You cast out your net..."
        } else {
            "You attempt to catch a fish."
        }

    private fun caughtMessage(fish: Fish) =
        when (fish) {
            Fish.SHRIMP, Fish.ANCHOVIES, Fish.SEAWEED -> "You catch some ${fish.name.lowercase().replace('_', ' ')}."
            Fish.CASKET, Fish.OYSTER, Fish.LEATHER_GLOVES, Fish.LEATHER_BOOTS ->
                "You catch ${formatWithIndefiniteArticle(fish.name.lowercase().replace('_', ' '))}."
            else -> "You catch a ${fish.name.lowercase().replace('_', ' ')}."
        }
}
