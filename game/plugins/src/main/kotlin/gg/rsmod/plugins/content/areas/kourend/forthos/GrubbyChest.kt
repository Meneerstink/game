package gg.rsmod.plugins.content.areas.kourend.forthos

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems

/** The Grubby Chest in the south-west of the Forthos Dungeon: OSRS Wiki 23-12-2026. */
object GrubbyChest {
    /** The entry in the Drop Viewer and the Collection log. */
    const val KEY = "grubby_chest"
    const val CLOSED = 72405
    const val OPEN = 72406
    val TILE = Tile(1795, 9925, 0)
    const val SPACES = 11

    val OPENED = AttributeKey<Int>(persistenceKey = "grubby_chest_opened")

    /** Red dragons drop the key 1/50 and baby red dragons 1/80, only in this dungeon. */
    const val DRAGON_KEY = 50
    const val BABY_KEY = 80

    class Line(val weight: Int, vararg val items: Item)

    /** Rolled twice. */
    val FOOD =
        listOf(
            Line(7, Item(Items.SHARK, 4)),
            Line(12, Item(Items.EGG_POTATO, 4)),
            Line(1, Item(6689, 3), Item(3028, 1)), // Saradomin brew (2) with a super restore (2)
        )

    val POTIONS =
        listOf(
            Line(8, Item(147), Item(159), Item(165)), // super attack, strength and defence (2)
            Line(8, Item(171), Item(165)), // ranging potion and super defence (2)
            Line(1, Item(3026, 2)), // super restore (3)
            Line(3, Item(139, 2)), // prayer potion (3)
        )

    val MAIN =
        listOf(
            Line(10, Item(Items.LAW_RUNE, 200)),
            Line(10, Item(Items.DEATH_RUNE, 200)),
            Line(10, Item(Items.ASTRAL_RUNE, 200)),
            Line(2, Item(Items.DRAGON_DART_TIP, 50)),
            Line(2, Item(Items.DRAGON_ARROWTIPS, 100)),
            Line(10, Item(Items.BLOOD_RUNE, 200)),
            Line(6, Item(Items.CRYSTAL_KEY)),
            Line(6, Item(Items.DRAGON_BONES_NOTED, 10)),
            Line(6, Item(Items.RED_DRAGONHIDE_NOTED, 10)),
            Line(8, Item(Items.GRIMY_TOADFLAX_NOTED, 10)),
            Line(8, Item(Items.GRIMY_RANARR_NOTED, 10)),
            Line(7, Item(Items.GRIMY_SNAPDRAGON_NOTED, 10)),
            Line(7, Item(Items.GRIMY_TORSTOL_NOTED, 5)),
            Line(8, Item(Items.COINS_995, 10_000)),
        )

    /** One in this many for each of the two sacs. */
    const val EGG_SAC = 25

    private fun pick(table: List<Line>, random: (Int) -> Int): Line {
        var at = random(table.sumOf { it.weight })
        return table.first {
            at -= it.weight
            at < 0
        }
    }

    /** Everything one key gives; [random] answers 0 until its bound. */
    fun roll(random: (Int) -> Int): List<Item> {
        val loot = ArrayList<Item>()
        repeat(2) { loot += pick(FOOD, random).items }
        loot += pick(POTIONS, random).items
        loot += pick(MAIN, random).items
        if (random(EGG_SAC) == 0) loot += Item(KourendItems.ORANGE_EGG_SAC)
        if (random(EGG_SAC) == 0) loot += Item(KourendItems.BLUE_EGG_SAC)
        return loot.map { Item(it) }
    }
}
