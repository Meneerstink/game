package gg.rsmod.plugins.content.areas.karamja

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GabootyShopsTests {
    private val definitions = SummoningTestCache.definitions

    private fun item(id: Int) = definitions.get(ItemDef::class.java, id)

    @Test
    fun `the cooperative has the thirty rows of the wiki and buys gems for less than it sells them`() {
        val stock = GabootyShops.COOPERATIVE_STOCK
        assertEquals(30, stock.map { it.first }.distinct().size)
        assertTrue(stock.all { (id, _) -> item(id).cost > 0 && item(id).name.isNotBlank() })
        assertEquals(600, GabootyShops.price(item(6313).cost, GabootyShops.COOPERATIVE_SELLS), "opal machete")
        assertEquals(60, GabootyShops.price(item(1609).cost, GabootyShops.BUYS), "opal")
        val sells = listOf(GabootyShops.COOPERATIVE_SELLS, GabootyShops.DRINKY_STORE_SELLS)
        assertTrue(sells.all { it > GabootyShops.BUYS })
    }

    @Test
    fun `the drinky store knows its seven cocktails`() {
        val names = GabootyShops.DRINKY_STORE_STOCK.map { item(it.first).name.lowercase() }
        val wiki = listOf("fruit blast", "drunk dragon", "pineapple punch", "wizard blizzard", "blurberry special", "choc saturday", "short green guy")
        assertEquals(wiki, names)
    }

    @Test
    fun `gabooty, hengel and anja still have the options in the cache`() {
        val options = definitions.get(NpcDef::class.java, Npcs.GABOOTY).options.filterNotNull().map { it.lowercase() }
        assertTrue("trade-co-op" in options && "trade-drinks" in options)
        for (id in listOf(Npcs.HENGEL, Npcs.ANJA)) {
            assertTrue(definitions.get(NpcDef::class.java, id).options.any { it.equals("Pickpocket", true) })
            assertTrue(id in PickpocketTarget.ManWoman.objectIds)
        }
    }
}
