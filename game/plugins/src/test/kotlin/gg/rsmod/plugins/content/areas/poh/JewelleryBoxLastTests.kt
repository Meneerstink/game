package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.tools.importer.JewelleryBoxLastTool
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20261220-6: the box's op3 names the last destination (OSRS 37540 'Grand Exchange'), via a multiloc over a private varp. */
class JewelleryBoxLastTests {
    private val names = mapOf(70001 to null, 70002 to "Duel Arena", 70003 to "Grand Exchange")
    private val children = listOf(70001, 70002, 70003, -1)

    @Test fun `the varp value is the child named after the last destination`() {
        assertEquals(2, JewelleryBoxRecent.valueFor("Grand Exchange", children) { names[it] })
        assertEquals(1, JewelleryBoxRecent.valueFor("Duel Arena", children) { names[it] })
    }

    @Test fun `no or an unknown last destination shows the box without op3`() {
        assertEquals(0, JewelleryBoxRecent.valueFor(null, children) { names[it] })
        assertEquals(0, JewelleryBoxRecent.valueFor("Nowhere", children) { names[it] })
    }

    @Test fun `the tool covers every box destination once and encodes a wide multiloc`() {
        val all = JewelleryBoxLastTool.DESTINATIONS
        assertEquals(all.distinct(), all)
        assertEquals(JewelleryBoxRecent.destinations().map { it.name }.sorted(), all.sorted())
        val bytes = JewelleryBoxLastTool.multiloc(4000, listOf(70001, 70002))
        assertEquals(listOf(242, 255, 255, 15, 160, 255, 255, 255, 255, 1), bytes.take(10).map { it.toInt() and 255 })
        assertEquals(10 + 8, bytes.size)
    }

    @Test fun `a changed destination list renames the children the box already has`() {
        val all = JewelleryBoxLastTool.DESTINATIONS
        val names = JewelleryBoxLastTool.childNames(all.size + 2)
        assertEquals(listOf(null) + all + listOf(null), names)
        assertEquals(listOf("Duel Arena", "Castle Wars", "Ferox Enclave"), names.subList(1, 4))
    }
}
