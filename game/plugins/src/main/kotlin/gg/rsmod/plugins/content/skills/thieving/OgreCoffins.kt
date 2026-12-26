package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.model.World
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.interpolate

/**
 * The ogre coffins of Jiggig and its dungeon. Night run 26-12: neither "Open" nor "Pick-lock" did anything, while every zogre and skogre
 * drops a coffin key. OSRS Wiki "Ogre Coffin" (26-12-2026): level 20 Thieving, 27 experience (0.5 on a failure, which drains 1-4 levels),
 * chance 0-127 by hand and 0-191 with a lockpick (of 256), or a key; the bones and the other loot roll on their own.
 * ADAPTED: no disease (this server has none) and the ogre guards do not throw a failed thief into the dungeon.
 */
object OgreCoffins {
    const val LEVEL = 20
    const val XP = 27.0
    const val FAIL_XP = 0.5
    const val OPEN_TICKS = 10

    /** Shut coffin -> the same coffin open (OSRS infobox: standalone and recessed). */
    val COFFINS = mapOf(6848 to 6890, 6883 to 6891, 6850 to 6892, 35079 to 6892, 36714 to 6892)

    fun picks(level: Int, lockpick: Boolean, roll: Int): Boolean = roll < interpolate(0, if (lockpick) 191 else 127, level)

    /** Weight of 128 per kind of bones; the other 35 are nothing. */
    val BONES = listOf(Items.ZOGRE_BONES to 64, Items.FAYRG_BONES to 14, Items.RAURG_BONES to 10, Items.OURG_BONES to 5)

    class Loot(val item: Int, val weight: Int, val amount: IntRange = 1..1)

    /** Weights of 12,800 (OSRS prints the herbs as 125 and 3 of 12,800, the rest per cent); the remainder is nothing. */
    val OTHER =
        listOf(
            Loot(Items.COINS_995, 1500, 6..20),
            Loot(Items.BRONZE_HATCHET, 300), Loot(Items.IRON_HATCHET, 300), Loot(Items.STEEL_HATCHET, 300),
            Loot(Items.BRONZE_PICKAXE, 300), Loot(Items.IRON_PICKAXE, 300), Loot(Items.STEEL_PICKAXE, 300),
            Loot(Items.BRONZE_DAGGER, 300), Loot(Items.IRON_DAGGER, 300), Loot(Items.STEEL_DAGGER, 300),
            Loot(Items.BRONZE_NAILS, 200, 1..11), Loot(Items.IRON_NAILS, 200, 1..11), Loot(Items.STEEL_NAILS, 200, 1..11),
            Loot(Items.BLACK_NAILS, 200, 1..11), Loot(Items.KNIFE, 300), Loot(Items.RUSTY_SWORD, 400), Loot(Items.DAMAGED_ARMOUR, 400),
            Loot(Items.LEATHER_BODY, 300), Loot(Items.TINDERBOX_590, 200), Loot(Items.BUTTONS, 200), Loot(Items.UNCUT_OPAL, 300),
            Loot(Items.UNCUT_JADE, 300), Loot(Items.CLUE_SCROLL_EASY, 100),
        ).map { Loot(it.item, it.weight * 128 / 100, it.amount) } + Loot(Items.GRIMY_LANTADYME, 125) + Loot(Items.GRIMY_DWARF_WEED, 3)

    fun roll(world: World): List<Item> {
        val found = ArrayList<Item>(2)
        var bones = world.random(127)
        BONES.firstOrNull { (_, weight) -> bones -= weight; bones < 0 }?.let { found += Item(it.first) }
        var other = world.random(12_799)
        OTHER.firstOrNull { other -= it.weight; other < 0 }?.let { found += Item(it.item, world.random(it.amount)) }
        return found
    }
}
