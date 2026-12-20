package gg.rsmod.plugins.content.npcs.definitions.other

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DROPS-OSRS-DIFF-REST2 (hc63, 17-12): Corporeal Beast loot = OSRS Wiki Corporeal Beast drop table. */
class CorporealBeastDropsOsrsTests {
    private val src = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/other/corporeal_beast.plugin.kts").readText()
    private val drops = src.substringAfter("val drops =").substringBefore("val coreDrops =")

    private fun block(name: String) = drops.substringAfter(name).substringBefore("\n        }")

    private fun slots(block: String) = Regex("""slots = (\d+)""").findAll(block).sumOf { it.groupValues[1].toInt() }

    @Test
    fun `main table is the Wiki 512 incl the gem drop table`() {
        val main = block("main {")
        assertTrue("total(512)" in main)
        assertEquals(512, slots(main))
        // DROPS-OSRS-DIFF-REST2/52 (18-12): the gem table slot rolls the gem table 10 times (Wiki Rolls 10, oldschooljs add(GemTable, 10, 12)).
        assertTrue("table(Gems.gemTable, slots = 12, rolls = 10)" in main)
        assertTrue("obj(Items.SOUL_RUNE, quantity = 250, slots = 32)" in main)
        assertTrue("obj(Items.MYSTIC_ROBE_BOTTOM, slots = 18)" in main)
        assertTrue("obj(Items.RANARR_SEED, quantity = 10, slots = 5)" in main)
    }

    @Test
    fun `sigils are a pre-roll at 1 in 1365, 1 in 1365 and 1 in 4095`() {
        val pre = block("table(\"pre_roll\") {")
        assertTrue("total(4095)" in pre)
        assertTrue("obj(Items.SPECTRAL_SIGIL, slots = 3)" in pre)
        assertTrue("obj(Items.ARCANE_SIGIL, slots = 3)" in pre)
        assertTrue("obj(Items.ELYSIAN_SIGIL, slots = 1)" in pre)
        assertEquals(4095, slots(pre) + 4088)
    }

    @Test
    fun `no non-OSRS loot and only the elite clue`() {
        listOf("BIG_BONES", "DIVINE_SIGIL", "REGEN_BRACELET", "CRYSTAL_KEY", "CLUE_SCROLL_HARD").forEach { assertFalse(it in drops, it) }
        val tert = block("table(\"tertiary\") {")
        assertTrue("total(200)" in tert && "obj(Items.CLUE_SCROLL_ELITE, slots = 1)" in tert)
    }

    @Test
    fun `jar of spirits is its own 1 in 1000 roll`() {
        val jar = block("table(\"jar\") {")
        assertTrue("total(1000)" in jar && "obj(Items.JAR_OF_SPIRITS, slots = 1)" in jar && "nothing(999)" in jar)
    }
}
