package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTable
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.global.GodWarsRare
import io.mockk.mockk
import java.security.SecureRandom
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT-NIEUWE-CONTENT-2612: the generals' uniques at the OSRS Wiki chance, and a main table that is exactly full. */
class GodWarsGeneralDropsTests {
    private fun main(builder: DropTableBuilder.() -> Unit): DropTable =
        DropTableBuilder(mockk<Player>(relaxed = true), SecureRandom()).apply(builder).build().first { it.name == "main" }

    private fun chances(table: DropTable): Map<Int, Double> {
        val out = HashMap<Int, Double>()
        var previous = 0
        table.entries.forEach { e ->
            val p = (e.index - previous) / table.totalSlots.toDouble()
            previous = e.index
            when (val drop = e.drop) {
                is DropEntry.ItemDrop -> out.merge(drop.item.id, p, Double::plus)
                is DropEntry.ItemRangeDrop -> out.merge(drop.item.id, p, Double::plus)
                is DropEntry.MultiDrop -> drop.items.forEach { out.merge(it.id, p, Double::plus) }
                else -> {}
            }
        }
        return out
    }

    @Test
    fun `every general's main table is exactly full`() {
        GodWarsGeneralDrops.TABLES.forEach { (npc, builder) ->
            val table = main(builder)
            assertEquals(GodWarsGeneralDrops.TOTAL, table.totalSlots, "npc $npc")
            assertEquals(GodWarsGeneralDrops.TOTAL, table.entries.last().index, "npc $npc")
        }
    }

    @Test
    fun `the uniques drop at the OSRS chance`() {
        fun check(builder: DropTableBuilder.() -> Unit, vararg expected: Pair<Int, Int>) {
            val chances = chances(main(builder))
            expected.forEach { (item, oneIn) -> assertTrue(abs((chances[item] ?: 0.0) - 1.0 / oneIn) < 1e-9, "item $item: ${chances[item]} instead of 1/$oneIn") }
        }
        check(
            GodWarsGeneralDrops.kril, Items.STEAM_BATTLESTAFF to 127, Items.ZAMORAKIAN_SPEAR to 127, Items.STAFF_OF_THE_DEAD to 508,
            Items.ZAMORAK_HILT to 508, Items.GODSWORD_SHARD_1 to 762,
        )
        check(GodWarsGeneralDrops.zilyana, Items.SARADOMIN_SWORD to 127, Items.ARMADYL_CROSSBOW to 508, Items.SARADOMIN_HILT to 508, Items.GODSWORD_SHARD_2 to 762)
        check(GodWarsGeneralDrops.graardor, Items.BANDOS_CHESTPLATE to 381, Items.BANDOS_TASSETS to 381, Items.BANDOS_BOOTS to 381, Items.BANDOS_HILT to 508)
        check(GodWarsGeneralDrops.kreearra, Items.ARMADYL_HELMET to 381, Items.ARMADYL_CHESTPLATE to 381, Items.ARMADYL_CHAINSKIRT to 381, Items.ARMADYL_HILT to 508)
    }

    /** Audit 30-12: the generals roll the gem table on its own too (sapphire 1/156.3 per kill), and the dungeon's variants are full. */
    @Test
    fun `the rare and the gem table are those of the God Wars Dungeon`() {
        fun perKill(table: DropTable, item: Int): Double {
            var previous = 0
            return table.entries.sumOf { e ->
                val p = (e.index - previous) / table.totalSlots.toDouble()
                previous = e.index
                when (val drop = e.drop) {
                    is DropEntry.ItemDrop -> if (drop.item.id == item) p else 0.0
                    is DropEntry.ItemRangeDrop -> if (drop.item.id == item) p else 0.0
                    is DropEntry.TableDrop -> p * perKill(drop.table, item)
                    else -> 0.0
                }
            }
        }
        GodWarsGeneralDrops.TABLES.values.map(::main).forEach { table ->
            fun near(oneIn: Double, item: Int) = assertEquals(oneIn, 1 / perKill(table, item), oneIn * 0.001)
            near(156.3, Items.UNCUT_SAPPHIRE)
            near(2500.9, Items.UNCUT_DIAMOND)
            near(406.4, Items.RUNE_SWORD)
            near(1667.3, Items.CHAOS_TALISMAN)
            assertEquals(0.0, perKill(table, Items.RUNE_BAR))
        }
        listOf(GodWarsRare.gems, GodWarsRare.table()).map(::main).forEach { assertEquals(it.totalSlots, it.entries.last().index) }
    }

    /** AUDIT-2612: the bodyguards' OSRS rows (owner 26-12: every drop follows OSRS). */
    @Test
    fun `the bodyguards drop the OSRS table`() {
        val rows = com.google.gson.Gson().fromJson(java.io.File("../../data/cfg/npcs/drop-tables.json").readText(), Array<gg.rsmod.plugins.content.npcs.bulk.BulkNpcDropTables.Row>::class.java).associateBy { it.id }

        fun slots(npc: Int, item: Int): Int = rows.getValue(npc).main.filter { it.item == item }.sumOf { it.slots }
        val guards = intArrayOf(6204, 6206, 6208, 6223, 6225, 6227, 6248, 6250, 6252, 6261, 6263, 6265)
        guards.forEach { npc ->
            assertEquals(100_000, rows.getValue(npc).main.sumOf { it.slots }, "npc $npc main table is full")
            assertEquals(66, slots(npc, Items.GODSWORD_SHARD_1), "npc $npc shard 1/1524")
        }
        intArrayOf(6204, 6206, 6208).forEach { assertEquals(19, slots(it, Items.ZAMORAKIAN_SPEAR), "npc $it spear 3/16129") }
        intArrayOf(6223, 6225, 6227).forEach { assertEquals(6299, slots(it, Items.CRUSHED_NEST), "npc $it crushed nest 8/127") }
        intArrayOf(6261, 6263, 6265).forEach { assertEquals(1, rows.getValue(it).tertiary.count { d -> d.slots == 16_667 }, "npc $it food 1/6") }
    }
}
