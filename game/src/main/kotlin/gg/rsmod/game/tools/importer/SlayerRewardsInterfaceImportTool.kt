package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * N522 2e (owner 2026-11-05 06:3x: "Slayer-unlocks kopen via het geimporteerde OSRS Slayer Rewards-venster (426)"): the OSRS
 * "Slayer Rewards" screen built as revision-667 if3 interface [INTERFACE_ID], the same route as [DeathsOfficeInterfaceImportTool]
 * (static components, OSRS sprites copied byte for byte, the server fills them with IF_SETTEXT / IF_SETHIDE / IF_SETOBJECT /
 * IF_SETGRAPHIC).
 *
 * Sources (read-only):
 *  - OSRS interface 426 (cache 2686): window 488x325, tab row 468x22 at (10, 38), content 468x257 at (10, 60), the confirm panel
 *    268x200 with Back / Confirm 85x22 at (33, 165) / (150, 165);
 *  - RuneStar cs2-scripts (C:\RSPS\reference\osrs-cs2-slayer-rewards): slayer_rewards_tabs/tab (85x22 "combatboxesmed" 0/1, one
 *    every 86 px, p11 orange shadowed text, "Reward points: N" in the rest of the row), slayer_rewards_unlock_draw (two columns
 *    of (452 - 4) / 2 px boxes: white fill transparency 245, outlines 0e0e0c / 474745, the 36x32 icon at +5,+5, the 16x16 status
 *    graphic at +41,+14, the p12 name at +57,+6 162x32, the p11 description at +5,+37 214 px wide, height lines * 10 + 2, box
 *    height = the taller of the pair + 42, 3 px between pairs), script413 (status: options_radio_buttons 4 = Unlock, 6 = unlocked),
 *    slayer_rewards_etcetera_draw (the "Extend remaining ..." options button under the Extend list), slayer_rewards_buy_init
 *    (five columns of 452 / 5 px: the item 36x32 centred, its price p12 under it);
 *  - the reward data: OSRS dbtable 117 (cache 2686, dbrows 6392-16388: id, points, icon object, name, in-game description,
 *    can-be-disabled flag, [tab, order]) decoded to C:\RSPS\reference\osrs-cs2-slayer-rewards\dbtable-117.txt.
 *
 * Only rewards that do something in this game are listed (HOOFDLIJST open question (c), advice "alleen werkende"): the Unlock
 * entries whose effect exists (Broader Fletching - FeatherAction/ArrowAction, Ring Bling - PlayerExt crafting, Krystilia's three)
 * and the Extend entries of the Krystilia task families with an extended range (Krystilia.TASKS).
 *
 * Usage: `./gradlew :game:runSlayerRewardsInterfaceImportTool --args="[--apply] [--replace-from-journal=<tx>]"` with the servers
 * stopped.
 */
object SlayerRewardsInterfaceImportTool {
    const val INTERFACE_ID = 1185

    /** First new sprite id (cache max 8807, 2026-11-05). */
    const val SPRITE_BASE = 8808

    /** OSRS sprites imported here: combatboxesmed 0/1 (tabs, buttons), options_radio_buttons 4/5/6 (unlock status). */
    val OSRS_SPRITES = intArrayOf(812, 813, 1211, 1212, 1213)

    fun sprite(osrsId: Int): Int {
        val index = OSRS_SPRITES.indexOf(osrsId)
        require(index >= 0) { "OSRS sprite $osrsId is not part of the slayer rewards import" }
        return SPRITE_BASE + index
    }

    val TAB_OFF get() = sprite(812)
    val TAB_ON get() = sprite(813)
    val STATUS_LOCKED get() = sprite(1211)
    val STATUS_DISABLED get() = sprite(1212)
    val STATUS_UNLOCKED get() = sprite(1213)

    const val WIDTH = 488
    const val HEIGHT = 325
    const val ORANGE = 0xFF981F
    const val DARK_ORANGE = 0x7F4C0F

    // ---- component ids ----
    const val TAB_FIRST = 14 // 4 tabs x (graphic, text) = 14..21
    val TAB_NAMES = listOf("Unlock", "Extend", "Buy", "Tasks")
    const val POINTS = 22
    const val PANEL = 23
    const val UNLOCK_LAYER = 24
    const val UNLOCK_SCROLL = 25
    const val UNLOCK_SCROLLBAR = 26
    const val EXTEND_LAYER = 27
    const val EXTEND_SCROLL = 28
    const val EXTEND_SCROLLBAR = 29
    const val EXTEND_BAR = 30 // options button pieces 31..39, text 40
    const val EXTEND_BAR_TEXT = 40
    const val BUY_LAYER = 41
    const val BUY_SCROLL = 42
    const val BUY_SCROLLBAR = 43
    const val BUY_FIRST = 44 // per item: graphic, price text
    /** Six places are in the window of 2026; [BUY_MORE] more stand behind all its other parts, so no part changed its number. */
    const val BUY_OLD_SLOTS = 6
    const val BUY_MORE = 2
    const val BUY_SLOTS = BUY_OLD_SLOTS + BUY_MORE
    const val HEXCREST_POINTS = 400
    const val FOCUS_SIGHT_POINTS = 400

    /** The component of the picture of Buy [slot]; its price text is the next one. */
    fun buyComponent(slot: Int): Int = if (slot < BUY_OLD_SLOTS) BUY_FIRST + slot * 2 else TASKS_FIRST + TASKS_COUNT + (slot - BUY_OLD_SLOTS) * 2

    /** The Buy place [component] is the picture or the price of, or -1. */
    fun buySlot(component: Int): Int = (0 until BUY_SLOTS).firstOrNull { component - buyComponent(it) in 0..1 } ?: -1
    const val HERB_SACK_POINTS = 750
    const val ASH_SANCTIFIER_POINTS = 500
    const val TASKS_LAYER = 56
    const val TASKS_TEXT = 57
    const val CONFIRM = 58
    const val CONFIRM_TEXT = 60
    const val CONFIRM_BACK = 61 // layer: sprite 62, text 63
    const val CONFIRM_OK = 64 // layer: sprite 65, text 66
    const val CONFIRM_OPS_FIRST = 67 // overlays 67..71: Confirm, Unlock, Disable, Enable, Extend
    val CONFIRM_OPS = listOf("Confirm", "Unlock", "Disable", "Enable", "Extend")
    const val BOX_FIRST = 72
    const val BOX_STRIDE = 9 // bg, outline, inner outline, icon, status, name, description, "Unlock" overlay, "Disable" overlay

    /** Unlock/Extend box parts (offset from the box's first component). */
    const val PART_ICON = 3
    const val PART_STATUS = 4
    const val PART_UNLOCK_OP = 7
    const val PART_DISABLE_OP = 8

    // ---- reward data (OSRS dbtable 117) ----
    /** [icon] is a 667 item id (the OSRS icon object, or its import - see [ICON_IMPORTS]). */
    data class Reward(val id: Int, val name: String, val description: String, val points: Int, val icon: Int, val canDisable: Boolean)

    /**
     * OSRS icon objects with no 667 item of the same look: imported by OsrsItemImportTool batch 'slayer-reward-icons' (local ids
     * from 24641 in this order). 4141/4145/4148/4149/8138 are the same pre-2011 Slayer icon objects in both caches; the Slayer ring (8)
     * icon of Ring Bling is our Ring of slaying (8) 13281.
     */
    val ICON_IMPORTS = mapOf(4455 to 24641, 3851 to 24642, 3064 to 24643, 23493 to 24636, 6784 to 24644, 1648 to 24645, 11844 to 24646, 1667 to 24647, 11634 to 24648,
        // INTERFACES-OSRS-GROOTTE/42 (09-12): batch 'slayer-reward-icons-2', tx-20261209-014858.
        4761 to 25772, 3903 to 25773, 24708 to 25774,
        // OSRS-ONTBREKEND-2012/13 (20-12): batch 'slayer-reward-icons-3', tx-20261220-092001 (Bigger and Badder).
        26248 to 26160,
        // DONOR-2312-BAZEN-KLEIN (23-12): batch 'slayer-reward-icons-4' (Krack On, the cave kraken icon).
        3272 to 26267,
        // LIJST 24-12 point 7: batch 'fishing-2412' (tx of 25-12 00:11) carried the Reptile Got Ripped icon, OSRS object 3260.
        3260 to 26360,
        // AUDIT-SLAYER-AFMAKEN (25-12): batch 'slayer-reward-icons-5', the warped creature icon of Warped Reality.
        28582 to 26383)

    /**
     * INTERFACES-OSRS-GROOTTE/42 (09-12): the other pre-2011 Slayer icon objects are the same item in both caches (667 name checked with
     * ::itemops on 09-12: Gargoyle, Rock slug, Desert lizard, Mutated zygomite, Basilisk, Barrel, Dark beast, Suqah leather, Steel dragon,
     * Aberrant spectre, Cave horror, Skeletal wyvern); the OSRS Slayer helmet 11864 is our Slayer helmet 13263.
     */
    private val SAME_ICON = setOf(4141, 4145, 4148, 4149, 8138, 4147, 4136, 6695, 7420, 4139, 1841, 6637, 9081, 8142, 4144, 8900, 6811)

    fun icon(osrs: Int): Int =
        when (osrs) {
            11866 -> 13281
            11864 -> 13263
            in SAME_ICON -> osrs
            else -> ICON_IMPORTS[osrs] ?: error("icon $osrs not imported")
        }

    /** Unlock tab, OSRS order (dbtable column 6 [0, n]). */
    val UNLOCKS =
        listOf(
            Reward(0, "Gargoyle Smasher", "Automatically smash Gargoyles when they're on critical health, if you have the right tool.", 120, icon(4147), false),
            Reward(1, "Slug Salter", "Automatically salt Rockslugs when they're on critical health, if you have salt.", 10, icon(4136), false),
            Reward(2, "Reptile Freezer", "Automatically freeze Desert Lizards when they're on critical health, if you have ice water.", 10, icon(6695), false),
            Reward(3, "'Shroom Sprayer", "Automatically spray Mutated Zygomites when they're on critical health, if you have fungicide.", 110, icon(7420), false),
            Reward(7, "Broader Fletching", "Learn to fletch broad arrows (with level 52 Fletching), broad bolts (with level 55 Fletching) and amethyst broad bolts (with level 76 Fletching).", 300, icon(4455), false),
            Reward(5, "Malevolent Masquerade", "Learn to combine the protective Slayer headgear and Slayer gem into one universal helmet, with level 55 Crafting.", 400, icon(11864), false),
            Reward(6, "Ring Bling", "Learn to craft your own Slayer Rings, with level 75 Crafting.", 150, icon(11866), false),
            Reward(34, "Seeing Red", "Konar, Duradel and Nieve will be able to assign Red Dragons as your task.", 50, icon(4761), true),
            Reward(17, "Watch the Birdie", "Konar, Duradel, Nieve, Chaeldar and Krystilia will be able to assign Aviansies as your task.", 80, icon(3851), true),
            Reward(18, "Hot Stuff", "Duradel, Nieve and Chaeldar will be able to assign TzHaar as your task. You may also be offered a chance to slay TzTok-Jad or TzKal-Zuk.", 100, icon(3903), true),
            // LIJST 24-12 point 7: OSRS dbrow 6423 (bit 30, 75 points, can be disabled), column 6 [0, 10]: after Hot Stuff.
            Reward(30, "Reptile Got Ripped", "Konar, Duradel, Nieve and Chaeldar will be able to assign you Lizardmen.", 75, icon(3260), true),
            Reward(19, "Like a Boss", "Konar, Duradel, Nieve and Krystilia will be able to assign boss monsters as your task. They will choose which boss you must kill.", 200, icon(3064), true),
            // OSRS-ONTBREKEND-2012/13 (20-12): column 6 [0, 12], straight after Like a Boss.
            Reward(35, "Bigger and Badder", "Increase the risk against certain Slayer monsters with the chance of a superior version spawning whilst on a Slayer task.", 50, icon(26248), false),
            Reward(47, "Basilocked", "Konar, Duradel and Nieve will be able to assign Basilisks as your task.", 80, icon(4139), true),
            Reward(50, "Actual Vampyre Slayer", "Mortimer, Konar, Duradel, Nieve and Chaeldar will be able to assign Vampyres as your task.", 80, icon(24708), true),
            Reward(51, "Task Storage", "Gain the ability to store your task, allowing you to take it at a later point in time.", 500, icon(1841), false),
            Reward(52, "I Wildy More Slayer", "Krystilia will be able to assign Jellies, Dust Devils, Nechryaels and Abyssal Demons as your task.", 0, icon(23493), true),
            // AUDIT-SLAYER-AFMAKEN (25-12): OSRS dbrow 6447, column 6 [0, 20].
            Reward(54, "Warped Reality", "Konar, Duradel, Nieve and Chaeldar will be able to assign Warped Creatures as your task.", 60, icon(28582), true),
        )

    /** Extend tab, OSRS order (column 6 [1, n]); [assignment] = the Krystilia task it extends (SlayerAssignment name). */
    data class Extend(val reward: Reward, val assignment: String)

    val EXTENDS =
        listOf(
            Extend(Reward(4, "Need More Darkness", "Whenever you get a Dark Beast task, it will be a bigger task.", 100, icon(6637), true), "DARK_BEASTS"),
            Extend(Reward(8, "Ankou Very Much", "Whenever you get a Ankou task, it will be a bigger task.", 100, icon(6784), true), "ANKOU"),
            Extend(Reward(9, "Suq-a-nother One", "Whenever you get a Suqah task, it will be a bigger task.", 100, icon(9081), true), "SUQAHS"),
            Extend(Reward(10, "Fire & Darkness", "Whenever you get a Black Dragon task, it will be a bigger task.", 50, icon(1648), true), "BLACK_DRAGON"),
            Extend(Reward(11, "Pedal to the Metals", "Whenever you get a Metal Dragon task, it will be a bigger task.", 200, icon(8142), true), "METAL_DRAGONS"),
            Extend(Reward(12, "Spiritual Fervour", "Whenever you get a Spiritual Creature task, it will be a bigger task.", 100, icon(11844), true), "SPIRITUAL_CREATURE"),
            Extend(Reward(22, "Birds of a Feather", "Whenever you get an Aviansie task, it will be a bigger task.", 100, icon(3851), true), "AVIANSIE"),
            Extend(Reward(15, "Greater Challenge", "Whenever you get a Greater Demon task, it will be a bigger task.", 100, icon(8138), true), "GREATER_DEMON"),
            Extend(Reward(14, "It's Dark in Here", "Whenever you get a Black Demon task, it will be a bigger task.", 100, icon(1667), true), "BLACK_DEMON"),
            Extend(Reward(20, "Bleed Me Dry", "Whenever you get a Bloodveld task, it will be a bigger task.", 75, icon(4141), true), "BLOODVELD"),
            Extend(Reward(21, "Smell Ya Later", "Whenever you get a Aberrant Spectre task, it will be a bigger task.", 100, icon(4144), true), "ABERRANT_SPECTRE"),
            Extend(Reward(24, "Horrorific", "Whenever you get a Cave Horror task, it will be a bigger task.", 100, icon(8900), true), "CAVE_HORRORS"),
            Extend(Reward(25, "To Dust You Shall Return", "Whenever you get a Dust Devil task, it will be a bigger task.", 100, icon(4145), true), "DUST_DEVIL"),
            Extend(Reward(26, "Wyver-nother one", "Whenever you get a Skeletal Wyvern task, it will be a bigger task.", 100, icon(6811), true), "SKELETAL_WYVERNS"),
            Extend(Reward(27, "Get Smashed", "Whenever you get a Gargoyle task, it will be a bigger task.", 100, icon(4147), true), "GARGOYLE"),
            Extend(Reward(28, "Nechs Please", "Whenever you get a Nechryael task, it will be a bigger task.", 100, icon(4148), true), "NECHRYAEL"),
            Extend(Reward(13, "Augment My Abbies", "Whenever you get an Abyssal Demon task, it will be a bigger task.", 100, icon(4149), true), "ABYSSAL_DEMON"),
            // DONOR-2312-BAZEN-KLEIN (23-12): column 6 [1, 17], with the cave krakens of Kraken Cove.
            Extend(Reward(29, "Krack On", "Whenever you get a Cave Kraken task, it will be a bigger task.", 100, icon(3272), true), "CAVE_KRAKEN"),
            Extend(Reward(46, "Basilonger", "Whenever you get a Basilisk task, it will be a bigger task.", 100, icon(4139), true), "BASILISKS"),
            Extend(Reward(49, "More at Stake", "Whenever you get a Vampyre task, it will be a bigger task.", 100, icon(24708), true), "VAMPYRES"),
            Extend(Reward(53, "Revenenenenenants", "Whenever you get a Revenants task, it will be a bigger task.", 100, icon(11634), false), "REVENANT"),
        )

    /**
     * Buy tab (OSRS dbtable column / slayer_rewards_buy_init enum_840: Slayer ring (8) 75, broad bolts 35 and broad arrows 35 per 250,
     * herb sack 750, rune pouch 750, looting bag 10) with our items (Info texts: OSRS enum 843): Ring of slaying (8) is the 667 Slayer ring (8), Broad-tipped bolts
     * the broad bolts; the looting bag is out of the game (owner 2026-11-04). Menu as
     * slayer_rewards_buy_init: "Buy 1 / 5 / 10 / 50", "... set(s)" for a stack, only "Buy 1" for the rune pouch.
     */
    data class BuyItem(val item: Int, val name: String, val amount: Int, val points: Int, val singleOnly: Boolean, val info: String) {
        val ops: List<String>
            get() =
                when {
                    singleOnly -> listOf("Info", "Buy 1", "", "", "", "", "", "", "", "Examine")
                    amount == 1 -> listOf("Info", "Buy 1", "Buy 5", "Buy 10", "Buy 50", "", "", "", "", "Examine")
                    else -> listOf("Info", "Buy 1 set", "Buy 5 sets", "Buy 10 sets", "Buy 50 sets", "", "", "", "", "Examine")
                }
    }

    val BUY =
        listOf(
            BuyItem(13281, "Ring of slaying (8)", 1, 75, singleOnly = false, info = "A wieldable ring that can check your task progress. It has 8 charges for teleporting to useful Slayer sites."),
            BuyItem(13280, "Broad-tipped bolts", 250, 35, singleOnly = false, info = "Crossbow bolts that can pierce the hides of creatures such as Turoth and Kurasks. Levels 55 Slayer and 61 Ranged required, and a runite crossbow or better."),
            BuyItem(4160, "Broad arrow", 250, 35, singleOnly = false, info = "Arrows that can pierce the hides of creatures such as Turoth and Kurasks. Levels 55 Slayer and 50 Ranged required, and a magic bow or better."),
            BuyItem(23746, "Rune pouch", 1, 750, singleOnly = true, info = "The rune pouch has the ability to store up to 16,000 runes of 3 types."),
            // HANDIG-0101 (owner 2027-01-01): both at the Slayer masters. The Ash sanctifier is a diary reward in OSRS; its price is our proposal.
            BuyItem(25472, "Herb sack", 1, HERB_SACK_POINTS, singleOnly = true, info = "The herb sack holds up to 30 of each kind of grimy herb. Level 58 Herblore required."),
            BuyItem(25476, "Ash sanctifier", 1, ASH_SANCTIFIER_POINTS, singleOnly = true, info = "Scatters the demonic ashes your kills drop for you, for half the Prayer experience. Charge it with death runes."),
            // RuneScape Wiki "Hexcrest" and "Focus sight": 400 Slayer points each in 2011.
            BuyItem(15488, "Hexcrest", 1, HEXCREST_POINTS, singleOnly = true, info = "Put it on a slayer helmet together with a focus sight to make a full slayer helmet."),
            BuyItem(15490, "Focus sight", 1, FOCUS_SIGHT_POINTS, singleOnly = true, info = "Put it on a slayer helmet together with a hexcrest to make a full slayer helmet."),
        )

    /** The picture of Buy [slot] with the menu of [item] (none for an empty slot); [UsefulItemsCacheTool] writes just these. */
    fun buyPicture(
        slot: Int,
        item: BuyItem?,
    ): DeathsOfficeInterfaceImportTool.Comp {
        val column = SCROLL_WIDTH / 5
        return DeathsOfficeInterfaceImportTool.Comp(
            buyComponent(slot), 5, slot % 5 * column + (column - 36) / 2, slot / 5 * (32 + 35), 36, 32, BUY_SCROLL, hidden = true,
            outline = 1, shadow = 0x333333, ops = item?.ops ?: emptyList(), opBase = item?.let { "<col=ff9040>${it.name}</col>" } ?: "",
        )
    }

    /** The price under the picture of Buy [slot]; the server fills it in. */
    fun buyPrice(
        slot: Int,
        fonts: LootKeyInterfaceImportTool.Fonts,
    ): DeathsOfficeInterfaceImportTool.Comp {
        val column = SCROLL_WIDTH / 5
        val b = DeathsOfficeInterfaceImportTool.Builder(fonts)
        b.text(buyComponent(slot) + 1, slot % 5 * column, slot / 5 * (32 + 35) + 32, column, 15, BUY_SCROLL, fonts.p12, "", hidden = true)
        return b.list.single()
    }

    /** One placed box: its first component and its rectangle inside the scroll layer. */
    data class Box(val first: Int, val x: Int, val y: Int, val w: Int, val h: Int, val descHeight: Int)

    class Layout(val unlockBoxes: List<Box>, val unlockHeight: Int, val extendBoxes: List<Box>, val extendHeight: Int)

    const val SCROLL_WIDTH = 452
    const val CONTENT_HEIGHT = 257
    const val EXTEND_SCROLL_HEIGHT = CONTENT_HEIGHT - 22
    val UNLOCK_FIRST_BOX get() = BOX_FIRST
    val EXTEND_FIRST_BOX get() = BOX_FIRST + UNLOCKS.size * BOX_STRIDE
    val COMPONENT_COUNT get() = TASKS_FIRST + TASKS_COUNT + BUY_MORE * 2

    /** End of the Unlock/Extend boxes; the Tasks tab (OSRS slayer_rewards_tasks_draw, INTERFACES-OSRS-GROOTTE/26) follows. */
    val BOXES_END get() = BOX_FIRST + (UNLOCKS.size + EXTENDS.size) * BOX_STRIDE
    val TASKS_FIRST get() = BOXES_END
    const val BLOCK_ROWS = 7
    const val TASKS_COUNT = 31 + BLOCK_ROWS * 5

    /** Tasks tab parts (offset from [TASKS_FIRST]). */
    const val T_CURRENT_TEXT = 5
    const val T_STORED_TEXT = 10
    const val T_CANCEL = 11 // graphic, text, "Cancel" overlay
    const val T_BLOCK = 14 // graphic, text, "Block" overlay
    const val T_STORE = 17 // graphic, text, overlays Store / Unstore / Swap
    const val T_VIEW = 22 // 3 hidden placeholders (was "View List"; OSRS has none, INTERFACES-OSRS-GROOTTE/44)
    const val T_SCROLL = 29
    const val T_SCROLLBAR = 30
    const val T_ROW_FIRST = 31 // per row: "Slot n:", status, button graphic, button text, "Unblock" overlay
    const val BLOCK_ROW_HEIGHT = 25
    val STORE_OPS = listOf("Store", "Unstore", "Swap")
    const val TASKS_LOWER_Y = 126
    const val TASKS_SCROLL_HEIGHT = CONTENT_HEIGHT - TASKS_LOWER_Y - 4

    /** slayer_rewards_tasks_blocked_draw_all: 3 px + 7 rows of 25 (slots 1-6 for 50 QP each, slot 7 = Lumbridge elite diary). */
    const val BLOCK_LIST_HEIGHT = 3 + BLOCK_ROWS * BLOCK_ROW_HEIGHT

    /** slayer_rewards_unlock_draw's arithmetic for [rewards] starting at component [first]; [lines] = p11 paraheight. */
    fun place(rewards: List<Reward>, first: Int, lines: (String, Int) -> Int): Pair<List<Box>, Int> {
        val boxW = (SCROLL_WIDTH - 4) / 2
        val rightX = SCROLL_WIDTH - (boxW + 1)
        val descW = boxW - 10
        fun descText(r: Reward) = "${r.description} <col=ff0000>(${r.points} points)</col>"
        fun descH(r: Reward) = lines(descText(r), descW) * 10 + 2
        val boxes = ArrayList<Box>()
        var y = 0
        rewards.forEachIndexed { i, r ->
            val partner = if (i % 2 == 1) rewards[i - 1] else rewards.getOrNull(i + 1)
            val h = maxOf(descH(r), partner?.let { descH(it) } ?: 0)
            val boxH = h + 10 + 32
            val x = if (i % 2 == 1) rightX else 0
            boxes += Box(first + i * BOX_STRIDE, x, y, boxW, boxH, descH(r))
            if (i == rewards.size - 1) {
                y += boxH
            } else if ((i + 1) % 2 == 0) {
                y += boxH + 3
            }
        }
        return boxes to y
    }

    fun descriptionText(r: Reward) = "${r.description} <col=ff0000>(${r.points} points)</col>"

    // ---- font metrics (index 13: per font sprite id, byte 2 + char = advance) ----
    private val TAGS = Regex("<[^>]*>")

    class Metrics(private val advances: IntArray) {
        fun width(text: String) = TAGS.replace(text, "").sumOf { advances[it.code and 0xFF] }

        fun lines(text: String, width: Int): Int {
            var lines = 1
            var line = 0
            val space = width(" ")
            for (word in TAGS.replace(text, "").split(' ')) {
                val w = width(word)
                if (line > 0 && line + space + w > width) {
                    lines++
                    line = w
                } else {
                    line += (if (line > 0) space else 0) + w
                }
            }
            return lines
        }
    }

    fun metrics(library: CacheLibrary, fontId: Int): Metrics {
        val data = library.data(13, fontId, 0) ?: error("font metrics $fontId missing")
        return Metrics(IntArray(256) { data[2 + it].toInt() and 0xFF })
    }

    // ---- components ----
    fun components(fonts: LootKeyInterfaceImportTool.Fonts, p11: Metrics): Pair<List<DeathsOfficeInterfaceImportTool.Comp>, Layout> {
        val b = DeathsOfficeInterfaceImportTool.Builder(fonts)
        b.frame(WIDTH, HEIGHT, "Slayer Rewards")

        // Tabs (slayer_rewards_tab): 85x22 every 86 px from the left of the 468 px row at (10, 38).
        TAB_NAMES.forEachIndexed { i, name ->
            val x = 10 + 86 * i
            b.graphic(TAB_FIRST + 2 * i, x, 38, 85, 22, DeathsOfficeInterfaceImportTool.WINDOW, if (i == 0) TAB_ON else TAB_OFF, ops = listOf(name))
            b.text(TAB_FIRST + 2 * i + 1, x, 38, 85, 22, DeathsOfficeInterfaceImportTool.WINDOW, fonts.p11, name)
        }
        // "Reward points: N" in the rest of the row (width 468 - 4 * 86 = 124, right-aligned box, centred text).
        b.text(POINTS, 10 + 4 * 86, 38, 468 - 4 * 86, 22, DeathsOfficeInterfaceImportTool.WINDOW, fonts.p11, "Reward points: 0")

        b.layer(PANEL, 10, 60, 468, CONTENT_HEIGHT, DeathsOfficeInterfaceImportTool.WINDOW)

        val (unlockBoxes, unlockHeight) = place(UNLOCKS, BOX_FIRST, p11::lines)
        val (extendBoxes, extendHeight) = place(EXTENDS.map { it.reward }, BOX_FIRST + UNLOCKS.size * BOX_STRIDE, p11::lines)

        // Unlock: scroll layer + scrollbar.
        b.layer(UNLOCK_LAYER, 0, 0, 468, CONTENT_HEIGHT, PANEL)
        b.layer(UNLOCK_SCROLL, 0, 0, SCROLL_WIDTH, CONTENT_HEIGHT, UNLOCK_LAYER)
        b.scrollbarFor(UNLOCK_SCROLLBAR, SCROLL_WIDTH, 0, CONTENT_HEIGHT, UNLOCK_LAYER, INTERFACE_ID, UNLOCK_SCROLL)

        // Extend: scroll layer over the 20 px "Extend remaining ..." bar.
        b.layer(EXTEND_LAYER, 0, 0, 468, CONTENT_HEIGHT, PANEL, hidden = true)
        b.layer(EXTEND_SCROLL, 0, 0, SCROLL_WIDTH, EXTEND_SCROLL_HEIGHT, EXTEND_LAYER)
        b.scrollbarFor(EXTEND_SCROLLBAR, SCROLL_WIDTH, 0, EXTEND_SCROLL_HEIGHT, EXTEND_LAYER, INTERFACE_ID, EXTEND_SCROLL)
        // slayer_rewards_etcetera_draw sizes the button to its text + 20; the widest text this list can show is baked.
        val barW = p11.width("Extend remaining ${EXTENDS.size} tasks: 9,999 points") + 20
        b.layer(EXTEND_BAR, (468 - barW) / 2, CONTENT_HEIGHT - 20, barW, 20, EXTEND_LAYER, ops = listOf("Extend"))
        b.optionsButton(EXTEND_BAR + 1, barW, 20, EXTEND_BAR)
        b.text(EXTEND_BAR_TEXT, 0, 0, barW, 20, EXTEND_BAR, fonts.p11, "Nothing more to extend", colour = DARK_ORANGE)

        // Buy (slayer_rewards_buy_init): five columns of 452 / 5 = 90 px, rows of 32 + 35 px; item 36x32 centred, price under it.
        b.layer(BUY_LAYER, 0, 0, 468, CONTENT_HEIGHT, PANEL, hidden = true)
        b.layer(BUY_SCROLL, 0, 0, SCROLL_WIDTH, CONTENT_HEIGHT, BUY_LAYER)
        b.scrollbarFor(BUY_SCROLLBAR, SCROLL_WIDTH, 0, CONTENT_HEIGHT, BUY_LAYER, INTERFACE_ID, BUY_SCROLL)
        for (slot in 0 until BUY_SLOTS) {
            b.add(buyPicture(slot, BUY.getOrNull(slot)))
            b.add(buyPrice(slot, fonts))
        }

        // Tasks (OSRS slayer_rewards_tasks_draw): intro text, current assignment box, stored task box, Cancel/Block/Store,
        // "Blocked Tasks:" and the 7 block slots in a scroll list (tasks_content_lower at y 126).
        b.layer(TASKS_LAYER, 0, 0, 468, CONTENT_HEIGHT, PANEL, hidden = true)
        b.text(TASKS_TEXT, 0, 0, 468, 48, TASKS_LAYER, fonts.p11, "")
        val t = TASKS_FIRST
        fun box(first: Int, x: Int, y: Int, w: Int, h: Int) {
            b.layer(first, x, y, w, h, TASKS_LAYER)
            b.rect(first + 1, 0, 0, w, h, first, 0x0E0E0C)
            b.rect(first + 2, 1, 1, w - 2, h - 2, first, 0x474745)
            b.add(DeathsOfficeInterfaceImportTool.Comp(first + 3, 3, 1, 1, w - 2, h - 2, first, colour = 0xFFFFFF, filled = true, transparency = 240))
        }
        box(t, 0, 48, 220, 40)
        b.text(t + 4, 0, 0, 220, 20, t, fonts.b12, "Current Assignment:")
        b.text(t + T_CURRENT_TEXT, 0, 20, 220, 20, t, fonts.p12, "None", colour = 0xFFFFFF, alignY = 0, lineHeight = 14)
        box(t + 6, 221, 70, 245, 18)
        b.text(t + T_STORED_TEXT, 0, 0, 245, 18, t + 6, fonts.p11, "No stored task", colour = 0x9F9F9F)
        fun button(first: Int, x: Int, y: Int, w: Int, label: String, ops: List<String>) {
            b.graphic(first, x, y, w, 22, TASKS_LAYER, TAB_OFF)
            b.text(first + 1, x, y, w, 22, TASKS_LAYER, fonts.p11, label, colour = DARK_ORANGE)
            ops.forEachIndexed { i, op ->
                b.add(DeathsOfficeInterfaceImportTool.Comp(first + 2 + i, 3, x, y, w, 22, TASKS_LAYER, hidden = true, filled = true, transparency = 255, ops = listOf(op)))
            }
        }
        // OSRS slayer_rewards_tasks_currenttask: three 85x22 combatboxesmed buttons at x 218/301/384, y 47 ("Cancel task", "Block task",
        // "Store task"/"Unstore task"). OSRS has no "View List" button (INTERFACES-OSRS-GROOTTE/44): its components stay, hidden.
        button(t + T_CANCEL, 218, 47, 85, "Cancel task", listOf("Cancel"))
        button(t + T_BLOCK, 301, 47, 85, "Block task", listOf("Block"))
        button(t + T_STORE, 384, 47, 85, "Store task", STORE_OPS)
        for (i in 0 until 3) {
            b.add(DeathsOfficeInterfaceImportTool.Comp(t + T_VIEW + i, 3, 0, 0, 1, 1, TASKS_LAYER, hidden = true, filled = true, transparency = 255))
        }
        b.text(t + 25, 0, 95, 468, 25, TASKS_LAYER, fonts.b12, "Blocked Tasks:")
        val lowerH = CONTENT_HEIGHT - TASKS_LOWER_Y
        b.layer(t + 26, 0, TASKS_LOWER_Y, 468, lowerH, TASKS_LAYER)
        b.rect(t + 27, 0, 0, 468, lowerH, t + 26, 0x2E2B23)
        b.rect(t + 28, 1, 1, 466, lowerH - 2, t + 26, 0x726451)
        b.layer(t + T_SCROLL, 2, 2, 468 - 20, TASKS_SCROLL_HEIGHT, t + 26)
        b.scrollbarFor(t + T_SCROLLBAR, 468 - 2 - 16, 2, TASKS_SCROLL_HEIGHT, t + 26, INTERFACE_ID, t + T_SCROLL)
        val listW = 468 - 20
        for (row in 0 until BLOCK_ROWS) {
            val f = t + T_ROW_FIRST + row * 5
            val y = 3 + row * BLOCK_ROW_HEIGHT
            b.text(f, 10, y, 85, 20, t + T_SCROLL, fonts.p12, "Slot ${row + 1}:", alignX = 0)
            b.text(f + 1, (listW - (listW - 170)) / 2 + 8, y, listW - 170, 20, t + T_SCROLL, fonts.p12, "Empty")
            b.graphic(f + 2, listW - 10 - 85, y, 85, 22, t + T_SCROLL, TAB_OFF)
            b.text(f + 3, listW - 10 - 85, y, 85, 22, t + T_SCROLL, fonts.p11, "Unblock task", colour = DARK_ORANGE)
            b.add(DeathsOfficeInterfaceImportTool.Comp(f + 4, 3, listW - 10 - 85, y, 85, 22, t + T_SCROLL, hidden = true, filled = true, transparency = 255, ops = listOf("Unblock")))
        }

        // Confirm panel (426:3, centred 268x200, 15 px below the middle).
        b.layer(CONFIRM, (WIDTH - 268) / 2, (HEIGHT - 200) / 2 + 15, 268, 200, DeathsOfficeInterfaceImportTool.WINDOW, hidden = true)
        b.graphic(59, 1, 1, 266, 198, CONFIRM, DeathsOfficeInterfaceImportTool.sprite(297), tiling = true)
        b.text(CONFIRM_TEXT, 10, 10, 248, 155, CONFIRM, fonts.p12, "")
        b.layer(CONFIRM_BACK, 33, 165, 85, 22, CONFIRM, ops = listOf("Back"))
        b.graphic(62, 0, 0, 85, 22, CONFIRM_BACK, TAB_OFF)
        b.text(63, 0, 0, 85, 22, CONFIRM_BACK, fonts.p11, "Back")
        b.layer(CONFIRM_OK, 150, 165, 85, 22, CONFIRM)
        b.graphic(65, 0, 0, 85, 22, CONFIRM_OK, TAB_OFF)
        b.text(66, 0, 0, 85, 22, CONFIRM_OK, fonts.p11, "Confirm")
        CONFIRM_OPS.forEachIndexed { i, op ->
            b.add(DeathsOfficeInterfaceImportTool.Comp(CONFIRM_OPS_FIRST + i, 3, 0, 0, 85, 22, CONFIRM_OK, hidden = i != 0, filled = true,
                transparency = 255, ops = listOf(op)))
        }

        fun boxes(rewards: List<Reward>, placed: List<Box>, scroll: Int) {
            rewards.zip(placed).forEach { (r, box) ->
                val f = box.first
                val opBase = "<col=ff9040>${r.name}"
                b.add(DeathsOfficeInterfaceImportTool.Comp(f, 3, box.x, box.y, box.w, box.h, scroll, colour = 0xFFFFFF, filled = true, transparency = 245, opBase = opBase))
                b.rect(f + 1, box.x, box.y, box.w, box.h, scroll, 0x0E0E0C)
                b.rect(f + 2, box.x + 1, box.y + 1, box.w - 2, box.h - 2, scroll, 0x474745)
                b.add(DeathsOfficeInterfaceImportTool.Comp(f + PART_ICON, 5, box.x + 5, box.y + 5, 36, 32, scroll, outline = 1, shadow = 0x333333))
                b.graphic(f + PART_STATUS, box.x + 5 + 36, box.y + 14, 16, 16, scroll, STATUS_LOCKED, tiling = true)
                b.text(f + 5, box.x + 21 + 36, box.y + 6, box.w - (26 + 36), 32, scroll, fonts.p12, r.name)
                b.text(f + 6, box.x + 5, box.y + 5 + 32, box.w - 10, box.descHeight, scroll, fonts.p11, descriptionText(r), alignX = 0)
                b.add(DeathsOfficeInterfaceImportTool.Comp(f + PART_UNLOCK_OP, 3, box.x, box.y, box.w, box.h, scroll, filled = true, transparency = 255,
                    ops = listOf("Unlock"), opBase = opBase))
                b.add(DeathsOfficeInterfaceImportTool.Comp(f + PART_DISABLE_OP, 3, box.x, box.y, box.w, box.h, scroll, hidden = true, filled = true,
                    transparency = 255, ops = listOf("Disable"), opBase = opBase))
            }
        }
        boxes(UNLOCKS, unlockBoxes, UNLOCK_SCROLL)
        boxes(EXTENDS.map { it.reward }, extendBoxes, EXTEND_SCROLL)
        return b.done(COMPONENT_COUNT) to Layout(unlockBoxes, unlockHeight, extendBoxes, extendHeight)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val previous = args.firstOrNull { it.startsWith("--replace-from-journal=") }?.substringAfter('=')?.let(LootKeyInterfaceImportTool::journalIntendedSha1s) ?: emptyMap()
        val mutations = mutableListOf<CacheMutation>()
        val fonts: LootKeyInterfaceImportTool.Fonts
        val p11: Metrics
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            p11 = metrics(library, fonts.p11)
            require(library.index(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES).archive(INTERFACE_ID) == null || previous.isNotEmpty()) { "interface $INTERFACE_ID already exists" }
        } finally {
            library.close()
        }
        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
            OSRS_SPRITES.forEachIndexed { index, osrsId ->
                val bytes = source.file(DeathsOfficeInterfaceImportTool.INDEX_SPRITES, osrsId, 0) ?: error("OSRS sprite $osrsId missing")
                mutations += CacheMutation(DeathsOfficeInterfaceImportTool.INDEX_SPRITES, SPRITE_BASE + index, 0, bytes, "sprite osrs:$osrsId -> 667:${SPRITE_BASE + index}",
                    expectedCurrentSha1 = previous["idx${DeathsOfficeInterfaceImportTool.INDEX_SPRITES}_grp${SPRITE_BASE + index}_file0"])
            }
        }
        val (comps, layout) = components(fonts, p11)
        println("LAYOUT unlock height=${layout.unlockHeight} boxes=${layout.unlockBoxes} extend height=${layout.extendHeight}")
        comps.forEach { c ->
            mutations += CacheMutation(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES, INTERFACE_ID, c.id, DeathsOfficeInterfaceImportTool.encode(c),
                "interface $INTERFACE_ID:${c.id} type=${c.type}", expectedCurrentSha1 = previous["idx${DeathsOfficeInterfaceImportTool.INDEX_INTERFACES}_grp${INTERFACE_ID}_file${c.id}"])
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) return println("DRY RUN: pass --apply to write interface $INTERFACE_ID and sprites $SPRITE_BASE..${SPRITE_BASE + OSRS_SPRITES.size - 1}")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
