package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTable
import gg.rsmod.plugins.content.drops.DropTableBuilder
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
}
