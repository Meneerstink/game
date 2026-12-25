package gg.rsmod.plugins.content.activity.evil_tree

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.woodcutting.TreeType

/**
 * Evil Tree (rev 667 distraction): all numbers, ids and places come from the donor Void-634 (BSD-3,
 * `data/activity/evil_tree/evil_tree.*.toml`). The locs, npcs, animations and varbits are native to our 667 cache; the 25 places
 * were checked on our own map (the 3x3 tree and the ring around it are free on all of them).
 */
enum class EvilTreeType(
    val label: String,
    /** Woodcutting and Firemaking level. */
    val level: Int,
    val farming: Int,
    /** Farming xp for growing one whole stage; divided over [seedHealth] nurtures. */
    val nurtureXp: Double,
    val burnXp: Double,
    val rootXp: Double,
    val treeXp: Double,
    val buffMinutes: Int,
    val health: Int,
    val seedHealth: Int,
    /** The loc ids: full, half, weak, dying, stump (a multiloc on [EvilTree.REWARD_VARBIT]: blank or with "Take-rewards"). */
    val full: Int,
    val half: Int,
    val weak: Int,
    val dying: Int,
    val stump: Int,
    val rewardStump: Int,
    val coins: Int,
    /** Unnoted log to the amount for a full 200 kindling; one of them is picked. */
    val logs: List<Pair<Int, Int>>,
    /** The normal tree whose chop chance this one uses. */
    val chance: TreeType,
) {
    NORMAL("Evil tree", 1, 1, 20.0, 200.0, 3.0, 15.1, 6, 150, 2, 11434, 11435, 11436, 11925, 14846, 14839, 370, listOf(Items.LOGS to 24), TreeType.TREE),
    OAK("Evil oak tree", 15, 7, 45.0, 300.0, 6.4, 32.4, 10, 300, 4, 11437, 11438, 11439, 11926, 14847, 14840, 652, listOf(Items.OAK_LOGS to 48), TreeType.OAK),
    WILLOW("Evil willow tree", 30, 15, 66.0, 450.0, 9.1, 45.7, 14, 450, 6, 11440, 11441, 11442, 11927, 14848, 14841, 2254, listOf(Items.WILLOW_LOGS to 452), TreeType.WILLOW),
    MAPLE("Evil maple tree", 45, 22, 121.5, 675.0, 11.1, 55.8, 18, 600, 8, 11443, 11444, 11915, 11928, 14849, 14842, 2560, listOf(Items.MAPLE_LOGS to 262), TreeType.MAPLE),
    YEW("Evil yew tree", 60, 30, 172.5, 1012.5, 12.8, 64.4, 22, 750, 10, 11916, 11917, 11918, 11929, 14883, 14843, 4668, listOf(Items.YEW_LOGS to 34), TreeType.YEW),
    MAGIC("Evil magic tree", 75, 37, 311.0, 1517.5, 14.1, 70.9, 26, 750, 12, 11919, 11920, 11921, 12711, 14884, 14844, 9474, listOf(Items.MAGIC_LOGS to 20), TreeType.MAGIC),
    ELDER("Evil elder tree", 85, 42, 687.5, 2000.5, 15.5, 77.8, 30, 900, 14, 11922, 11923, 11924, 12712, 14885, 14845, 17388,
        listOf(Items.MAGIC_LOGS to 36, Items.YEW_LOGS to 118, Items.TEAK_LOGS to 750), TreeType.MAGIC),
    ;

    /** The loc for [health] left. */
    fun locFor(health: Int): Int =
        when {
            health * 3 > this.health * 2 -> full
            health * 3 > this.health -> half
            else -> weak
        }
}

/** The hint a spirit tree gives, and the south-west tiles of the 3x3 tree that fit it. */
enum class EvilTreePlace(val hint: String, vararg val tiles: Tile) {
    YEW("close to a collection of yew trees", Tile(2754, 3424), Tile(3174, 3211)),
    DUNGEON("close to a dungeon entrance and within a tropical jungle", Tile(2760, 2697), Tile(2737, 3157)),
    WILLOW("close to a large collection of willow trees", Tile(2707, 3506), Tile(3096, 3227)),
    MINE("close to a mine on the outskirts of a city", Tile(2723, 3330), Tile(2917, 3366)),
    RUNECRAFTING("close to a Runecrafting altar", Tile(3050, 3456), Tile(2830, 3013)),
    LEGENDS("close to the home of 'Legends'", Tile(2720, 3407), Tile(2723, 3330)),
    YANILLE("close to the town you call Yanille", Tile(2602, 3117), Tile(2520, 3102)),
    SEERS("close to the village you call 'Seers'", Tile(2664, 3486), Tile(2707, 3506)),
    DRAYNOR("close to the village you humans call 'Draynor'", Tile(3092, 3312), Tile(3096, 3227)),
    LUMBRIDGE("due west of the town you call Lumbridge", Tile(3096, 3227), Tile(3174, 3211)),
    OGRE("in a location with rare trees and ogres nearby", Tile(2375, 3054), Tile(2467, 2841)),
    ELVES("in the lands inhabited by elves", Tile(2212, 3174), Tile(2290, 3122)),
    VARROCK("just outside of the city you call Varrock", Tile(3320, 3457), Tile(3220, 3511)),
    RELLEKKA("north as the crow flies from Seers' Village", Tile(2702, 3640), Tile(2707, 3506)),
    ARDOUGNE("north as the crow flies from the market of Ardougne", Tile(2664, 3486), Tile(2653, 3415)),
    KARAMJA("on the island known as Karamja", Tile(2913, 2897), Tile(2830, 3013)),
    ISLAND("on the southern coast of a tropical island", Tile(2760, 2697), Tile(2913, 2897)),
    GNOME("to the south of a tree gnome settlement", Tile(2452, 3346), Tile(2520, 3102)),
}

/** A root on one side of the tree: offset from the south-west tile, the choppable loc and the one that bursts out of the ground. */
enum class EvilRoot(val dx: Int, val dz: Int, val loc: Int, val burst: Int, val rot: Int) {
    WEST(-1, 1, 11426, 11427, 0),
    SOUTH(1, -1, 11428, 11429, 3),
    EAST(3, 1, 11430, 11431, 2),
    NORTH(1, 3, 11432, 11433, 1),
}

/** The fires against the trunk: multilocs, each drawn by its own varbit, one per side and corner. */
enum class EvilFire(val side: Direction, val dx: Int, val dz: Int, val loc: Int, val type: Int, val rot: Int, val varbit: Int) {
    WEST(Direction.WEST, -1, 1, 14887, 4, 2, 1624),
    NORTH(Direction.NORTH, 1, 3, 15253, 4, 3, 1625),
    EAST(Direction.EAST, 3, 1, 14888, 4, 0, 1626),
    SOUTH(Direction.SOUTH, 1, -1, 15254, 4, 1, 1627),
    NORTH_WEST(Direction.NORTH_WEST, 0, 2, 14889, 7, 0, 1771),
    SOUTH_EAST(Direction.SOUTH_EAST, 2, 0, 15255, 7, 2, 1772),
    NORTH_EAST(Direction.NORTH_EAST, 2, 2, 14890, 7, 1, 1773),
    SOUTH_WEST(Direction.SOUTH_WEST, 0, 0, 15491, 7, 3, 1774),
}

/** The next tree sprouts. */
val EvilTreeSpawnTimer = TimerKey()

/** The heartbeat of the standing tree, every [EvilTree.TICK] ticks. */
val EvilTreeTimer = TimerKey()

/** "Evil tree magic", the reward: full inventory = logs go to the bank, and birds' nests fall twice as often. */
val EvilTreeMagicTimer = TimerKey(persistenceKey = "evil_tree_magic", tickOffline = false, resetOnDeath = false)
