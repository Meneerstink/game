package gg.rsmod.plugins.content.objs

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.cooking.DairyChurn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT 25-12: Kharidian cactus and dairy churn, OSRS Wiki numbers. */
class DesertCactusChurnTests {
    @Test
    fun `the cactus chance runs from about 12 to about 99 percent`() {
        fun percent(level: Int) = (0 until 255).count { KharidianCactus.succeeds(level, it) } * 100 / 255
        assertTrue(percent(1) in 11..13, "${percent(1)}")
        assertTrue(percent(99) in 98..100, "${percent(99)}")
        assertEquals(listOf(Items.WATERSKIN_0, Items.WATERSKIN_1, Items.WATERSKIN_2, Items.WATERSKIN_3), KharidianCactus.SKINS.map { it.first })
        assertEquals(Items.WATERSKIN_4, KharidianCactus.SKINS.last().second)
    }

    @Test
    fun `the churn steps add up to the experience of going there in one go`() {
        fun xp(product: DairyChurn.Product, from: Int) = product.ways.first { it.from == from }.xp
        assertEquals(listOf(21, 38, 48), DairyChurn.Product.values().map { it.level })
        assertEquals(40.5, xp(DairyChurn.Product.CREAM, Items.BUCKET_OF_MILK) + xp(DairyChurn.Product.BUTTER, Items.POT_OF_CREAM))
        assertEquals(64.0, xp(DairyChurn.Product.BUTTER, Items.BUCKET_OF_MILK) + xp(DairyChurn.Product.CHEESE, Items.PAT_OF_BUTTER))
        assertEquals(46.0, xp(DairyChurn.Product.BUTTER, Items.POT_OF_CREAM) + xp(DairyChurn.Product.CHEESE, Items.PAT_OF_BUTTER))
        assertEquals(26, DairyChurn.Product.CHEESE.ways.first { it.from == Items.BUCKET_OF_MILK }.ticks)
    }
}
