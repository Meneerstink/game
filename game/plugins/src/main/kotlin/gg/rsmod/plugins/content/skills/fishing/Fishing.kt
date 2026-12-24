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
        requested: FishingTool,
    ) {
        val player = task.player
        val tool = actualTool(player, requested)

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
            // OSRS: the invisible boosts (familiar, +7 inside the Fishing Guild) never unlock a fish, they only raise the roll.
            val realLevel = player.skills.getCurrentLevel(Skills.FISHING)
            val fishingLevel = SummoningBoosts.effectiveLevel(player, Skills.FISHING) + guildBoost(player)
            val strengthLevel = player.skills.getCurrentLevel(Skills.STRENGTH)
            val agilityLevel = player.skills.getCurrentLevel(Skills.AGILITY)
            if (tool == FishingTool.BIG_FISHING_NET) {
                // Wiki Big fishing net: every one of the 9 rolls that hits is caught, as far as the inventory has room.
                for (fish in bigNetCatch(player, realLevel, fishingLevel)) {
                    if (player.inventory.isFull) break
                    handleFishCaught(player, tool, fish)
                }
            } else {
                for (fish in tool.relevantFish(realLevel, strengthLevel, agilityLevel)) {
                    if (fish.roll(fishingLevel, if (dragon) DRAGON_HARPOON_BOOST else 1.0)) {
                        handleFishCaught(player, tool, fish)
                        break
                    }
                }
            }
            // Wiki Fishing: one catch roll every 5 ticks (was 4).
            task.wait(waitTime + 1)
        }
        player.animate(Anims.RESET)
    }

    /** Wiki Fishing Guild: an invisible +7 Fishing while fishing inside the guild (the docks north of the door at 2611,3394). */
    fun guildBoost(player: Player): Int = if (player.tile.x in 2594..2623 && player.tile.z in 3393..3430 && player.tile.height == 0) 7 else 0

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

        if (!hasItem(player, tool.id) && !dragonHarpoon(player, tool) && !barbTailHarpoon(player, tool)) {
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
            player.message("You need a Fishing level of at least ${tool.level} to fish here.")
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

    /** Wiki Barb-tail harpoon: works as a harpoon, wielded or carried. */
    fun barbTailHarpoon(player: Player, tool: FishingTool): Boolean =
        tool.option == "harpoon" && (player.inventory.contains(gg.rsmod.plugins.api.cfg.Items.BARBTAIL_HARPOON) || player.equipment.contains(gg.rsmod.plugins.api.cfg.Items.BARBTAIL_HARPOON))

    /** OSRS start tiles of the lava eel spots (OpenRune wilderness.toml + taverley_dungeon_area_hiding.toml), lava in our map too. */
    val LAVA_EEL_SPOTS = listOf(Triple(3070, 3839, 0), Triple(2889, 9766, 0), Triple(2890, 9766, 0), Triple(2891, 9766, 0))

    private val SKILLS_NECKLACES = listOf(
        gg.rsmod.plugins.api.cfg.Items.SKILLS_NECKLACE_1, gg.rsmod.plugins.api.cfg.Items.SKILLS_NECKLACE_2,
        gg.rsmod.plugins.api.cfg.Items.SKILLS_NECKLACE_3, gg.rsmod.plugins.api.cfg.Items.SKILLS_NECKLACE_4,
    )

    /**
     * What the clicked option really fishes with:
     * - Lure with only stripy feathers = rainbow fish (Wiki Raw rainbow fish, 38);
     * - Harpoon without any harpoon after Otto's lesson = bare-handed (Wiki Barbarian Training), when the levels allow it.
     */
    fun actualTool(player: Player, requested: FishingTool): FishingTool {
        if (requested == FishingTool.FLY_FISHING_ROD && !player.inventory.contains(gg.rsmod.plugins.api.cfg.Items.FEATHER) &&
            player.inventory.contains(gg.rsmod.plugins.api.cfg.Items.STRIPY_FEATHER)) {
            return FishingTool.FLY_FISHING_ROD_RAINBOW_FISH
        }
        if ((requested == FishingTool.HARPOON_NON_SHARK || requested == FishingTool.HARPOON_SHARK) &&
            player.attr.has(gg.rsmod.game.model.attr.learnedBarbarianHarpooning) &&
            !hasItem(player, requested.id) && !dragonHarpoon(player, requested) && !barbTailHarpoon(player, requested)) {
            val bare = if (requested == FishingTool.HARPOON_SHARK) FishingTool.BAREHAND_SHARK else FishingTool.BAREHAND
            val fishing = player.skills.getCurrentLevel(Skills.FISHING)
            val strength = player.skills.getCurrentLevel(Skills.STRENGTH)
            if (bare.relevantFish(fishing, strength, 99).isNotEmpty()) return bare
        }
        return requested
    }

    /** The hits of one big net haul. A worn charged skills necklace adds about 0.4 percentage point (1 in 256) to the casket (Mod Ash). */
    fun bigNetCatch(player: Player, realLevel: Int, rollLevel: Int): List<Fish> {
        val necklace = SKILLS_NECKLACES.any { player.equipment.contains(it) }
        return FishingTool.BIG_FISHING_NET.relevantFish(realLevel, 99, 99).filter { fish ->
            val bonus = if (fish == Fish.CASKET && necklace) 1 else 0
            java.util.concurrent.ThreadLocalRandom.current().nextInt(256) < fish.chance(rollLevel) + bonus
        }
    }

    /** Wiki Raw karambwanji: one catch is 1 + Fishing level / 5 karambwanji. */
    fun karambwanjiAmount(level: Int): Int = 1 + level / 5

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
        if (fish == Fish.KARAMBWANJI && caught.hasSucceeded()) {
            player.inventory.add(fish.id, karambwanjiAmount(player.skills.getCurrentLevel(Skills.FISHING)) - 1)
        }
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
            Fish.SWAMP_WEED -> "You catch some swamp weed."
            else -> "You catch a ${fish.name.removePrefix("BAREHAND_").removePrefix("RAW_").lowercase().replace('_', ' ')}."
        }
}
