package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.content.scrolls.TreasureTrailSherlock as ClueTasks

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

    /** LIJST 24-12 point 4: the OSRS tiles of the anglerfish spots (Port Piscarilius) and the sacred eel spots (Zul-Andra). */
    val ANGLERFISH_SPOTS = listOf(Triple(1826, 3770, 0), Triple(1827, 3770, 0), Triple(1833, 3769, 0))
    val SACRED_EEL_SPOTS = listOf(Triple(2199, 3066, 0), Triple(2182, 3067, 0))

    /**
     * Our cache has no own npc for these two OSRS spots, so they are the Bait-only spot (npc 233) on the OSRS tiles and the tile says
     * what the bait option catches there: sandworms -> anglerfish, fishing bait -> sacred eel.
     */
    fun spotTool(x: Int, z: Int, height: Int, requested: FishingTool): FishingTool {
        if (requested != FishingTool.FISHING_ROD_SEA) return requested
        val at = Triple(x, z, height)
        return when (at) {
            in ANGLERFISH_SPOTS -> FishingTool.ANGLER_ROD
            in SACRED_EEL_SPOTS -> FishingTool.SACRED_EEL_ROD
            else -> requested
        }
    }

    /**
     * Angler's outfit (OSRS Wiki): hat 0.4%, top 0.8%, waders 0.6%, boots 0.2% more Fishing xp, 2.5% for the full set. A piece of the
     * spirit angler's outfit is as good, also in a mixed set.
     * [worn]: the worn item ids.
     */
    fun anglerBonus(worn: Set<Int>): Double {
        val spirit = gg.rsmod.plugins.content.activity.tempoross.Tempoross.SPIRIT_ANGLER
        val parts = listOf(FishingItems.ANGLER_HAT to 0.004, FishingItems.ANGLER_TOP to 0.008, FishingItems.ANGLER_WADERS to 0.006, FishingItems.ANGLER_BOOTS to 0.002)
            .mapIndexed { i, (item, bonus) -> (item in worn || spirit[i] in worn) to bonus }
        return if (parts.all { it.first }) 0.025 else parts.filter { it.first }.sumOf { it.second }
    }

    const val SACRED_EEL_COOKING = 72

    /**
     * Sacred eel dissected with a knife (OSRS Wiki): at 72-79 Cooking 3-5 Zulrah's scales, one more per 8 levels up to 7-9 from 104.
     * [roll] is 0, 1 or 2.
     */
    fun sacredEelScales(cooking: Int, roll: Int): Int = (3 + (cooking - SACRED_EEL_COOKING).coerceAtLeast(0) / 8).coerceAtMost(7) + roll.coerceIn(0, 2)

    /** 100 Cooking xp plus 3 for every scale. */
    fun sacredEelXp(scales: Int): Double = 100.0 + 3 * scales

    private fun anglerBonus(player: Player): Double = anglerBonus(player.equipment.filterNotNull().map { it.id }.toSet())

    /** Spirit flakes (OSRS Wiki): no extra catch for the non-fish of the big net and the swamp, or for stackable karambwanji. */
    private val NO_FLAKES = setOf(Fish.CASKET, Fish.OYSTER, Fish.SEAWEED, Fish.LEATHER_GLOVES, Fish.LEATHER_BOOTS, Fish.SWAMP_WEED, Fish.KARAMBWANJI, Fish.FROG_SPAWN)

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
        val tool = actualTool(player, spotTool(fishingSpot.tile.x, fishingSpot.tile.z, fishingSpot.tile.height, requested))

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
            gg.rsmod.plugins.content.skills.summoning.FamiliarUpkeep.fishing(player)
            val harpoon = betterHarpoon(player, tool)
            player.animate(swing(player, tool, harpoon))
            val lure = if (tool.fish.any(SharkLure::isShark)) SharkLure.of(player) else null
            task.wait(waitTime)
            // Audit 25-12: the spot can have moved and the bait or tool can be gone since the cast; no catch then.
            if (!canFish(player, tool, fishingSpot)) break
            // Invisible familiar boost: raises the success roll only, never a requirement.
            // OSRS: the invisible boosts (familiar, +7 inside the Fishing Guild) never unlock a fish, they only raise the roll.
            val realLevel = player.skills.getCurrentLevel(Skills.FISHING)
            val fishingLevel = SummoningBoosts.effectiveLevel(player, Skills.FISHING) + guildBoost(player)
            val strengthLevel = player.skills.getCurrentLevel(Skills.STRENGTH)
            val agilityLevel = player.skills.getCurrentLevel(Skills.AGILITY)
            if (tool == FishingTool.BIG_FISHING_NET) {
                // Wiki Big fishing net: every one of the 9 rolls that hits is caught, as far as the inventory has room.
                for (fish in bigNetCatch(player, realLevel, fishingLevel)) {
                    if (player.inventory.isFull && !FishBarrel.takesCatch(player)) break
                    handleFishCaught(player, tool, fish, null)
                }
            } else {
                for (fish in tool.relevantFish(realLevel, strengthLevel, agilityLevel)) {
                    val extra = fish == Fish.DARK_CRAB && gg.rsmod.plugins.content.diaries.DiaryItems.darkCrabBonus(player) && fish.rollDarkCrabBonus(fishingLevel)
                    if (extra || fish.roll(fishingLevel, harpoon?.boost ?: 1.0, lure?.chance ?: 1.0)) {
                        handleFishCaught(player, tool, fish, harpoon, lure)
                        break
                    }
                }
            }
            // Wiki Fishing: one catch roll every 5 ticks (was 4); sharks every 6, sooner with lures (Wiki Shark lure).
            val ticks = if (tool.fish.any(SharkLure::isShark)) lure?.ticks(player.world.random(1) == 0) ?: SharkLure.TICKS else waitTime * 2 + 1
            task.wait(ticks - waitTime)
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

        if (!hasItem(player, tool.id) && !dragonHarpoon(player, tool) && !barbTailHarpoon(player, tool) &&
            !(tool.option == "harpoon" && gg.rsmod.plugins.content.skills.summoning.FamiliarPerks.actsAsHarpoon(player))
        ) {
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

        if (player.inventory.isFull && !FishBarrel.takesCatch(player)) {
            player.message("You don't have enough space in your inventory.")
            return false
        }

        return true
    }

    /** The better harpoon a harpoon option is fished with ([Harpoons]: dragon from 61, crystal from 71, infernal from 75), or null. */
    fun betterHarpoon(player: Player, tool: FishingTool): Harpoons.Kind? = if (tool.option == "harpoon") Harpoons.best(player) else null

    /** SPELER-20270102-33: a better harpoon, and the barb-tail one without an ordinary harpoon, is the harpoon in hand. */
    private fun swing(player: Player, tool: FishingTool, harpoon: Harpoons.Kind?): Int {
        val barbTail = harpoon == null && barbTailHarpoon(player, tool) && !player.inventory.contains(gg.rsmod.plugins.api.cfg.Items.HARPOON)
        val item = harpoon?.item ?: gg.rsmod.plugins.api.cfg.Items.BARBTAIL_HARPOON.takeIf { barbTail }
        return item?.let { gg.rsmod.plugins.content.skills.ToolSwings.harpoon(it) } ?: tool.animation
    }

    /** Dragon harpoon or better (OSRS Wiki): held or carried, it replaces the harpoon. */
    fun dragonHarpoon(player: Player, tool: FishingTool): Boolean = betterHarpoon(player, tool) != null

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
    ) = itemId == null || TackleBox.bait(player, itemId) != null

    private fun handleFishCaught(
        player: Player,
        tool: FishingTool,
        fish: Fish,
        harpoon: Harpoons.Kind?,
        lure: SharkLure? = null,
    ) {
        val xp = lure?.xp ?: fish.xp
        lure?.let { repeat(it.amount) { TackleBox.useBait(player, listOf(SharkLure.ITEM)) } }
        if (harpoon == Harpoons.Kind.CRYSTAL) Harpoons.useCharge(player, harpoon)
        if (Harpoons.infernalCooks(player, harpoon, fish.id)) {
            // Wiki Infernal harpoon: the fish is cooked away, the Fishing xp is still given.
            tool.baitId?.let { TackleBox.useBait(player, it) }
            player.addXp(Skills.FISHING, xp * (1 + anglerBonus(player)), checkBrawlingGloves = true)
            gg.rsmod.plugins.content.activity.fist_of_guthix.FogGloves.caught(player, fish.id)
            return
        }
        // SPELER-20261231-19 (OSRS Wiki): a big bass, swordfish or shark now and then in place of the raw one, with the raw fish's experience.
        gg.rsmod.plugins.content.areas.poh.PohTrophies.rollBigFish(fish.id)?.let { big ->
            gg.rsmod.plugins.content.areas.poh.PohTrophies.giveBigFish(player, big)
            player.playSound(id = Sfx.FISH_SWIM)
            tool.baitId?.let { TackleBox.useBait(player, it) }
            player.addXp(Skills.FISHING, xp * (1 + anglerBonus(player)), checkBrawlingGloves = true)
            return
        }
        player.filterableMessage(caughtMessage(fish))
        player.playSound(id = Sfx.FISH_SWIM)

        tool.baitId?.let { TackleBox.useBait(player, it) }
        // Fish barrel: an open barrel takes the catch, also when the inventory is full.
        val caught =
            if (player.inventory.isFull && FishBarrel.takesCatch(player) && FishBarrel.store(player, fish.id, 1) == 1) {
                gg.rsmod.game.model.container.ItemTransaction(1, 1, emptyList())
            } else {
                gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling.give(player, fish.id).also {
                    if (it.hasSucceeded()) FishBarrel.absorb(player, fish.id, it.completed)
                }
            }
        // Spirit flakes (OSRS Wiki): one flake per fish caught, 50% chance of a second fish, no xp for it.
        if (caught.hasSucceeded() && fish !in NO_FLAKES && player.inventory.remove(FishingItems.SPIRIT_FLAKES, 1).hasSucceeded() &&
            java.util.concurrent.ThreadLocalRandom.current().nextBoolean() && !Harpoons.infernalCooks(player, harpoon, fish.id)) {
            if (player.inventory.isFull && FishBarrel.takesCatch(player)) {
                FishBarrel.store(player, fish.id, 1)
            } else if (player.inventory.add(fish.id, 1).hasSucceeded()) {
                FishBarrel.absorb(player, fish.id, 1)
            }
        }
        if (fish == Fish.KARAMBWANJI && caught.hasSucceeded()) {
            player.inventory.add(fish.id, karambwanjiAmount(player.skills.getCurrentLevel(Skills.FISHING)) - 1)
        }
        if (caught.hasSucceeded() && fish.id == gg.rsmod.plugins.api.cfg.Items.RAW_SHARK) ClueTasks.succeeded(player, ClueTasks.Action.SHARK)
        gg.rsmod.plugins.content.skills.summoning.SkillingPets.fishing(player, fish, lure?.petRarity ?: 1)
        gg.rsmod.plugins.content.scrolls.ClueSkilling.fishing(player, fish)

        player.addXp(Skills.FISHING, xp * (1 + anglerBonus(player)), checkBrawlingGloves = true)
        gg.rsmod.plugins.content.activity.fist_of_guthix.FogGloves.caught(player, fish.id)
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
            Fish.ANGLERFISH -> "You catch an anglerfish."
            else -> "You catch a ${fish.name.removePrefix("BAREHAND_").removePrefix("RAW_").lowercase().replace('_', ' ')}."
        }
}
