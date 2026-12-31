package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.diaries.DiaryTasks
import gg.rsmod.plugins.content.quests.foundation.MonkeyMadnessII

/**
 * Impling capture. The baby to dragon jars carry the OSRS Wiki tables ("<Name> impling jar"; run 26-12, before that the 2011 lists of
 * Novite); spirit, kingly (and zombie/pirate) implings do not exist in OSRS and have no spawns, their old lists stay as they were.
 * Baby impling jar: OSRS also has "Nothing" at 1/10; here the eight common items share that tenth.
 */
data class ImplingTier(
    val npcId: Int,
    val jarItem: Int,
    val level: Int,
    val xp: Double,
    val common: List<Pair<Int, IntRange>>,
    val rare: List<Pair<Int, IntRange>>,
    val puroPuroXp: Double = xp,
) {
    fun captureXp(tile: Tile): Double = if (DiaryTasks.PURO_PURO.has(tile)) puroPuroXp else xp
}

object ImplingData {
    // OSRS Wiki Dragon impling jar. The nineteenth row is gated by the existing MMII quest
    // status; unfinished accounts reroll over these 18 equal slots (Mod Ash, 2020-05-20).
    val dragonJar = ImplingTier(
        npcId = Npcs.DRAGON_IMPLING, jarItem = Items.DRAGON_IMPLING_JAR, level = 83, xp = 300.0, puroPuroXp = 65.0,
        common = listOf(
            9193 to 10..30, 9193 to 36..36, 4093 to 1..1, 1705 to 3..3, 1703 to 2..2,
            11212 to 100..250, 9341 to 10..40, 1305 to 1..1, 5699 to 3..3,
            11230 to 100..250, 1616 to 3..3, 11232 to 100..350, 11237 to 100..350,
            535 to 100..300, 537 to 50..100, 5316 to 1..1, 5300 to 6..6, 7219 to 15..15,
        ),
        rare = emptyList(),
    )
    val TIERS =
        listOf(
            ImplingTier(
                npcId = Npcs.BABY_IMPLING,
                jarItem = Items.BABY_IMPLING_JAR,
                level = 17,
                xp = 20.0,
                puroPuroXp = 18.0,
                common = listOf(
                    Items.CHISEL to 1..1, Items.THREAD to 1..1, Items.NEEDLE to 1..1,
                    Items.KNIFE to 1..1, Items.CHEESE to 1..1, Items.HAMMER to 1..1,
                    Items.BALL_OF_WOOL to 1..1, Items.ANCHOVIES to 1..1,
                ),
                rare = listOf(
                    Items.SPICE to 1..1, Items.FLAX to 1..1, Items.MUD_PIE to 1..1,
                    Items.SEAWEED to 1..1, Items.AIR_TALISMAN to 1..1, Items.SILVER_BAR to 1..1,
                    Items.SAPPHIRE to 1..1, Items.HARD_LEATHER to 1..1, Items.LOBSTER to 1..1,
                    Items.SOFT_CLAY to 1..1,
                ),
            ),
            ImplingTier(
                npcId = Npcs.YOUNG_IMPLING,
                jarItem = Items.YOUNG_IMPLING_JAR,
                level = 22,
                xp = 22.0,
                puroPuroXp = 20.0,
                common = listOf(
                    Items.STEEL_NAILS to 5..5, Items.LOCKPICK to 1..1, Items.PURE_ESSENCE to 1..1,
                    Items.TUNA to 1..1, Items.CHOCOLATE_SLICE to 1..1, Items.STEEL_HATCHET to 1..1,
                    Items.MEAT_PIZZA to 1..1, Items.COAL to 1..1, Items.BOW_STRING to 1..1,
                ),
                rare = listOf(
                    Items.SNAPE_GRASS to 1..1, Items.SOFT_CLAY to 1..1, Items.STUDDED_CHAPS to 1..1,
                    Items.STEEL_FULL_HELM to 1..1, Items.OAK_PLANK to 1..1, Items.DEFENCE_POTION_3 to 1..1,
                    Items.MITHRIL_BAR to 1..1, Items.YEW_LONGBOW to 1..1, Items.GARDEN_PIE to 1..1,
                    Items.JANGERBERRIES to 1..1,
                ),
            ),
            ImplingTier(
                npcId = Npcs.GOURMET_IMPLING,
                jarItem = Items.GOURM_IMPLING_JAR,
                level = 28,
                xp = 24.0,
                puroPuroXp = 22.0,
                common = listOf(
                    Items.TUNA to 1..1, Items.TUNA to 1..1, Items.BASS to 1..1,
                    Items.CURRY to 1..1, Items.MEAT_PIE to 1..1, Items.CHOCOLATE_CAKE to 1..1,
                    Items.FROG_SPAWN to 1..1, Items.SPICE to 1..1, Items.CURRY_LEAF to 1..1,
                ),
                rare = listOf(
                    Items.UGTHANKI_KEBAB to 1..1, Items.LOBSTER_NOTED to 4..4, Items.SHARK_NOTED to 3..3,
                    Items.FISH_PIE to 1..1, Items.CHEFS_DELIGHT to 1..1, Items.RAINBOW_FISH_NOTED to 5..5,
                    Items.GARDEN_PIE_NOTED to 6..6, Items.SWORDFISH_NOTED to 3..3, Items.STRAWBERRIES_5 to 1..1,
                    Items.COOKED_KARAMBWAN_NOTED to 2..2,
                ),
            ),
            ImplingTier(
                npcId = Npcs.EARTH_IMPLING,
                jarItem = Items.EARTH_IMPLING_JAR,
                level = 36,
                xp = 27.0,
                puroPuroXp = 25.0,
                common = listOf(
                    Items.FIRE_TALISMAN to 1..1, Items.EARTH_TALISMAN to 1..1, Items.EARTH_TIARA to 1..1,
                    Items.EARTH_RUNE to 32..32, Items.MITHRIL_ORE to 1..1, Items.BUCKET_OF_SAND_NOTED to 4..4,
                    Items.UNICORN_HORN to 1..1, Items.COMPOST_NOTED to 6..6, Items.GOLD_ORE to 1..1,
                ),
                rare = listOf(
                    Items.STEEL_BAR to 1..1, Items.MITHRIL_PICKAXE to 1..1, Items.WILDBLOOD_SEED to 2..2,
                    Items.JANGERBERRY_SEED to 2..2, Items.SUPERCOMPOST_NOTED to 2..2, Items.MITHRIL_ORE_NOTED to 3..3,
                    Items.HARRALANDER_SEED to 2..2, Items.COAL_NOTED to 6..6, Items.EMERALD_NOTED to 2..2,
                    Items.RUBY to 1..1,
                ),
            ),
            ImplingTier(
                npcId = Npcs.ESSENCE_IMPLING,
                jarItem = Items.ESS_IMPLING_JAR,
                level = 42,
                xp = 29.0,
                puroPuroXp = 27.0,
                common = listOf(
                    Items.PURE_ESSENCE_NOTED to 20..20, Items.WATER_RUNE to 30..30, Items.AIR_RUNE to 30..30,
                    Items.FIRE_RUNE to 50..50, Items.MIND_RUNE to 25..25, Items.BODY_RUNE to 28..28,
                    Items.CHAOS_RUNE to 4..4, Items.COSMIC_RUNE to 4..4, Items.MIND_TALISMAN to 1..1,
                ),
                rare = listOf(
                    Items.PURE_ESSENCE_NOTED to 35..35, Items.LAVA_RUNE to 4..4, Items.MUD_RUNE to 4..4,
                    Items.SMOKE_RUNE to 4..4, Items.STEAM_RUNE to 4..4, Items.DEATH_RUNE to 13..13,
                    Items.LAW_RUNE to 13..13, Items.BLOOD_RUNE to 7..7, Items.SOUL_RUNE to 11..11,
                    Items.NATURE_RUNE to 13..13,
                ),
            ),
            ImplingTier(
                npcId = Npcs.ECLECTIC_IMPLING,
                jarItem = Items.ECLECTIC_IMPLING_JAR,
                level = 50,
                xp = 32.0,
                puroPuroXp = 30.0,
                common = listOf(
                    Items.MITHRIL_PICKAXE to 1..1, Items.CURRY_LEAF to 1..1, Items.SNAPE_GRASS to 1..1,
                    Items.AIR_RUNE to 30..60, Items.OAK_PLANK_NOTED to 4..4, Items.CANDLE_LANTERN to 1..1,
                    Items.GOLD_ORE to 1..1, Items.GOLD_BAR_NOTED to 5..5, Items.UNICORN_HORN to 1..1,
                ),
                rare = listOf(
                    Items.ADAMANT_KITESHIELD to 1..1, Items.BLUE_DHIDE_CHAPS to 1..1, Items.RED_SPIKY_VAMBRACES to 1..1,
                    Items.RUNE_DAGGER to 1..1, Items.BATTLESTAFF to 1..1, Items.ADAMANTITE_ORE_NOTED to 10..10,
                    Items.SLAYERS_RESPITE_NOTED to 2..2, Items.WILD_PIE to 1..1, Items.WATERMELON_SEED to 3..3,
                    Items.DIAMOND to 1..1,
                ),
            ),
            ImplingTier(
                npcId = Npcs.NATURE_IMPLING,
                jarItem = Items.NATURE_IMPLING_JAR,
                level = 58,
                xp = 36.0,
                puroPuroXp = 34.0,
                common = listOf(
                    Items.LIMPWURT_SEED to 1..1, Items.JANGERBERRY_SEED to 1..1, Items.BELLADONNA_SEED to 1..1,
                    Items.HARRALANDER_SEED to 1..1, Items.CACTUS_SPINE to 1..1, Items.MAGIC_LOGS to 1..1,
                    Items.CLEAN_TARROMIN_NOTED to 4..4, Items.COCONUT to 1..1, Items.IRIT_SEED to 1..1,
                ),
                rare = listOf(
                    Items.CURRY_TREE_SEED to 1..1, Items.ORANGE_TREE_SEED to 1..1, Items.CLEAN_SNAPDRAGON to 1..1,
                    Items.KWUARM_SEED to 1..1, Items.AVANTOE_SEED to 5..5, Items.WILLOW_SEED to 1..1,
                    Items.TORSTOL_SEED to 1..1, Items.RANARR_SEED to 1..1, Items.CLEAN_TORSTOL_NOTED to 2..2,
                    Items.DWARF_WEED_SEED to 1..1,
                ),
            ),
            ImplingTier(
                npcId = Npcs.MAGPIE_IMPLING,
                jarItem = Items.MAGPIE_IMPLING_JAR,
                level = 65,
                xp = 216.0,
                puroPuroXp = 44.0,
                common = listOf(
                    Items.BLACK_DRAGONHIDE_NOTED to 6..6, Items.BLACK_DRAGONHIDE_NOTED to 6..6, Items.DIAMOND_AMULET_NOTED_1701 to 3..3,
                    Items.AMULET_OF_POWER_NOTED to 3..3, Items.RING_OF_FORGING_NOTED to 3..3, Items.SPLITBARK_GAUNTLETS to 1..1,
                    Items.MYSTIC_BOOTS to 1..1, Items.MYSTIC_GLOVES to 1..1, Items.RUNE_WARHAMMER to 1..1,
                    Items.RING_OF_LIFE_NOTED to 4..4, Items.RUNE_SQ_SHIELD to 1..1, Items.DRAGON_DAGGER to 1..1,
                    Items.NATURE_TIARA to 1..1, Items.RUNE_BAR_NOTED to 2..2, Items.DIAMOND_NOTED to 4..4,
                    Items.PINEAPPLE_SEED to 1..1, Items.RING_OF_RECOIL_NOTED to 3..3, Items.LOOP_HALF_OF_A_KEY to 1..1,
                    Items.TOOTH_HALF_OF_A_KEY to 1..1, Items.SNAPDRAGON_SEED to 1..1, Items.SINISTER_KEY to 1..1,
                ),
                rare = emptyList(),
            ),
            ImplingTier(
                npcId = Npcs.NINJA_IMPLING,
                jarItem = Items.NINJA_IMPLING_JAR,
                level = 74,
                xp = 240.0,
                puroPuroXp = 50.0,
                common = listOf(
                    Items.SNAKESKIN_BOOTS to 1..1, Items.SPLITBARK_HELM to 1..1, Items.MYSTIC_BOOTS to 1..1,
                    Items.RUNE_CHAINBODY to 1..1, Items.MYSTIC_GLOVES to 1..1, Items.OPAL_MACHETE to 1..1,
                    Items.RUNE_CLAWS to 1..1, Items.RUNE_SCIMITAR to 1..1, Items.DRAGON_DAGGER_P_5680 to 1..1,
                    Items.RUNE_ARROW to 70..70, Items.RUNE_DART to 70..70, Items.RUNE_KNIFE to 40..40,
                    Items.RUNE_THROWNAXE to 50..50, Items.ONYX_BOLTS to 2..2, Items.ONYX_BOLT_TIPS to 4..4,
                    Items.BLACK_DRAGONHIDE_NOTED to 10..10, Items.PRAYER_POTION_3_NOTED to 4..4, Items.WEAPON_POISON_NOTED_5938 to 4..4,
                    Items.DAGANNOTH_HIDE_NOTED to 3..3,
                ),
                rare = emptyList(),
            ),
            ImplingTier(
                npcId = Npcs.SPIRIT_IMPLING,
                jarItem = Items.SPIRIT_IMPLING_JAR,
                level = 83,
                xp = 400.0,
                common = listOf(2135 to 25..25, 2139 to 25..25, 9979 to 15..15, 3363 to 5..5, 1934 to 14..14, 1964 to 25..25),
                rare = listOf(2360 to 1..1, 2361 to 1..1, 2363 to 1..1, 6155 to 1..1, 7939 to 1..1, 10819 to 7..7),
            ),
            ImplingTier(
                npcId = Npcs.KINGLY_IMPLING,
                jarItem = Items.KINGLY_IMPLING_JAR,
                level = 98,
                xp = 480.0,
                common = listOf(1705 to 3..11, 1684 to 3..3, 1618 to 17..34, 990 to 2..2),
                rare = listOf(1631 to 1..1, 1615 to 1..1, 9341 to 40..70, 9342 to 57..57, 11212 to 40..144, 9193 to 62..70, 11230 to 182..319, 11232 to 70..70),
            ),
        )

    fun byNpc(npc: Int): ImplingTier? = JAR_TIERS.firstOrNull { it.npcId == npc }

    val JAR_TIERS = TIERS + dragonJar

    /** OSRS Wiki, every impling jar with a rare list: nine or ten items at 1/10 each and ten at 1/100 each. */
    const val RARE_PERCENT = 10
    const val GRUBBY_KEY_DENOMINATOR = 500

    /** OSRS Wiki "Gourmet impling jar": a grubby key 1/500, on top of the ordinary loot. */
    fun grubbyKey(tier: ImplingTier): Boolean = tier.npcId == Npcs.GOURMET_IMPLING

    fun rollGrubbyKey(player: Player, tier: ImplingTier): Item? =
        if (grubbyKey(tier) && player.world.random(1..GRUBBY_KEY_DENOMINATOR) == 1) Item(KourendItems.GRUBBY_KEY) else null

    const val EMPTY_JAR_PERCENT = 90

    fun mainLoot(player: Player, tier: ImplingTier): List<Pair<Int, IntRange>> =
        mainLoot(tier, tier === dragonJar && MonkeyMadnessII.isFinished(player))

    fun mainLoot(tier: ImplingTier, finishedMonkeyMadnessII: Boolean): List<Pair<Int, IntRange>> =
        if (tier === dragonJar && finishedMonkeyMadnessII) {
            tier.common + (Items.DRAGON_JAVELIN_TIPS to 25..35)
        } else tier.common

    fun byJar(item: Int): ImplingTier? = JAR_TIERS.firstOrNull { it.jarItem == item }
}

object Impling {
    private const val CATCH_ANIM = 6606

    /** Hunter level of the impling to the low and high end of its 'catch chance' chart with a butterfly net (OSRS Wiki, 31-12-2026). */
    private val CHANCES =
        sortedMapOf(
            17 to (79 to 402), 22 to (69 to 351), 28 to (61 to 325), 36 to (51 to 302), 42 to (40 to 275), 50 to (30 to 250), 58 to (20 to 200),
            65 to (15 to 177), 74 to (10 to 151), 80 to (8 to 141), 83 to (5 to 125), 89 to (3 to 100),
        )

    /** Barehanded or with the magic net adds 20 to both ends. An impling OSRS does not have uses the chart of the one just below its level. */
    fun chanceRange(
        level: Int,
        plainNet: Boolean,
    ): Pair<Int, Int> {
        val (low, high) = CHANCES[CHANCES.keys.lastOrNull { it <= level } ?: CHANCES.firstKey()]!!
        return if (plainNet) low to high else low + 20 to high + 20
    }

    fun catch(
        player: Player,
        npc: Npc,
    ) {
        val tier = ImplingData.byNpc(npc.id) ?: return
        val net = player.hasEquipped(EquipmentType.WEAPON, Items.BUTTERFLY_NET, Items.MAGIC_BUTTERFLY_NET)
        val requiredLevel = if (net) tier.level else tier.level + 10
        val level = player.skills.getMaxLevel(Skills.HUNTER)
        if (level < requiredLevel) {
            player.filterableMessage(
                if (net) {
                    "You need a Hunter level of $requiredLevel to catch this impling."
                } else {
                    "You need a Hunter level of $requiredLevel to catch this impling barehanded."
                },
            )
            return
        }
        val hasJar = player.inventory.getItemCount(Items.IMPLING_JAR) > 0
        if (!hasJar && player.inventory.isFull) {
            player.filterableMessage("You'll need to clear some space in your pack to catch this impling barehanded.")
            return
        }
        player.animate(CATCH_ANIM)
        player.filterableMessage("You swing your net...")
        player.queue {
            wait(2)
            val (low, high) = chanceRange(tier.level, player.hasEquipped(EquipmentType.WEAPON, Items.BUTTERFLY_NET))
            val chance = interpolate(low, high, gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.HUNTER))
            if (chance <= RANDOM.nextInt(256)) {
                player.filterableMessage("...you stumble and miss the ${npc.name.lowercase()}.")
                return@queue
            }
            // Someone else caught it during the swing, or the jar left the pack: nothing is caught twice, no jar appears from nowhere.
            if (!player.world.npcs.contains(npc)) {
                player.filterableMessage("...but the impling is already gone.")
                return@queue
            }
            val jarred = player.inventory.remove(Items.IMPLING_JAR, 1, assureFullRemoval = true).hasSucceeded()
            player.world.remove(npc)
            player.addXp(Skills.HUNTER, tier.captureXp(npc.tile), checkBrawlingGloves = true)
            gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGathering(player) // ONTBREKEND 25
            if (jarred) {
                player.inventory.add(tier.jarItem, 1)
                player.filterableMessage("You manage to catch the impling and squeeze it into a jar.")
            } else {
                rollLoot(player, tier)
                player.filterableMessage("You manage to catch the impling and acquire some loot.")
            }
        }
    }

    fun openJar(
        player: Player,
        jarItem: Int,
    ) {
        val tier = ImplingData.byJar(jarItem) ?: return
        val slot = player.getInteractingItemSlot()
        val held = player.inventory[slot]?.takeIf { it.id == jarItem } ?: return
        // Void Impling.kt requires two free spaces before rolling, including a possible clue.
        if (player.inventory.freeSlotCount < 2) {
            player.filterableMessage("You'll need to clear some space in your pack before looting the jar.")
            return
        }
        val rare = tier.rare.isNotEmpty() && player.world.random(0..99) < ImplingData.RARE_PERCENT
        val table = if (rare) tier.rare else ImplingData.mainLoot(player, tier)
        val (item, amounts) = table[player.world.random(table.indices)]
        val amount = player.world.random(amounts)
        val broken = player.world.random(0..99) < 100 - ImplingData.EMPTY_JAR_PERCENT
        val rewards = mutableListOf(Item(item, amount))
        if (!broken) rewards += Item(Items.IMPLING_JAR)
        gg.rsmod.plugins.content.scrolls.ClueImplings.roll(player, tier.npcId)?.let { rewards += it }
        ImplingData.rollGrubbyKey(player, tier)?.let { rewards += it }
        val staged = ItemContainer(player.inventory)
        staged[slot] = null
        if (rewards.any { !staged.add(it, assureFullInsertion = true).hasSucceeded() }) {
            player.filterableMessage("You'll need to clear some space in your pack before looting the jar.")
            return
        }
        if (player.inventory[slot] !== held) return
        for (i in 0 until staged.capacity) {
            val old = player.inventory[i]
            val next = staged[i]
            // Keep unrelated item identities intact (other pending actions may hold their reference).
            if (old?.id != next?.id || old?.amount != next?.amount || old?.attr != next?.attr) player.inventory[i] = next
        }
        if (broken) player.filterableMessage("You break the jar as you try to open it. You throw the shattered remains away.")
    }

    private fun rollLoot(
        player: Player,
        tier: ImplingTier,
    ) {
        val rare = tier.rare.isNotEmpty() && RANDOM.nextInt(100) < ImplingData.RARE_PERCENT
        val table = if (rare) tier.rare else ImplingData.mainLoot(player, tier)
        if (table.isEmpty()) return
        val (item, amounts) = table[RANDOM.nextInt(table.size)]
        val amount = amounts.first + RANDOM.nextInt(amounts.last - amounts.first + 1)
        if (player.inventory.hasSpace) {
            player.inventory.add(item, amount)
        } else {
            player.world.spawn(GroundItem(item, amount, player.tile, player))
        }
        gg.rsmod.plugins.content.scrolls.ClueImplings.roll(player, tier.npcId)?.let { clue ->
            if (!player.inventory.add(clue, assureFullInsertion = true).hasSucceeded())
                player.world.spawn(gg.rsmod.plugins.content.scrolls.ClueGroundItems.configure(GroundItem(clue, player.tile, player)))
        }
        ImplingData.rollGrubbyKey(player, tier)?.let { key ->
            if (!player.inventory.add(key, assureFullInsertion = true).hasSucceeded()) player.world.spawn(GroundItem(key, player.tile, player))
        }
    }
}
