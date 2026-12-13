package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropTableBuilder

/** Loot shared by the opening handlers and the GE house. Unoccupied slots give nothing. */
object ContainerLoot {
    val nestEggs = mapOf(
        Items.BIRDS_NEST to Items.BIRDS_EGG,
        Items.BIRDS_NEST_5071 to Items.BIRDS_EGG_5078,
        Items.BIRDS_NEST_5072 to Items.BIRDS_EGG_5077,
    )

    class Roll(val slots: Int, vararg val items: Item)

    class Table(val slots: Int, val rolls: List<Roll>, val guaranteed: List<Item> = emptyList()) {
        init {
            require(rolls.sumOf { it.slots } <= slots)
        }

        fun build(builder: DropTableBuilder) = with(builder) {
            if (this@Table.guaranteed.isNotEmpty()) guaranteed {
                this@Table.guaranteed.forEach { obj(it.id, quantity = it.amount) }
            }
            main {
                total(this@Table.slots)
                for (roll in rolls) {
                    if (roll.items.size == 1) {
                        val item = roll.items.single()
                        obj(item.id, quantity = item.amount, slots = roll.slots)
                    } else {
                        objs(*roll.items.map { Item(it.id, it.amount) }.toTypedArray(), slots = roll.slots)
                    }
                }
            }
        }

        fun weightedItems(): Map<Int, Int> = buildMap {
            for (item in guaranteed) merge(item.id, item.amount * slots, Int::plus)
            for (roll in rolls) {
                for (item in roll.items) merge(item.id, item.amount * roll.slots, Int::plus)
            }
        }
    }

    val casket =
        Table(
            slots = 128,
            rolls = listOf(
                Roll(10, Item(Items.COINS_995, amount = 20)),
                Roll(10, Item(Items.COINS_995, amount = 40)),
                Roll(10, Item(Items.COINS_995, amount = 80)),
                Roll(10, Item(Items.COINS_995, amount = 160)),
                Roll(10, Item(Items.COINS_995, amount = 320)),
                Roll(10, Item(Items.COINS_995, amount = 640)),
                Roll(32, Item(Items.UNCUT_SAPPHIRE)),
                Roll(16, Item(Items.UNCUT_EMERALD)),
                Roll(8, Item(Items.UNCUT_RUBY)),
                Roll(2, Item(Items.UNCUT_DIAMOND)),
                Roll(8, Item(Items.COSMIC_TALISMAN)),
                Roll(1, Item(Items.LOOP_HALF_OF_A_KEY)),
                Roll(1, Item(Items.TOOTH_HALF_OF_A_KEY)),
            ),
        )

    val seedNest =
        Table(
            slots = 1024,
            guaranteed = listOf(Item(Items.BIRDS_NEST_5075)),
            rolls = listOf(
                Roll(218, Item(Items.ACORN)),
                Roll(174, Item(Items.APPLE_TREE_SEED)),
                Roll(147, Item(Items.WILLOW_SEED)),
                Roll(114, Item(Items.BANANA_TREE_SEED)),
                Roll(87, Item(Items.ORANGE_TREE_SEED)),
                Roll(69, Item(Items.CURRY_TREE_SEED)),
                Roll(57, Item(Items.MAPLE_SEED)),
                Roll(42, Item(Items.PINEAPPLE_SEED)),
                Roll(34, Item(Items.PAPAYA_TREE_SEED)),
                Roll(27, Item(Items.YEW_SEED)),
                Roll(22, Item(Items.PALM_TREE_SEED)),
                Roll(17, Item(Items.CALQUAT_TREE_SEED)),
                Roll(11, Item(Items.SPIRIT_SEED)),
                Roll(5, Item(Items.MAGIC_SEED)),
            ),
        )

    val ringNest =
        Table(
            slots = 100,
            guaranteed = listOf(Item(Items.BIRDS_NEST_5075)),
            rolls = listOf(
                Roll(40, Item(Items.SAPPHIRE_RING)),
                Roll(35, Item(Items.GOLD_RING)),
                Roll(15, Item(Items.EMERALD_RING)),
                Roll(9, Item(Items.RUBY_RING)),
                Roll(1, Item(Items.DIAMOND_RING)),
            ),
        )

    fun crystalChest(male: Boolean) =
        Table(
            slots = 128,
            guaranteed = listOf(Item(Items.UNCUT_DRAGONSTONE)),
            rolls = listOf(
                Roll(
                    34,
                    Item(id = Items.SPINACH_ROLL),
                    Item(id = Items.COINS_995, amount = 2000),
                ),
                Roll(
                    12,
                    Item(id = Items.AIR_RUNE, amount = 50),
                    Item(id = Items.WATER_RUNE, amount = 50),
                    Item(id = Items.EARTH_RUNE, amount = 50),
                    Item(id = Items.FIRE_RUNE, amount = 50),
                    Item(id = Items.BODY_RUNE, amount = 50),
                    Item(id = Items.MIND_RUNE, amount = 50),
                    Item(id = Items.CHAOS_RUNE, amount = 10),
                    Item(id = Items.DEATH_RUNE, amount = 10),
                    Item(id = Items.COSMIC_RUNE, amount = 10),
                    Item(id = Items.NATURE_RUNE, amount = 10),
                    Item(id = Items.LAW_RUNE, amount = 10),
                ),
                Roll(
                    12,
                    Item(id = Items.RUBY, amount = 2),
                    Item(id = Items.DIAMOND, amount = 2),
                ),
                Roll(12, Item(id = Items.RUNE_BAR, amount = 3)),
                Roll(5, Item(Items.TOOTH_HALF_OF_A_KEY), Item(Items.COINS_995, 750)),
                Roll(5, Item(Items.LOOP_HALF_OF_A_KEY), Item(Items.COINS_995, 750)),
                Roll(10, Item(id = Items.IRON_ORE_NOTED, amount = 150)),
                Roll(10, Item(id = Items.COAL_NOTED, amount = 100)),
                Roll(
                    8,
                    Item(id = Items.RAW_SWORDFISH, amount = 5),
                    Item(id = Items.COINS_995, amount = 1000),
                ),
                Roll(2, Item(id = Items.ADAMANT_SQ_SHIELD)),
                Roll(1, Item(if (male) Items.RUNE_PLATELEGS else Items.RUNE_PLATESKIRT)),
            ),
        )
}
