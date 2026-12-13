package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20261210-9/06: 5,000 Deadman Points per prayer scroll at Nigel (owner 13-12), all or nothing. */
class NigelWaresTests {
    private val f = DeadmanPlayerFixture()
    private val scrolls = PrayerScrolls.Upgrade.values()

    init {
        scrolls.forEach { f.define(it.scroll) }
        f.define(995, true)
    }

    private fun points(value: Int) { f.attr[StoreCatalogue.Currency.DEADMAN.attr] = value }
    private fun points() = NigelRewardStore.balance(f.player)

    @Test
    fun `each scroll costs exactly 5000 points`() {
        scrolls.forEach { scroll ->
            points(5_000)
            assertEquals(NigelWares.Result.OK, NigelWares.buyScroll(f.player, scroll))
            assertEquals(0, points())
            assertEquals(1L, f.count(scroll.scroll))
            assertEquals(NigelWares.Result.NOT_ENOUGH, NigelWares.buyScroll(f.player, scroll))
            assertEquals(1L, f.count(scroll.scroll))
        }
    }

    @Test
    fun `a refusal takes no points and gives no scroll`() {
        val scroll = scrolls.first()
        points(4_999)
        assertEquals(NigelWares.Result.NOT_ENOUGH, NigelWares.buyScroll(f.player, scroll))
        assertEquals(4_999, points())
        points(5_000)
        f.inventory.rawItems.indices.forEach { f.inventory[it] = Item(scrolls.last().scroll) }
        assertEquals(NigelWares.Result.NO_SPACE, NigelWares.buyScroll(f.player, scroll))
        f.inventory.rawItems.indices.forEach { f.inventory[it] = null }
        f.attr[scroll.key] = true
        assertEquals(NigelWares.Result.ALREADY_LEARNED, NigelWares.buyScroll(f.player, scroll))
        assertEquals(5_000, points())
        assertEquals(0L, f.count(scroll.scroll))
    }
}
