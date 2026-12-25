package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.global.Herbs
import io.mockk.mockk
import java.security.SecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DROPS-OSRS-DIFF-1612: the herb table of the Aberrant spectre (its only user). OSRS Wiki 'Aberrant spectre' (dropsline 2026-12-16):
 * grimy guam .. dwarf weed, quantity 1-3, NOT noted (the Wiki writes '(noted)' when a drop is noted). Ours dropped noted herbs.
 */
class AberrantSpectreHerbsOsrsTests {
    private val unnoted =
        setOf(
            Items.GRIMY_GUAM, Items.GRIMY_MARRENTILL, Items.GRIMY_TARROMIN, Items.GRIMY_HARRALANDER, Items.GRIMY_RANARR,
            Items.GRIMY_IRIT, Items.GRIMY_AVANTOE, Items.GRIMY_KWUARM, Items.GRIMY_CADANTINE, Items.GRIMY_LANTADYME,
            Items.GRIMY_DWARF_WEED,
        )

    @Test
    fun `the herb drop table gives 1 to 3 unnoted grimy herbs`() {
        val factory = DropTableFactory
        factory.prng = SecureRandom()
        val npcId = 910777
        factory.register(factory.build { main { total(1); table(Herbs.minorMultipleHerbTable, slots = 1) } }, npcId)
        val player: Player = mockk<Player>(relaxed = true).asDropPlayer()
        val seen = mutableSetOf<Int>()
        repeat(3000) {
            val drop = factory.getDrop(player, npcId)!!
            assertEquals(1, drop.size)
            val item = drop.single()
            assertTrue(item.id in unnoted, "item ${item.id} is not an unnoted grimy herb")
            assertTrue(item.amount in 1..3, "amount ${item.amount}")
            seen += item.amount
        }
        assertEquals(setOf(1, 2, 3), seen)
    }
}
