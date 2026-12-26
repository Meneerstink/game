package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.interf.InterfaceSet
import gg.rsmod.game.model.interf.listener.InterfaceListener
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.tools.importer.SigilStoreWindowTool
import gg.rsmod.plugins.api.ext.GameframeRebuild
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.quests.foundation.StorylineLamps
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** SIGILS-WINKEL: 5,000 Deadman Points, one per player and sigil (owner 13-12), all-or-nothing, only with Nigel in reach. */
class SigilStoreTests {
    private val f = DeadmanPlayerFixture()
    private val windows = InterfaceSet(object : InterfaceListener {
        override fun onInterfaceOpen(interfaceId: Int) {}
        override fun onInterfaceClose(interfaceId: Int) {
            if (interfaceId == SigilStoreUi.MAIN) SigilStoreUi.close(f.player)
        }
    })
    private var position = Tile(3200, 3200)
    private val nigel = mockk<Npc>(relaxed = true)
    private val first = SigilStore.products.first()

    init {
        GameframeRebuild.clearForTests()
        every { f.player.interfaces } returns windows
        every { f.player.timers } returns TimerMap()
        every { f.player.tile } answers { position }
        every { nigel.id } returns 1602
        every { nigel.tile } returns Tile(3200, 3201)
        every { nigel.isSpawned() } returns true
        Dmm2Ids.install(listOf("npc\t8391\t1602", "script\t7155\t2100", "script\t7153\t2101", "sprite\t4735\t3100", "sprite\t4737\t3101"))
        Sigil.values().forEach { f.define(it.unattunedId) }
        StorylineLamps.Lamp.values().forEach { f.define(it.itemId) }
        f.define(995, true)
        points(20_000)
    }

    private fun points(value: Int) { f.attr[StoreCatalogue.Currency.DEADMAN.attr] = value }
    private fun points() = NigelRewardStore.balance(f.player)

    @Test
    fun `sells every working sigil once and never a retired one`() {
        assertEquals(Sigil.available.toSet(), SigilStore.products.toSet())
        assertEquals(SigilStore.products.size, SigilStore.products.toSet().size)
        assertTrue(SigilStore.catalogue.size <= SigilStoreWindowTool.TILES)
        assertEquals(SigilStore.products, SigilStore.catalogue.take(SigilStore.products.size).map { (it as SigilStore.Product.OfSigil).sigil })
        assertEquals(SigilStoreWindowTool.FILTERS, SigilStoreUi.Filter.values().size)
        Sigil.values().filterNot { it.enabled }.forEach {
            assertEquals(0, SigilStore.stock(f.player, it))
            assertEquals(SigilStore.Result.NOT_FOR_SALE, SigilStore.buy(f.player, it))
        }
        assertEquals(20_000, points())
    }

    @Test
    fun `one per sigil for 5000 points and a refusal changes nothing`() {
        assertEquals(SigilStore.Result.OK, SigilStore.buy(f.player, first))
        assertEquals(15_000, points())
        assertEquals(1L, f.count(first.unattunedId))
        assertEquals(0, SigilStore.stock(f.player, first))
        assertEquals(SigilStore.Result.OUT_OF_STOCK, SigilStore.buy(f.player, first))
        assertEquals(15_000, points())

        points(4_999)
        val second = SigilStore.products[1]
        assertEquals(SigilStore.Result.NOT_ENOUGH_POINTS, SigilStore.buy(f.player, second))
        points(5_000)
        f.inventory.rawItems.indices.forEach { f.inventory[it] = Item(995, 1) }
        assertEquals(SigilStore.Result.NO_SPACE, SigilStore.buy(f.player, second))
        assertEquals(5_000, points())
        assertEquals(1, SigilStore.stock(f.player, second))
    }

    @Test
    fun `clicks only count with the window open and Nigel in reach`() {
        SigilStoreUi.product(f.player, false, 0, 2)
        assertEquals(20_000, points())
        assertTrue(SigilStoreUi.open(f.player, nigel))
        SigilStoreUi.product(f.player, true, 0, 2) // the hidden expanded grid
        SigilStoreUi.product(f.player, false, SigilStore.catalogue.size, 2)
        SigilStoreUi.product(f.player, false, SigilStore.products.size, 2) // a storyline lamp: not for an account that has every quest
        SigilStoreUi.product(f.player, false, -1, 2)
        SigilStoreUi.product(f.player, false, 0, 3) // Buy-5 does not exist here
        SigilStoreUi.buySelected(f.player) // nothing selected
        assertEquals(20_000, points())
        SigilStoreUi.product(f.player, false, 0, 2)
        SigilStoreUi.product(f.player, false, 0, 2) // double click
        assertEquals(15_000, points())
        assertEquals(1L, f.count(first.unattunedId))
        position = Tile(3300, 3300)
        SigilStoreUi.product(f.player, false, 1, 2)
        assertEquals(15_000, points())
        assertFalse(SigilStoreUi.visible(f.player))
        assertFalse(SigilStoreUi.open(f.player, nigel))
    }

    @Test
    fun `a click that arrives after a filter change never buys another sigil`() {
        assertTrue(SigilStoreUi.open(f.player, nigel))
        for (filter in SigilStoreUi.Filter.values().filter { it.kind != null }) {
            SigilStoreUi.toggleList(f.player)
            SigilStoreUi.filter(f.player, filter.ordinal)
            SigilStore.products.forEachIndexed { index, sigil ->
                points(SigilStore.PRICE)
                val inStock = SigilStore.stock(f.player, sigil)
                f.inventory.rawItems.indices.forEach { f.inventory[it] = null }
                SigilStoreUi.product(f.player, false, index, 2) // sent while 'Show all' was still on the screen
                val bought = inStock == 1 && sigil.kind == filter.kind
                assertEquals(if (bought) 1L else 0L, f.count(sigil.unattunedId), "${filter.label}: ${sigil.label}")
                assertEquals(if (bought) 1 else 0, f.inventory.rawItems.count { it != null }, "${filter.label}: ${sigil.label}")
                assertEquals(if (bought) 0 else SigilStore.PRICE, points())
            }
        }
    }

    @Test
    fun `a filtered card buys the sigil it shows`() {
        assertTrue(SigilStoreUi.open(f.player, nigel))
        SigilStoreUi.toggleList(f.player)
        SigilStoreUi.filter(f.player, SigilStoreUi.Filter.SKILLING.ordinal)
        val shown = SigilStore.products.first { it.kind == Sigil.Kind.SKILLING }
        SigilStoreUi.product(f.player, false, SigilStore.products.indexOf(shown), 1)
        SigilStoreUi.buySelected(f.player)
        assertEquals(1L, f.count(shown.unattunedId))
        assertEquals(0L, f.count(first.unattunedId))
        assertEquals("Arcane Swiftness", SigilStoreUi.shortName(Sigil.ARCANE_SWIFTNESS))
        assertEquals("Swashbuckler", SigilStoreUi.shortName(Sigil.THE_SWASHBUCKLER))
        assertEquals("Well Fed", SigilStoreUi.shortName(Sigil.THE_WELL_FED))
    }

    @Test
    fun `the Quest Lamp group shows the eight storyline lamps with their own prices`() {
        val lamps = SigilStore.catalogue.filter { SigilStoreUi.Filter.LAMP.shows(it) }
        assertEquals(StorylineLamps.Lamp.values().toList(), lamps.map { (it as SigilStore.Product.OfLamp).lamp })
        assertEquals(listOf(250, 500, 5_000, 1_500, 1_500, 1_000, 5_000, 5_000), lamps.map { it.price })
        assertEquals("Quest Lamp", SigilStoreUi.Filter.LAMP.label)
        assertTrue(SigilStore.catalogue.filter { SigilStoreUi.Filter.COMBAT.shows(it) }.all { it is SigilStore.Product.OfSigil })
        assertEquals("Mahjarrat 1 lamp", SigilStoreUi.shortName(lamps[3]))
    }
}
