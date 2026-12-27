package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items

/**
 * What the RuneLite Quest Helper knows about a quest besides its steps (owner 22-12: "onze questhelper gelijk maken aan osrs
 * runelite quest helper"). Source: donor Zoinkwiz quest-helper QuestHelperQuest.java (type, difficulty) and questorders
 * OptimalQuestGuide / IronmanOptimalQuestGuide / ReleaseDate (the place in each order). The Temple at Senntisten only exists in
 * RS2: placed right after Desert Treasure. Recipe for Disaster is one quest here (the donor splits it), so its hardest part counts.
 */
class QuestInfo(val type: Type, val difficulty: Difficulty, val optimal: Int, val ironman: Int, val release: Int) {
    enum class Type { FREE, MEMBERS, MINIQUEST }

    /** The ordinals are sent to the client (RspsQuestHelper.DIFFICULTIES). */
    enum class Difficulty { NOVICE, INTERMEDIATE, EXPERIENCED, MASTER, GRANDMASTER, MINIQUEST }
}

/** An item the player brings himself to [step] (0 = the whole quest); any of [ids] counts, [ids] first names it. */
class QuestItemNeed(val step: Int, val amount: Int, vararg val ids: Int) {
    fun met(player: Player): Boolean = ids.sumOf { player.inventory.getItemCount(it) + player.equipment.getItemCount(it) } >= amount

    fun text(player: Player): String = "$amount x ${player.world.definitions.get(ItemDef::class.java, ids.first()).name}"
}

object QuestHelperInfo {
    val QUESTS: Map<String, QuestInfo> =
        mapOf(
            "A Night at the Theatre" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 221, 218, 158),
            "A Tail of Two Cats" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 168, 139, 87),
            "A Taste of Hope" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 174, 162, 147),
            "Animal Magnetism" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 90, 92, 126),
            "Beneath Cursed Sands" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 214, 213, 162),
            "Big Chompy Bird Hunting" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 92, 111, 52),
            "Biohazard" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 29, 19, 38),
            "Black Knights' Fortress" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.INTERMEDIATE, 19, 34, 12),
            "Contact!" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 121, 131, 127),
            "Cook's Assistant" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 0, 0, 0),
            "Darkness of Hallowvale" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 111, 115, 120),
            "Desert Treasure" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 164, 161, 77),
            "Desert Treasure II - The Fallen Empire" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.GRANDMASTER, 228, 223, 166),
            "Devious Minds" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 204, 204, 95),
            "Doric's Quest" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 15, 29, 11),
            "Dragon Slayer" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.EXPERIENCED, 114, 89, 17),
            "Dragon Slayer II" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.GRANDMASTER, 222, 219, 145),
            "Druidic Ritual" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 20, 30, 18),
            "Enakhra's Lament" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 143, 156, 97),
            "Ernest the Chicken" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 86, 91, 7),
            "Fairy Tale I - Growing Pains" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 52, 68, 99),
            "Fairy Tale II - Cure a Queen" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 192, 180, 117),
            "Fight Arena" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 24, 23, 32),
            "Fishing Contest" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 59, 105, 26),
            "Goblin Diplomacy" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 22, 69, 15),
            "Haunted Mine" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 156, 128, 66),
            "Hazeel Cult" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 27, 15, 33),
            "Heroes' Quest" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 153, 158, 22),
            "His Faithful Servants" to QuestInfo(QuestInfo.Type.MINIQUEST, QuestInfo.Difficulty.MINIQUEST, 189, 152, 209),
            "Holy Grail" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 34, 28, 30),
            "Icthlarin's Little Helper" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 47, 95, 78),
            "Imp Catcher" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 7, 64, 9),
            "In Aid of the Myreque" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 107, 83, 110),
            "In Search of the Myreque" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 105, 81, 68),
            "Jungle Potion" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 93, 44, 39),
            "King's Ransom" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 199, 191, 137),
            "Lost City" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 51, 67, 19),
            "Lunar Diplomacy" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 198, 189, 118),
            "Making Friends with My Arm" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 224, 215, 148),
            "Merlin's Crystal" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 33, 27, 21),
            "Monkey Madness" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 158, 142, 65),
            "Monkey Madness II" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.GRANDMASTER, 219, 216, 138),
            "Murder Mystery" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 35, 26, 47),
            "Nature Spirit" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 40, 40, 55),
            "One Small Favour" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 125, 138, 72),
            "Pirate's Treasure" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 72, 35, 16),
            "Plague City" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 25, 18, 35),
            "Priest in Peril" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 39, 39, 54),
            "Prince Ali Rescue" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 3, 61, 10),
            "Recipe for Disaster" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 53, 58, 100),
            "Regicide" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 113, 185, 59),
            "Roving Elves" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 161, 186, 70),
            "Rune Mysteries" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 5, 13, 51),
            "Scorpion Catcher" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 66, 43, 23),
            "Secrets of the North" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 225, 220, 165),
            "Shield of Arrav" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 79, 73, 6),
            "Shilo Village" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 94, 93, 41),
            "Song of the Elves" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.GRANDMASTER, 229, 222, 152),
            "Temple of Ikov" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 122, 137, 28),
            "The Dig Site" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 67, 56, 48),
            "The Eyes of Glouphrie" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 123, 132, 119),
            "The Fremennik Exiles" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.MASTER, 209, 211, 153),
            "The Fremennik Isles" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 116, 124, 129),
            "The Fremennik Trials" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 115, 123, 62),
            "The General's Shadow" to QuestInfo(QuestInfo.Type.MINIQUEST, QuestInfo.Difficulty.MINIQUEST, 188, 167, 199),
            "The Grand Tree" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 36, 54, 40),
            "The Knight's Sword" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.INTERMEDIATE, 17, 59, 14),
            "The Lost Tribe" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 44, 76, 81),
            "The Restless Ghost" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.NOVICE, 4, 3, 2),
            "The Temple at Senntisten" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.GRANDMASTER, 165, 162, 133),
            "Tower of Life" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.NOVICE, 30, 116, 130),
            "Tree Gnome Village" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 14, 14, 31),
            "Troll Stronghold" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.INTERMEDIATE, 109, 87, 57),
            "Underground Pass" to QuestInfo(QuestInfo.Type.MEMBERS, QuestInfo.Difficulty.EXPERIENCED, 112, 146, 42),
            "Vampyre Slayer" to QuestInfo(QuestInfo.Type.FREE, QuestInfo.Difficulty.INTERMEDIATE, 85, 45, 8),
        )

    /** Only what the player has to bring; whatever a quest hands out itself is not listed. */
    val ITEMS: Map<String, List<QuestItemNeed>> =
        mapOf(
            "Animal Magnetism" to listOf(QuestItemNeed(1, 1, Items.GHOSTSPEAK_AMULET), QuestItemNeed(1, 20, Items.ECTOTOKEN), QuestItemNeed(3, 5, Items.IRON_BAR)),
            "Fairy Tale I - Growing Pains" to listOf(QuestItemNeed(3, 1, Items.SECATEURS)),
            "Shield of Arrav" to listOf(QuestItemNeed(1, 20, Items.COINS_995)),
            "Nature Spirit" to listOf(QuestItemNeed(1, 1, Items.GHOSTSPEAK_AMULET), QuestItemNeed(4, 1, Items.GHOSTSPEAK_AMULET)),
            "Devious Minds" to listOf(QuestItemNeed(1, 1, Items.MITHRIL_2H_SWORD), QuestItemNeed(1, 1, Items.BOW_STRING)),
            "Making Friends with My Arm" to listOf(QuestItemNeed(2, 1, Items.BOLT_OF_CLOTH), QuestItemNeed(4, 1, Items.CADAVA_BERRIES)),
            "The General's Shadow" to listOf(QuestItemNeed(2, 40, Items.COINS_995)),
            "Black Knights' Fortress" to listOf(QuestItemNeed(1, 1, Items.BRONZE_MED_HELM), QuestItemNeed(1, 1, Items.IRON_CHAINBODY), QuestItemNeed(2, 1, Items.CABBAGE)),
            "Secrets of the North" to listOf(QuestItemNeed(1, 100, Items.COINS_995)),
            "The Fremennik Exiles" to listOf(QuestItemNeed(4, 1, Items.MOLTEN_GLASS), QuestItemNeed(4, 100, Items.ASTRAL_RUNE), QuestItemNeed(5, 2, Items.KEG_OF_BEER)),
            "Dragon Slayer" to
                listOf(
                    QuestItemNeed(3, 1, Items.WIZARDS_MIND_BOMB), QuestItemNeed(3, 1, Items.SILK), QuestItemNeed(3, 1, Items.LOBSTER_POT, Items.CRAYFISH_CAGE), QuestItemNeed(3, 1, Items.BOWL_UNFIRED),
                    QuestItemNeed(4, 2000, Items.COINS_995), QuestItemNeed(5, 1, Items.HAMMER), QuestItemNeed(5, 3, Items.PLANK), QuestItemNeed(5, 90, Items.STEEL_NAILS),
                ),
            "A Taste of Hope" to listOf(QuestItemNeed(5, 1, Items.EMERALD)),
            "Fishing Contest" to listOf(QuestItemNeed(1, 1, Items.SPADE), QuestItemNeed(2, 1, Items.FISHING_ROD), QuestItemNeed(2, 1, Items.GARLIC), QuestItemNeed(2, 5, Items.COINS_995)),
            "Murder Mystery" to listOf(QuestItemNeed(1, 1, Items.EMPTY_POT, Items.POT_OF_FLOUR)),
            "Big Chompy Bird Hunting" to listOf(
                QuestItemNeed(1, 1, Items.KNIFE),
                QuestItemNeed(1, 1, Items.CHISEL),
                QuestItemNeed(1, 1, Items.ACHEY_TREE_LOGS),
                QuestItemNeed(1, 24, Items.FEATHER),
                QuestItemNeed(1, 1, Items.WOLF_BONES),
            ),
            "Haunted Mine" to listOf(QuestItemNeed(5, 1, Items.CHISEL)),
            "Tower of Life" to listOf(QuestItemNeed(2, 1, Items.HAMMER), QuestItemNeed(2, 1, Items.SAW)),
            // The old quests (HelperRoutes) collect inside a stage, so their items count for the whole quest.
            "Cook's Assistant" to listOf(QuestItemNeed(0, 1, Items.EMPTY_POT, Items.POT_OF_FLOUR), QuestItemNeed(0, 1, Items.BUCKET, Items.BUCKET_OF_MILK)),
            "Doric's Quest" to listOf(QuestItemNeed(0, 6, Items.CLAY), QuestItemNeed(0, 4, Items.COPPER_ORE), QuestItemNeed(0, 2, Items.IRON_ORE)),
            "Druidic Ritual" to listOf(QuestItemNeed(0, 1, Items.RAW_BEEF), QuestItemNeed(0, 1, Items.RAW_CHICKEN), QuestItemNeed(0, 1, Items.RAW_BEAR_MEAT), QuestItemNeed(0, 1, Items.RAW_RAT_MEAT)),
            "Imp Catcher" to listOf(QuestItemNeed(0, 1, Items.BLACK_BEAD), QuestItemNeed(0, 1, Items.RED_BEAD), QuestItemNeed(0, 1, Items.WHITE_BEAD), QuestItemNeed(0, 1, Items.YELLOW_BEAD)),
            "Pirate's Treasure" to listOf(QuestItemNeed(0, 1, Items.WHITE_APRON), QuestItemNeed(0, 60, Items.COINS_995)),
            "Priest in Peril" to listOf(QuestItemNeed(0, 50, Items.RUNE_ESSENCE, Items.PURE_ESSENCE), QuestItemNeed(0, 1, Items.BUCKET)),
            "The Knight's Sword" to listOf(QuestItemNeed(0, 1, Items.REDBERRY_PIE), QuestItemNeed(0, 2, Items.IRON_BAR)),
            "Vampyre Slayer" to listOf(QuestItemNeed(0, 1, Items.BEER)),
        )

    /** The old quests' rewards as their completion scrolls give them (quests/impl; the quest point line is added from the quest list). */
    val OLD_REWARDS: Map<String, List<String>> =
        mapOf(
            "Cook's Assistant" to listOf("300 Cooking XP", "500 Coins", "20 Sardines", "Access to the Cook's Range"),
            "Doric's Quest" to listOf("1,300 Mining XP", "180 Coins", "Use of Doric's Anvils"),
            "Druidic Ritual" to listOf("250 Herblore XP", "Access to Herblore skill"),
            "Imp Catcher" to listOf("875 Magic XP", "An Amulet of Accuracy"),
            "Lost City" to listOf("Access to Zanaris"),
            "Pirate's Treasure" to listOf("One-Eyed Hector's Treasure Chest", "Pay-fare option to and from Karamja"),
            "Priest in Peril" to listOf("1,406 Prayer XP", "The Wolfbane Dagger", "Access to Morytania"),
            "Prince Ali Rescue" to listOf("700 Coins"),
            "Rune Mysteries" to listOf("Air talisman", "Access to the rune essence mine"),
            "The Knight's Sword" to listOf("12,725 Smithing XP"),
            "The Restless Ghost" to listOf("1,125 Prayer XP"),
            "Vampyre Slayer" to listOf("4,825 Attack XP"),
        )

    /** The gear a step asks for (RuneLite: "Recommended items"): read from the step itself, a fight or its tip. */
    fun recommended(step: QuestStep): List<String> {
        val tip = step.tip?.lowercase() ?: ""
        val out = mutableListOf<String>()
        if (step.fight != null) out += "Combat gear"
        if ("food" in tip && "rot your food" !in tip) out += "Food"
        if ("prayer potion" in tip) out += "Prayer potions"
        if ("antifire" in tip) out += "Antifire potion"
        if ("antipoison" in tip) out += "Antipoison"
        return out
    }
}
