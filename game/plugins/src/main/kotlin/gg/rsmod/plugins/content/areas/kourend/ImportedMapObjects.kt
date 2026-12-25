package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.skills.mining.RockType
import gg.rsmod.plugins.content.skills.woodcutting.TreeType

/**
 * OSRS-GEBIED-WERKING-2412 (owner 24-12: 'alle skills werken niet, je kunt niet eens een boom omhakken in de osrs geimporteerde
 * gebieden'): an imported OSRS map gives every loc a new id above the rev-667 ones, and the skills only know rev-667 ids. Listing them
 * by hand missed most of them, so an imported loc is recognised by its cache name instead and answers as the rev-667 loc that is the
 * same thing. kourend_skilling_objects.plugin.kts binds this only where nothing else answers the option.
 */
object ImportedMapObjects {
    /** The highest named rev-667 loc is 60941; everything above came in with an import. */
    const val FIRST = 60942

    /** What is left standing after the tree: the rev-667 stump of the same kind (objs.yml 'depleted'). */
    val TREES: Map<String, Pair<TreeType, Int>> =
        mapOf(
            "tree" to (TreeType.TREE to 1343),
            "evergreen tree" to (TreeType.TREE to 1342),
            "dead tree" to (TreeType.TREE to 1347),
            "oak tree" to (TreeType.OAK to 1356),
            "willow tree" to (TreeType.WILLOW to 5554),
            "maple tree" to (TreeType.MAPLE to 7400),
            "teak tree" to (TreeType.TEAK to 9037),
            "mahogany tree" to (TreeType.MAHOGANY to 9035),
            "yew tree" to (TreeType.YEW to 7402),
            "magic tree" to (TreeType.MAGIC to 7401),
            "mature juniper tree" to (TreeType.JUNIPER to 1343),
        )

    val ROCKS: Map<String, RockType> =
        mapOf(
            "clay rocks" to RockType.CLAY,
            "copper rocks" to RockType.COPPER,
            "tin rocks" to RockType.TIN,
            "iron rocks" to RockType.IRON,
            "silver rocks" to RockType.SILVER,
            "coal rocks" to RockType.COAL,
            "gold rocks" to RockType.GOLD,
            "mithril rocks" to RockType.MITHRIL,
            "lovakite rocks" to RockType.LOVAKITE,
            "adamantite rocks" to RockType.ADAMANTITE,
            "runite rocks" to RockType.RUNITE,
        )

    /** The empty OSRS rocks ROCKS1 / ROCKS2 (data/cfg/toa/ids.tsv loc 11390 / 11391): the first and the second shape of a rock. */
    const val EMPTY_ROCK_1 = 66311
    const val EMPTY_ROCK_2 = 66312

    /** OSRS has two shapes of every rock on consecutive ids (10943 / 11161 for copper); the second one empties into ROCKS2. */
    private val SECOND_SHAPES = setOf(68129, 68140, 68142, 68144, 68146, 68148, 68150, 68152, 69985, 69986, 63252, 63254, 63256, 63258)

    fun emptyRock(rock: Int): Int = if (rock in SECOND_SHAPES) EMPTY_ROCK_2 else EMPTY_ROCK_1

    /** The redwood pieces of the Woodcutting Guild (OSRS 29668 / 29670) and what is left of them (loc batch 'kourend-redwood'). */
    val REDWOODS: Map<Int, Int> = mapOf(70080 to 72999, 70081 to 73000)

    /** "Enter" on the carved redwood leads from the first floor around the tree to the second (true) and back. */
    val CARVED_REDWOODS: Map<Int, Boolean> = mapOf(70089 to true, 70090 to false)

    /** OSRS 28562: smelts lovakite bars and nothing else. */
    const val LOVAKITE_FURNACE = 69966

    /** [option] on a loc called [names] runs the handler of [twin]; items used on it do what they do on [twin]. */
    class Twin(val option: String, val twin: Int, vararg val names: String)

    val TWINS: List<Twin> =
        listOf(
            Twin("pick", Objs.POTATO_312, "potato"),
            Twin("pick", Objs.ONION_3366, "onion"),
            Twin("pick", Objs.CABBAGE_1161, "cabbage"),
            Twin("pick", Objs.FLAX_2646, "flax"),
            Twin("pick", Objs.WHEAT, "wheat"),
            Twin("smith", Objs.ANVIL_2783, "anvil"),
            Twin("smelt", Objs.FURNACE_11666, "furnace"),
            Twin("weave", Objs.LOOM, "loom"),
            Twin("operate", Objs.HOPPER_CONTROLS, "hopper controls"),
        )

    /** Items used on these do what they do on the rev-667 one; "Cook" on a range is kourend_skilling_objects.plugin.kts itself. */
    val ITEM_TWINS: Map<String, Int> =
        mapOf(
            "range" to Objs.RANGE,
            "oven" to Objs.RANGE,
            "clay oven" to Objs.RANGE,
            "stove" to Objs.RANGE,
            "sink" to Objs.SINK_873,
            "fountain" to Objs.FOUNTAIN_879,
            "well" to Objs.WELL_884,
            "water pump" to Objs.WATER_PUMP,
            "waterpump" to Objs.WATERPUMP,
            "water tap" to Objs.SINK_873,
        )

    /** "Search" on furniture: what the search says. OSRS answers its plain furniture with nothing found. */
    fun searchMessage(name: String): String? =
        when (name) {
            "bookshelf", "bookcase", "shelves", "shelf" -> "You don't find anything useful here."
            "crate", "crates", "stone crate" -> "You search the crate but find nothing."
            "box", "boxes" -> "You search the boxes but find nothing."
            "sack", "sacks" -> "You search the sacks but find nothing."
            "drawers", "cupboard", "wardrobe", "barrel", "basket", "wheelbarrow", "tent", "pots", "bed", "bunk bed", "workbench",
            "chicken coop", "camping equipment", "apple basket", "seed table", "closed chest", "open chest", "chest",
            -> "You search the $name but find nothing."
            else -> null
        }
}
