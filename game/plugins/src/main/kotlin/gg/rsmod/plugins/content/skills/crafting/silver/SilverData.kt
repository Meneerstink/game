package gg.rsmod.plugins.content.skills.crafting.silver

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.crafting.MouldItems

enum class SilverData(
    val resultItem: Item,
    val extraItems: List<Int>? = null,
    val mould: MouldItems,
    val levelRequired: Int,
    val experience: Double,
    val componentArray: IntArray,
) {
    HOLY_SYMBOL(
        resultItem = Item(Items.UNSTRUNG_SYMBOL),
        mould = MouldItems.HOLY,
        levelRequired = 16,
        experience = 50.0,
        componentArray = intArrayOf(15, 16, 17, 18, 19, 20, 21),
    ),
    UNHOLY_SYMBOL(
        resultItem = Item(Items.UNSTRUNG_EMBLEM),
        mould = MouldItems.UNHOLY,
        levelRequired = 17,
        experience = 50.0,
        componentArray = intArrayOf(22, 23, 24, 25, 26, 27, 28),
    ),
    SILVER_SICKLE(
        resultItem = Item(Items.SILVER_SICKLE),
        mould = MouldItems.SICKLE,
        levelRequired = 18,
        experience = 50.0,
        componentArray = intArrayOf(29, 30, 31, 32, 33, 34, 35),
    ),
    CONDUCTOR_ROD(
        resultItem = Item(Items.CONDUCTOR),
        mould = MouldItems.LIGHTNING_ROD,
        levelRequired = 20,
        experience = 50.0,
        componentArray = intArrayOf(36, 37, 38, 39, 40, 41, 42),
    ),
    SILVER_BOLTS(
        resultItem = Item(Items.SILVER_BOLTS_UNF, amount = 10),
        mould = MouldItems.BOLT,
        levelRequired = 21,
        experience = 50.0,
        componentArray = intArrayOf(65, 66, 67, 68, 69, 70, 71),
    ),
    TIARA(
        resultItem = Item(Items.TIARA),
        mould = MouldItems.TIARA,
        levelRequired = 23,
        experience = 52.5,
        componentArray = intArrayOf(43, 44, 45, 46, 47, 48, 49),
    ),
    SILVTHRILL_ROD(
        resultItem = Item(Items.SILVTHRILL_ROD_7637),
        extraItems = listOf(Items.MITHRIL_BAR, Items.SAPPHIRE),
        mould = MouldItems.SILVTHRIL_ROD,
        levelRequired = 25,
        experience = 55.0,
        componentArray = intArrayOf(50, 53, 52, 54, 55, 56, 57),
    ),
    SILVTHRILL_CHAIN(
        resultItem = Item(Items.SILVTHRIL_CHAIN),
        extraItems = listOf(Items.MITHRIL_BAR),
        mould = MouldItems.SILVTHRIL_CHAIN,
        levelRequired = 47,
        experience = 100.0,
        componentArray = intArrayOf(72, 76, 73, 75, 77, 82, 83),
    ),
    DEMONIC_SIGIL(
        resultItem = Item(Items.DEMONIC_SIGIL),
        mould = MouldItems.DEMONIC_SIGIL,
        levelRequired = 30,
        experience = 50.0,
        componentArray = intArrayOf(58, 59, 60, 61, 62, 63, 64),
    ),
    // ZILVER-EDELSTEEN-SIERADEN 18-12: OSRS silver gem jewellery (Zenyte-NR CraftingDefinitions.java:277-288 JewelleryData: level, xp,
    // silver bar + gem + the gold-jewellery mould). Not in the 667 silver window 438 (no component), made through SilverGemJewellery's menu.
    OPAL_RING_SILVER(
        resultItem = Item(Items.OPAL_RING),
        extraItems = listOf(Items.OPAL),
        mould = MouldItems.RING,
        levelRequired = 1,
        experience = 10.0,
        componentArray = intArrayOf(),
    ),
    OPAL_NECKLACE_SILVER(
        resultItem = Item(Items.OPAL_NECKLACE),
        extraItems = listOf(Items.OPAL),
        mould = MouldItems.NECKLACE,
        levelRequired = 16,
        experience = 35.0,
        componentArray = intArrayOf(),
    ),
    OPAL_BRACELET_SILVER(
        resultItem = Item(Items.OPAL_BRACELET),
        extraItems = listOf(Items.OPAL),
        mould = MouldItems.BRACELET,
        levelRequired = 22,
        experience = 45.0,
        componentArray = intArrayOf(),
    ),
    OPAL_AMULET_SILVER(
        resultItem = Item(Items.UNSTRUNG_OPAL_AMULET),
        extraItems = listOf(Items.OPAL),
        mould = MouldItems.AMULET,
        levelRequired = 27,
        experience = 55.0,
        componentArray = intArrayOf(),
    ),
    JADE_RING_SILVER(
        resultItem = Item(Items.JADE_RING),
        extraItems = listOf(Items.JADE),
        mould = MouldItems.RING,
        levelRequired = 13,
        experience = 32.0,
        componentArray = intArrayOf(),
    ),
    JADE_NECKLACE_SILVER(
        resultItem = Item(Items.JADE_NECKLACE),
        extraItems = listOf(Items.JADE),
        mould = MouldItems.NECKLACE,
        levelRequired = 25,
        experience = 54.0,
        componentArray = intArrayOf(),
    ),
    JADE_BRACELET_SILVER(
        resultItem = Item(Items.JADE_BRACELET),
        extraItems = listOf(Items.JADE),
        mould = MouldItems.BRACELET,
        levelRequired = 29,
        experience = 60.0,
        componentArray = intArrayOf(),
    ),
    JADE_AMULET_SILVER(
        resultItem = Item(Items.UNSTRUNG_JADE_AMULET),
        extraItems = listOf(Items.JADE),
        mould = MouldItems.AMULET,
        levelRequired = 34,
        experience = 70.0,
        componentArray = intArrayOf(),
    ),
    TOPAZ_RING_SILVER(
        resultItem = Item(Items.TOPAZ_RING),
        extraItems = listOf(Items.RED_TOPAZ),
        mould = MouldItems.RING,
        levelRequired = 16,
        experience = 35.0,
        componentArray = intArrayOf(),
    ),
    TOPAZ_NECKLACE_SILVER(
        resultItem = Item(Items.TOPAZ_NECKLACE),
        extraItems = listOf(Items.RED_TOPAZ),
        mould = MouldItems.NECKLACE,
        levelRequired = 32,
        experience = 70.0,
        componentArray = intArrayOf(),
    ),
    TOPAZ_BRACELET_SILVER(
        resultItem = Item(Items.TOPAZ_BRACELET),
        extraItems = listOf(Items.RED_TOPAZ),
        mould = MouldItems.BRACELET,
        levelRequired = 38,
        experience = 75.0,
        componentArray = intArrayOf(),
    ),
    TOPAZ_AMULET_SILVER(
        resultItem = Item(Items.UNSTRUNG_TOPAZ_AMULET),
        extraItems = listOf(Items.RED_TOPAZ),
        mould = MouldItems.AMULET,
        levelRequired = 45,
        experience = 80.0,
        componentArray = intArrayOf(),
    ),
    ;

    companion object {
        val values = enumValues<SilverData>()

        /** The rows of the 667 silver window 438 (the OSRS gem jewellery has no component there). */
        val windowRows = values.filter { it.componentArray.isNotEmpty() }

        /** OSRS opal/jade/topaz silver jewellery, made through [SilverGemJewellery]. */
        val gemRows = values.filter { it.componentArray.isEmpty() }

        fun getDataByComponent(component: Int): SilverData? {
            for (data in windowRows) {
                if (data.componentArray.contains(component)) {
                    return data
                }
            }
            return null
        }
    }
}
