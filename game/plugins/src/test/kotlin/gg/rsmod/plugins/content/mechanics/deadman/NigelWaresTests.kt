package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.items.osrs.CrystalColours
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test
    fun `a clan crystal costs 500000 coins from the inventory`() {
        val clan = CrystalColours.Clan.ITHELL
        CrystalColours.Clan.values().forEach { f.define(it.crystal) }
        f.inventory[0] = Item(995, 499_999)
        assertEquals(NigelWares.Result.NOT_ENOUGH, NigelWares.buyCrystal(f.player, clan))
        assertEquals(499_999L, f.count(995))
        (1 until f.inventory.capacity).forEach { f.inventory[it] = Item(scrolls.first().scroll) }
        f.inventory[0] = Item(995, 500_001)
        assertEquals(NigelWares.Result.NO_SPACE, NigelWares.buyCrystal(f.player, clan))
        assertEquals(500_001L, f.count(995))
        f.inventory[0] = Item(995, 500_000) // a full inventory, but the paid coins free their slot
        assertEquals(NigelWares.Result.OK, NigelWares.buyCrystal(f.player, clan))
        assertEquals(0L, f.count(995))
        assertEquals(1L, f.count(clan.crystal))
    }

    @Test
    fun `Hueycoatl hide armour costs 1500 points per OSRS hide and is the imported OSRS item`() {
        val hides = mapOf(
            NigelWares.Gear.HUEYCOATL_HIDE_COIF to 2, NigelWares.Gear.HUEYCOATL_HIDE_BODY to 3,
            NigelWares.Gear.HUEYCOATL_HIDE_CHAPS to 2, NigelWares.Gear.HUEYCOATL_HIDE_VAMBRACES to 1,
        )
        val yml = java.nio.file.Files.readAllLines(java.nio.file.Paths.get("..", "..", "data", "cfg", "items.yml"))
        hides.forEach { (gear, count) ->
            assertEquals(count * 1_500, gear.price, gear.name)
            val at = yml.indexOf("- id: ${gear.item}")
            assertEquals("  name: \"${gear.named}\"", yml[at + 1], gear.name)
            f.define(gear.item)
            points(gear.price - 1)
            assertEquals(NigelWares.Result.NOT_ENOUGH, NigelWares.buyGear(f.player, gear))
            assertEquals(0L, f.count(gear.item))
            points(gear.price)
            assertEquals(NigelWares.Result.OK, NigelWares.buyGear(f.player, gear))
            assertEquals(0, points())
            assertEquals(1L, f.count(gear.item))
        }
    }

    @Test
    fun `a costume comes whole or not at all`() {
        val clown = gg.rsmod.plugins.content.items.osrs.FunnyGear.Costume.CLOWN
        assertEquals(5, clown.items.size)
        clown.items.forEach { f.define(it) }
        points(clown.price - 1)
        assertEquals(NigelWares.Result.NOT_ENOUGH, NigelWares.buyCostume(f.player, clown))
        points(clown.price)
        val room = f.inventory.capacity - 4
        repeat(room) { f.inventory[it] = Item(995 + it * 2 + 1, 1) } // four free slots for five pieces
        assertEquals(NigelWares.Result.NO_SPACE, NigelWares.buyCostume(f.player, clown))
        assertEquals(clown.price, points())
        assertTrue(clown.items.all { f.count(it) == 0L })
        f.inventory[0] = null
        assertEquals(NigelWares.Result.OK, NigelWares.buyCostume(f.player, clown))
        assertEquals(0, points())
        assertTrue(clown.items.all { f.count(it) == 1L })
    }
}
