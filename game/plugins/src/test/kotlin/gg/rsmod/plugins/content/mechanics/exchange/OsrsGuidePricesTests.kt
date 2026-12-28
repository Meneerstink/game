package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import java.io.File
import java.nio.file.Paths
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RCV-012 decision "GE guide price seeds = OSRS values" (the Jagex guide by name stays the second-last source) and A14: every
 * exchangeable 667 item is worth the OSRS hourly average of its OSRS item id ([OsrsPriceBook]); only items OSRS does not have keep the
 * cache value. The whole exchangeable roster is checked.
 */
class OsrsGuidePricesTests {
    companion object {
        /** Lower bound of items priced from OSRS (id or name); the 13 September name-only rule priced 3,414. */
        const val OSRS_PRICED_MIN = 3_500
    }

    private val table = OsrsGuidePrices.load(Paths.get("..", "..", "data", "cfg", "ge", "osrs-ge-guide-prices.json").toFile())
    private var library: CacheLibrary? = null

    @AfterTest
    fun close() {
        library?.close()
    }

    @Test
    fun `free Accursed sceptre swap keeps the canonical OSRS price`() {
        val lib = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()).also { library = it }
        val definitions = DefinitionSet()
        definitions.load(lib, ItemDef::class.java)
        val regular = definitions.get(ItemDef::class.java, Items.ACCURSED_SCEPTRE_U)
        val autocast = definitions.get(ItemDef::class.java, Items.ACCURSED_SCEPTRE_AU)
        val book = OsrsPriceBook.checkedIn().withHourly(mapOf(27662 to 2_000_000, 27676 to 1_700_000), "test")
        assertEquals(2_000_000, book.price(regular))
        assertEquals(book.price(regular), book.price(autocast))
    }

    @Test
    fun `the snapshot is the wiki GEPrices module stored verbatim`() {
        assertEquals("13 September 2026 06:31:59 (UTC)", table.snapshot)
        assertEquals(4564, table.byName.size, "item entries (the two %LAST_UPDATE% keys excluded)")
        assertEquals(809253, table.price("Abyssal whip"))
        assertEquals(97, table.price("Lobster"))
        assertEquals(3719, table.price("Dragon bones"))
        assertEquals(38315, table.price("Rune platebody"))
        assertEquals(table.price("Abyssal whip"), table.price("abyssal WHIP"), "names match ignoring case")
        assertEquals(null, table.price("Coins"))
        assertEquals(109, table.price("Strength potion (4)"), "667 dose suffix spacing matches OSRS Strength potion(4)")
        assertEquals(6832, table.price("Prayer potion (3)"))
        assertEquals(null, table.price(""), "nameless items are never seeded")
        assertEquals(null, table.price("Cannonball"), "OSRS renames are not aliased")
    }

    @Test
    fun `every exchangeable item is priced by its OSRS item id, otherwise the cache value`() {
        // A14 / T11: the old assertions pinned how many items match the 13 September snapshot BY NAME (3,414 of 12,652; the other 9,000
        // fell back to the cache value, Karil's top among them). The price is now the OSRS hourly average of the item's OSRS id: a live
        // price can never be asserted, so this checks the rule for the whole exchangeable roster against the checked-in fallback data.
        val lib = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()).also { library = it }
        val definitions = DefinitionSet()
        definitions.load(lib, ItemDef::class.java)
        // The server applies `tradeable` from items.yml at boot (same loader as GrandExchangeInterfaceTests).
        var id = -1
        Paths.get("..", "..", "data", "cfg", "items.yml").toFile().forEachLine { line ->
            when {
                line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                line.startsWith("  tradeable: ") && id >= 0 ->
                    definitions.getNullable(ItemDef::class.java, id)?.tradeable = line.removePrefix("  tradeable: ").trim() == "true"
            }
        }
        val book = OsrsPriceBook.checkedIn()
        @Suppress("UNCHECKED_CAST")
        val items = (definitions.getAll(ItemDef::class.java) as Map<Int, ItemDef>).values.filter { GrandExchangeInterface.exchangeable(it) }
        val cacheValue = mutableListOf<String>()
        var osrs = 0
        items.sortedBy { it.id }.forEach { def ->
            val price = book.price(def)
            assertEquals(price ?: def.cost, OsrsGuidePrices.seed(def, book), "${def.id} ${def.name}")
            if (price != null) osrs++ else cacheValue += listOf(def.id, def.name, def.cost).joinToString("\t")
        }
        File("build").mkdirs()
        File("build/osrs-guide-price-unmatched.txt").writeText(cacheValue.joinToString(System.lineSeparator()))
        println("OSRS_GUIDE_PRICES exchangeable=${items.size} osrsPriced=$osrs cacheValue=${cacheValue.size}")
        // DGN (2026-10-23): ~1,700 tradeable Dungeoneering ids are unobtainable now, so the count fell from ~12,600 to ~10,900.
        // UITERLIJK-667 (2026-12-28): the import copies of 667 items left the exchange, so ~10,500 became ~10,450.
        assertTrue(items.size > 10_400, "exchangeable items (tradeable, unnoted, not coins): ${items.size}")
        assertTrue(osrs > OSRS_PRICED_MIN, "items priced from OSRS by id or name ($osrs); the rest use the cache value, see build/osrs-guide-price-unmatched.txt")
        val whip = items.first { it.id == Items.ABYSSAL_WHIP }
        assertEquals(book.hourly[Items.ABYSSAL_WHIP], OsrsGuidePrices.seed(whip, book), "the whip is its OSRS hourly average")
        // An OSRS price is never 0, and the OSRS rule never turns a cache value into 0. (Cache dummies that are tradeable with cost 0 and no
        // OSRS price exist today - 22029 Pharaoh shendyt, 8972 Bowl of red water ...; that is a data gap outside A14, see team\findings.)
        val zeroWithOsrsPrice = items.filter { book.price(it) == null && it.cost > 0 && OsrsGuidePrices.seed(it, book) <= 0 } +
            items.filter { book.price(it) != null && OsrsGuidePrices.seed(it, book) <= 0 }
        assertTrue(zeroWithOsrsPrice.isEmpty(), "items priced 0 although OSRS or the cache has a value: ${zeroWithOsrsPrice.take(10).map { "${it.id} ${it.name}" }}")
    }

    @Test
    fun `GE-HANDEL-AUDIT-0612-02 a one-sided 1 gp hour gives way to the guide price`() {
        // Restore potion(2): checked-in hourly 1 gp (one buy), Jagex guide 44 -> 44. A real 1 gp item (guide 1) stays 1; a real
        // hourly price above 1 keeps winning over the guide.
        val guide = OsrsGuidePrices.Table(mapOf("Restore potion(2)" to 44, "Arrow shaft" to 1, "Lobster" to 97), "test")
        val book = OsrsPriceBook(
            hourly = mapOf(129 to 1, 52 to 1, 379 to 120),
            idMap = mapOf(129 to 129, 52 to 52, 379 to 379),
            osrsNames = mapOf(129 to "Restore potion(2)", 52 to "Arrow shaft", 379 to "Lobster"),
            guide = guide,
        )
        fun def(id: Int, name: String) = ItemDef(id).also { it.name = name }
        assertEquals(44, book.price(def(129, "Restore potion (2)")))
        assertEquals(1, book.price(def(52, "Arrow shaft")))
        assertEquals(120, book.price(def(379, "Lobster")))
        // The checked-in data: Restore potion(2) is no longer 1 gp.
        val real = OsrsPriceBook.checkedIn()
        // The hourly data is refreshed (tools/ge, 07-12): only while Restore potion(2) still has the one-sided 1 gp hour does the guide win.
        if (real.hourly[129] != 1) return
        assertEquals(44, real.price(def(129, "Restore potion (2)")))
    }

    @Test
    fun `the Grand Exchange selection uses the OSRS seed before any trade`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/exchange/GrandExchangeInterface.kt").readText()
        // N445: the seed comes from GePrice.seed through the service (OsrsGuidePrices.seed, except a set = its components).
        assertTrue("service.guidePrice(def.id, service.seedPrice(def))" in source)
    }
}
